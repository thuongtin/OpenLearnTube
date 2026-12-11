package org.openlearntube

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** IPA under the word chips starts off and, once shown, comes from the bundled dictionary. */
class IpaToggleUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun press(label:String)=button(label).scrollIntoView().performClick()

    @Test fun ipaStartsHiddenAndFillsFromTheOnDeviceDictionary() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        press("Học thử bài mẫu")
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        // Lessons open in study mode, so the switch offers to leave it.
        button("Tắt chế độ Học").assertExists()
        ui.waitUntil(10000) { ui.onAllNodesWithText("ticket").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(ui.runOnIdle { desk.showIpa })
        button("Ẩn IPA").assertDoesNotExist()
        button("Hiện IPA").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
            .assertHeightIsAtLeast(48.dp)
        press("Hiện IPA")
        assertTrue(ui.runOnIdle { desk.showIpa })
        // The sentence words are common dictionary entries, so at least one gets an IPA line.
        ui.waitUntil(15000) { ui.runOnIdle { desk.wordIpa.isNotEmpty() } }
        button("ticket").assertHeightIsAtLeast(48.dp)
        press("Ẩn IPA")
        assertFalse(ui.runOnIdle { desk.showIpa })
        button("Hiện IPA").assertExists()
        // Hiding the lyrics hides the IPA control with them.
        press("Ẩn lời")
        button("Hiện IPA").assertDoesNotExist()
        press("Hiện lời")
        button("Hiện IPA").assertExists()
    }

    /** Devin #169: the notebook showed the adjective's stress next to August's month meaning. */
    @Test fun savedCardsShowThePronunciationOfTheirOwnMeaning() {
        val month="Tháng tám."
        val adjective="Uy nghi, oai nghiêm, oai vệ, oai phong."
        val entries=Dictionary(ui.activity).lookup("August")
        assertEquals("ˈɔː.ɡəst",cardIpaFor(entries,month))
        assertEquals("ɔ.ˈɡəst",cardIpaFor(entries,adjective))
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        val dao=StudyDb.get(ui.activity).dao()
        // One card per saved span, so each sense comes from its own sentence. The surname plural
        // "Số nhiều của Street" has no IPA and is saved first; the common noun keeps its own.
        val saved=listOf(Triple("See you in August.","August",month),Triple("An August company of judges.","August",adjective),
            Triple("Old streets of Hanoi.","streets","Số nhiều của Street"),Triple("Quiet streets at night.","streets","Số nhiều của street"))
        val ids=runBlocking { saved.mapIndexed { i,(sentence,word,g) ->
            val lo=sentence.indexOf(word)
            dao.save(Card(source=Sample.id,title="IPA sample",start=i*1000L,end=i*1000L+1000,sentence=sentence,lo=lo,hi=lo+word.length,gloss=g,createdDay=today()))
        } }
        try {
            ui.runOnIdle { desk.showIpa=true }
            ui.openTab("Sổ từ")
            val cards=runBlocking { ids.map { checkNotNull(dao.card(it)) } }
            val expected=listOf("ˈɔː.ɡəst","ɔ.ˈɡəst",null,"stɹiːts")
            ui.waitUntil(15000) { ui.runOnIdle { cards.zip(expected).all { (c,ipa) -> ipa==null || desk.cardIpaKey(c) in desk.cardIpa } } }
            // Each card keeps its own line: the month card never shows the adjective's stress.
            assertEquals(expected,ui.runOnIdle { cards.map { desk.cardIpa[desk.cardIpaKey(it)] } })
            val scroller=ui.onAllNodes(hasScrollToIndexAction()).onFirst()
            for(ipa in listOf("/ˈɔː.ɡəst/","/ɔ.ˈɡəst/")) {
                scroller.performScrollToNode(hasText(ipa))
                ui.onNodeWithText(ipa).assertExists()
            }
        } finally {
            ui.runOnIdle { desk.showIpa=false }
            runBlocking { ids.forEach { dao.delete(it) } }
        }
    }
}
