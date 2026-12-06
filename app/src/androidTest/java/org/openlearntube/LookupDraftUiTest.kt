package org.openlearntube

import android.app.Application
import android.os.Build
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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

    private val phraseTarget=hasText("Thêm từ trước") and hasClickAction()
    private val lookupViewport=hasScrollAction() and hasAnyAncestor(isDialog())

    private fun phraseViewportReceipt(stage:String,initial:Rect?,revealRetries:Int):String {
        val target=ui.onAllNodes(phraseTarget).fetchSemanticsNodes()
        val scroll=ui.onAllNodes(lookupViewport).fetchSemanticsNodes()
        val dialog=ui.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes()
        val targetBounds=target.singleOrNull()?.boundsInRoot
        val scrollBounds=scroll.singleOrNull()?.boundsInRoot
        val axis=scroll.singleOrNull()?.config?.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        val editorFocused=ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
            .fetchSemanticsNodes().singleOrNull()?.config?.getOrNull(SemanticsProperties.Focused)
        val shown=target.size==1 && ui.onNode(phraseTarget).isDisplayed()
        val offset=ui.runOnIdle { axis?.value?.invoke() }
        val maxOffset=ui.runOnIdle { axis?.maxValue?.invoke() }
        val device=ui.runOnIdle {
            val activity=ui.activity
            val cfg=activity.resources.configuration
            // Insets here belong to the Activity, not to the separate Compose dialog window.
            val ime=ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime())
            "dp=${cfg.screenWidthDp}x${cfg.screenHeightDp} font=${cfg.fontScale} activityIme=$ime"
        }
        return "phraseViewport stage=$stage api=${Build.VERSION.SDK_INT} $device revealRetries=$revealRetries " +
            "initial=$initial targetCount=${target.size} targetBounds=$targetBounds displayed=$shown " +
            "viewportCount=${scroll.size} viewportBounds=$scrollBounds scroll=$offset/$maxOffset " +
            "dialogCount=${dialog.size} dialogBounds=${dialog.singleOrNull()?.boundsInRoot} editorFocused=$editorFocused"
    }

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
            val extend=ui.onNode(phraseTarget)
            var phraseStage="scroll"
            var initialBounds:Rect?=null
            var revealRetries=0
            try {
                extend.performScrollTo().assertIsEnabled()
                initialBounds=extend.fetchSemanticsNode().boundsInRoot
                var tapped=false
                // The focused editor can bring itself back into view after the scroll above.
                // Recover only before dispatch; never replay an input that may have landed.
                for(attempt in 0..2) {
                    if(attempt>0) {
                        phraseStage="reveal-swipe"
                        revealRetries=attempt
                        ui.onNode(lookupViewport).assertIsDisplayed().performTouchInput { swipeDown() }
                        extend.performScrollTo()
                    }
                    phraseStage="visibility"
                    if(!extend.isDisplayed()) continue
                    val visibleBounds=extend.fetchSemanticsNode().boundsInRoot
                    if(visibleBounds.width<=0f || visibleBounds.height<=0f) continue
                    phraseStage="touch"
                    extend.assertIsEnabled().performTouchInput {
                        if(width>0 && height>0) {
                            click(center)
                            tapped=true
                        }
                    }
                    if(tapped) {
                        Log.i("OLT-LookupDraft","extendBounds=$visibleBounds revealRetries=$revealRetries")
                        break
                    }
                }
                assertTrue("Phrase control needs a visible, non-empty touch target",tapped)
                phraseStage="after-touch"
                awaitPendingLookup("phrase")
            } catch(e:AssertionError) {
                // Record fixture geometry and booleans only. Never dump the editor contents.
                val receipt=runCatching { phraseViewportReceipt(phraseStage,initialBounds,revealRetries) }
                    .getOrElse { "phraseViewport stage=$phraseStage receiptUnavailable=${it.javaClass.simpleName}" }
                Log.i("OLT-LookupDraft",receipt)
                throw AssertionError(receipt,e)
            }
            field.performScrollTo().performTextReplacement("temporary")
            field.performTextReplacement("")
            phrase.complete(listOf(Entry("Vé của tôi.","","","")))
            ui.waitUntil(5000) { ui.runOnIdle { !desk.lookupBusy && desk.entries.singleOrNull()?.gloss=="Vé của tôi." } }
            assertEquals("An intentionally cleared draft must also survive","",ui.runOnIdle { desk.gloss })
            click("Vé của tôi.")
            field.assertTextContains("Vé của tôi.")
            val saveControl=ui.onNode(save)
            if(!saveControl.isDisplayed())saveControl.performScrollTo()
            saveControl.assertIsDisplayed().performTouchInput { click(center) }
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
