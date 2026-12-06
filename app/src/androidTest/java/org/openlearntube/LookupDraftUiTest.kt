package org.openlearntube

import android.app.Application
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewModelScope
import java.util.concurrent.atomic.AtomicReference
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
        val holdReopen=AtomicReference<CompletableDeferred<Unit>?>(null)
        val reopenPersisting=CompletableDeferred<Unit>()
        val desk=ui.runOnIdle {
            val app=ui.activity.applicationContext as Application
            Desk(app,persistTranscript={ dao,id,track ->
                holdReopen.getAndSet(null)?.let { gate ->
                    reopenPersisting.complete(Unit)
                    gate.await()
                }
                dao.transcript(id,track)
            }) { _, term ->
                when(term) {
                    "ticket" -> ticket.await()
                    "my ticket" -> phrase.await()
                    else -> error("Unexpected fixture lookup: $term")
                }
            }.also { model -> ui.activity.setContent { App(model) } }
        }
        fun click(text:String)=ui.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        val field=ui.onNode(hasSetTextAction())
        val pending=hasText("Đang mở từ điển…")
        val save=hasText("Lưu từ và câu") and hasClickAction()
        fun awaitPendingLookup(stage:String) {
            try {
                ui.waitUntil(5000) {
                    ui.onAllNodes(pending).fetchSemanticsNodes().size==1 &&
                        ui.onAllNodes(save and !isEnabled()).fetchSemanticsNodes().size==1
                }
            } catch(e:ComposeTimeoutException) {
                val state=ui.runOnIdle {
                    val selected=desk.selection
                    "watch=${desk.page=="watch"} openBusy=${desk.busy} busy=${desk.lookupBusy} " +
                        "first=${selected?.first} last=${selected?.last} entries=${desk.entries.size}"
                }
                val pendingCount=ui.onAllNodes(pending).fetchSemanticsNodes().size
                val disabled=ui.onAllNodes(save and !isEnabled()).fetchSemanticsNodes().size
                throw AssertionError("lookupDraft stage=$stage $state pending=$pendingCount disabledSave=$disabled",e)
            }
            ui.onNode(pending).assertExists()
            ui.onNode(save).assertIsNotEnabled()
        }
        val cue=Line(3000,6000,"Can you pick up my ticket?")
        val lo=cue.text.indexOf("my ticket")
        val hi=lo+"my ticket".length
        fun ownsFixture(card:Card)=card.source==Sample.id && card.start==cue.start && card.end==cue.end &&
            card.sentence==cue.text && card.lo==lo && card.hi==hi
        fun openIsCommitted()=ui.runOnIdle {
            desk.page=="watch" && !desk.busy && desk.video?.id==Sample.id &&
                Playback.running.value?.source?.id==Sample.id
        }
        val reopenGate=CompletableDeferred<Unit>()
        var canCleanFixture=false
        try {
            assertTrue("This test must not overwrite a pre-existing fixture card",
                runBlocking { desk.dao.cards().first().none(::ownsFixture) })
            canCleanFixture=true
            click("Học thử bài mẫu cục bộ")
            ui.waitUntil(15000) { openIsCommitted() }
            ui.onNode(hasText("Hôm nay") and hasClickAction()).performClick()
            holdReopen.set(reopenGate)
            click("Học thử bài mẫu cục bộ")
            ui.waitUntil(15000) { reopenPersisting.isCompleted }
            // A previous sample is still visible to the model while the new open is in flight.
            assertTrue(ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value!=null })
            assertTrue(!openIsCommitted())
            reopenGate.complete(Unit)
            ui.waitUntil(15000) { openIsCommitted() }
            ui.runOnIdle { desk.pick(cue,5) }
            awaitPendingLookup("word")
            field.performScrollTo().performTextReplacement("vé của mình")
            field.assertTextContains("vé của mình")
            ticket.complete(listOf(Entry("Vé.","","","")))
            ui.waitUntil(5000) { ui.runOnIdle { !desk.lookupBusy && desk.entries.size==1 } }
            assertEquals("An arriving dictionary result must preserve the user's draft","vé của mình",ui.runOnIdle { desk.gloss })
            field.assertTextContains("vé của mình")
            val extend=ui.onNode(hasText("Thêm từ trước") and hasClickAction())
            extend.performScrollTo().assertIsEnabled()
            val initialBounds=extend.fetchSemanticsNode().boundsInRoot
            if(initialBounds.width<=0f || initialBounds.height<=0f) {
                // Scroll-to can report success for an empty clipped rectangle. Scroll the
                // dialog back toward the phrase controls, which precede the meaning editor.
                Log.i("OLT-LookupDraft","extendEmptyBounds=$initialBounds; swipe toward phrase controls")
                ui.onNode(hasScrollAction() and hasAnyAncestor(isDialog()))
                    .assertIsDisplayed().performTouchInput { swipeDown() }
                extend.performScrollTo()
            }
            extend.assertIsDisplayed().assertIsEnabled()
            val visibleBounds=extend.fetchSemanticsNode().boundsInRoot
            assertTrue("Phrase control needs a non-empty touch target, got $visibleBounds",
                visibleBounds.width>0f && visibleBounds.height>0f)
            Log.i("OLT-LookupDraft","extendBounds=$visibleBounds")
            extend.performTouchInput { click(center) }
            awaitPendingLookup("phrase")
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
            reopenGate.complete(Unit)
            ticket.cancel();phrase.cancel()
            ui.runOnIdle { desk.closeLookup(false);desk.viewModelScope.cancel() }
            if(canCleanFixture) runBlocking {
                desk.dao.cards().first().filter(::ownsFixture).forEach { desk.dao.delete(it.id) }
                assertTrue("The next test must not inherit the fixture card",desk.dao.cards().first().none(::ownsFixture))
            }
        }
    }
}
