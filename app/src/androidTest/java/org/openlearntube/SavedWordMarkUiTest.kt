package org.openlearntube

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Words already in the notebook stand out in the studied sentence, and say so to a screen reader. */
class SavedWordMarkUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val dao=StudyDb.get(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext).dao()
    private fun chip(word:String)=ui.onNode(hasText(word) and hasClickAction())
    private fun has(word:String)=ui.onAllNodes(hasText(word) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
    // A notebook change lands between test frames, and the recomposition it asks for waits for a
    // frame that waitUntil does not always produce on its own, so step one before each read.
    private fun state(word:String):String? {
        ui.mainClock.advanceTimeByFrame()
        return chip(word).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
    }

    // Names the step and the state it last saw, so a slow device failure says what it waited for.
    private fun await(step:String,ms:Long=10_000,ok:()->Boolean) {
        try { ui.waitUntil(ms,ok) }
        catch(e:androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("$step: ticket state=${runCatching { state("ticket") }.getOrElse { it.toString() }}",e)
        }
    }

    @Test fun savedWordsAreMarkedInTheStudiedSentence() {
        assertEquals(0,runBlocking { dao.cards().first().size })
        val line="Can you pick up my ticket?"
        runBlocking { dao.save(Card(source=Sample.id,title="Mark fixture",start=3000,end=6000,sentence=line,
            lo=line.indexOf("ticket"),hi=line.indexOf("ticket")+6,gloss="Vé.",createdDay=today())) }
        try {
            chip("Học thử bài mẫu cục bộ").performScrollTo().performClick()
            ui.waitUntil(15_000) { has("Bật chế độ Học") }
            val player=ui.runOnIdle { Playback.running.value!!.engine }
            ui.runOnIdle { player.pause();player.seekTo(3500) }
            // The Study switch sits in the lesson app bar, outside any scrolling list.
            chip("Bật chế độ Học").performClick()
            ui.waitUntil(10_000) { has("ticket") && has("pick") }
            ui.waitUntil(5_000) { state("ticket")==SAVED_WORD_STATE }
            assertEquals(null,state("pick"))
            // Saving another word marks it as soon as the notebook has it.
            runBlocking { dao.save(Card(source=Sample.id,title="Mark fixture",start=3000,end=6000,sentence=line,
                lo=line.indexOf("pick"),hi=line.indexOf("pick")+4,gloss="Nhặt.",createdDay=today())) }
            ui.waitUntil(5_000) { state("pick")==SAVED_WORD_STATE }
            assertEquals(null,state("you"))
            // IPA joins the saved state instead of replacing it.
            chip("Hiện IPA").performScrollTo().performClick()
            ui.waitUntil(10_000) { state("ticket")?.startsWith("$SAVED_WORD_STATE, /")==true }
            chip("Ẩn IPA").performScrollTo().performClick()
            await("IPA hidden again") { state("ticket")==SAVED_WORD_STATE }
            ui.runOnIdle { player.pause() }
        } finally {
            runBlocking { dao.clearCards() }
            ui.runOnIdle { Playback.running.value?.engine?.pause() }
        }
        assertEquals(0,runBlocking { dao.cards().first().size })
        // Removed from the notebook, the word is plain again.
        await("ticket no longer saved") { state("ticket")==null }
    }
}
