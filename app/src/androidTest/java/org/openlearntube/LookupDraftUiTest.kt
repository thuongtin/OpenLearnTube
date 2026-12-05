package org.openlearntube

import android.app.Application
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LookupDraftUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun dictionaryResultDoesNotReplaceMeaningEditedWhileWaiting() {
        val ticket=CompletableDeferred<List<Entry>>()
        val phrase=CompletableDeferred<List<Entry>>()
        val desk=ui.runOnIdle {
            val app=ui.activity.applicationContext as Application
            Desk(app) { _, term ->
                when(term) {
                    "ticket" -> ticket.await()
                    "my ticket" -> phrase.await()
                    else -> error("Unexpected fixture lookup: $term")
                }
            }.also { model -> ui.activity.setContent { App(model) } }
        }
        fun click(text:String)=ui.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        val field=ui.onNode(hasSetTextAction())
        val cue=Line(3000,6000,"Can you pick up my ticket?")
        val lo=cue.text.indexOf("my ticket")
        val hi=lo+"my ticket".length
        fun ownsFixture(card:Card)=card.source==Sample.id && card.start==cue.start && card.end==cue.end &&
            card.sentence==cue.text && card.lo==lo && card.hi==hi
        var canCleanFixture=false
        try {
            assertTrue("This test must not overwrite a pre-existing fixture card",
                runBlocking { desk.dao.cards().first().none(::ownsFixture) })
            canCleanFixture=true
            click("Học thử bài mẫu cục bộ")
            ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value!=null } }
            ui.runOnIdle { desk.pick(cue,5) }
            ui.onNodeWithText("Đang mở từ điển…").assertExists()
            ui.onNodeWithText("Lưu từ và câu").assertIsNotEnabled()
            field.performScrollTo().performTextReplacement("vé của mình")
            field.assertTextContains("vé của mình")
            ticket.complete(listOf(Entry("Vé.","","","")))
            ui.waitUntil(5000) { ui.runOnIdle { !desk.lookupBusy && desk.entries.size==1 } }
            assertEquals("An arriving dictionary result must preserve the user's draft","vé của mình",ui.runOnIdle { desk.gloss })
            field.assertTextContains("vé của mình")
            click("Thêm từ trước")
            ui.onNodeWithText("Đang mở từ điển…").assertExists()
            field.performScrollTo().performTextReplacement("temporary")
            field.performTextReplacement("")
            phrase.complete(listOf(Entry("Vé của tôi.","","","")))
            ui.waitUntil(5000) { ui.runOnIdle { !desk.lookupBusy && desk.entries.singleOrNull()?.gloss=="Vé của tôi." } }
            assertEquals("An intentionally cleared draft must also survive","",ui.runOnIdle { desk.gloss })
            click("Vé của tôi.")
            field.assertTextContains("Vé của tôi.")
            click("Lưu từ và câu")
            ui.waitUntil(5000) { ui.runOnIdle { desk.selection==null } }
            val saved=runBlocking { desk.dao.cards().first().single(::ownsFixture) }
            assertEquals("my ticket",saved.word())
            assertEquals("Vé của tôi.",saved.gloss)
        } finally {
            ticket.cancel();phrase.cancel()
            ui.runOnIdle { desk.closeLookup(false);desk.viewModelScope.cancel() }
            if(canCleanFixture) runBlocking {
                desk.dao.cards().first().filter(::ownsFixture).forEach { desk.dao.delete(it.id) }
                assertTrue("The next test must not inherit the fixture card",desk.dao.cards().first().none(::ownsFixture))
            }
        }
    }
}
