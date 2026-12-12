package org.openlearntube

import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LookupSaveFooterUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    // Activity controls only. Dialog nodes do not share this window origin.
    private fun tapLessonButton(label:String) {
        val button=ui.onNode(hasText(label) and hasClickAction()).scrollIntoView().assertIsDisplayed()
        val center=button.fetchSemanticsNode().boundsInWindow.center
        val (x,y)=ui.runOnIdle {
            val view=ui.activity.window.decorView
            check(view.hasWindowFocus()) { "Expected the lesson activity to own input" }
            val screen=IntArray(2); val window=IntArray(2)
            view.getLocationOnScreen(screen); view.getLocationInWindow(window)
            (center.x+screen[0]-window[0]) to (center.y+screen[1]-window[1])
        }
        val input=InstrumentationRegistry.getInstrumentation().uiAutomation
        val down=SystemClock.uptimeMillis()
        for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
            val event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0)
            event.source=InputDevice.SOURCE_TOUCHSCREEN
            try { assertTrue("Android declined lesson touch",input.injectInputEvent(event,true)) }
            finally { event.recycle() }
        }
    }

    private fun footerReceipt(desk:Desk, expected:String):String {
        // Only fixture matches and geometry. No dictionary strings, subtitle text or screenshots.
        val activity=runCatching {
            ui.runOnIdle {
                val decor=ui.activity.window.decorView
                val inset=ViewCompat.getRootWindowInsets(decor)
                val ime=WindowInsetsCompat.Type.ime()
                val visible=Rect().also(decor::getWindowVisibleDisplayFrame)
                "api=${android.os.Build.VERSION.SDK_INT} entries=${desk.entries.size} "+
                    "entryMatches=${desk.entries.firstOrNull()?.gloss==expected} lookupBusy=${desk.lookupBusy} "+
                    "selection=${desk.selection!=null} activityFocus=${decor.hasWindowFocus()} "+
                    "activityPx=${decor.width}x${decor.height} visiblePx=${visible.width()}x${visible.height()} "+
                    "imeVisible=${inset?.isVisible(ime)} imeBottomPx=${inset?.getInsets(ime)?.bottom}"
            }
        }.getOrDefault("activityReceipt=unavailable")
        val nodes=runCatching {
            val tag=hasTestTag("lookup-primary-meaning")
            val label=hasText(expected)
            fun count(m:SemanticsMatcher, unmerged:Boolean=false)=ui.onAllNodes(m,useUnmergedTree=unmerged)
                .fetchSemanticsNodes(atLeastOneRootRequired=false).size
            fun bounds(m:SemanticsMatcher, unmerged:Boolean=true)=ui.onAllNodes(m,useUnmergedTree=unmerged)
                .fetchSemanticsNodes(atLeastOneRootRequired=false).joinToString(",") { it.boundsInWindow.toString() }
            val pane=SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle,"Bảng tra từ")
            val scroll=SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and hasAnyAncestor(pane)
            val viewport=ui.onAllNodes(scroll and hasAnyDescendant(tag)).fetchSemanticsNodes().singleOrNull()
            val axis=viewport?.config?.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
            val editor=ui.onAllNodes(hasSetTextAction() and hasAnyAncestor(pane)).fetchSemanticsNodes().singleOrNull()
            val raw=runCatching {ui.onNode(tag).getUnclippedBoundsInRoot()}.getOrNull()
            "offsetPx=${axis?.value?.invoke()} primaryRawDp=$raw editorInputFocus=${editor?.config?.getOrNull(SemanticsProperties.Focused)} "+
                "mergedTag=${count(tag)} mergedMatch=${count(tag and label)} "+
                "unmergedTag=${count(tag,true)} unmergedLabel=${count(label,true)} "+
                "primaryBounds=[${bounds(tag)}] paneBounds=[${bounds(pane)}] scrollBounds=[${bounds(scroll)}]"
        }.getOrDefault("semanticsReceipt=unavailable")
        return "$activity $nodes"
    }

    @Test fun dictionaryWithManySensesShowsSaveAndPersistsContextWithoutScrolling() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        val sentence="A familiar voice can tell a different story."
        val cue=Line(1700,2750,sentence)
        val lo=sentence.indexOf("voice")
        val hi=lo+"voice".length
        fun matches(c:Card)=c.source==Sample.id && c.start==cue.start && c.end==cue.end &&
            c.sentence==sentence && c.lo==lo && c.hi==hi
        fun cards()=runBlocking {desk.dao.cards().first().filter(::matches)}
        assertTrue("The fixture card must not already exist",cards().isEmpty())
        try {
            tapLessonButton("Học thử bài mẫu")
            ui.waitUntil(15000) {ui.runOnIdle {
                desk.page=="watch" && !desk.busy && desk.video?.id==Sample.id &&
                    Playback.running.value?.source?.id==Sample.id
            }}
            ui.waitUntil(5000) {ui.runOnIdle {desk.learning}}
            // Lessons open in study mode, so the switch offers to leave it.
            ui.onNode(hasText("Tắt chế độ Học") and hasClickAction()).assertExists()
            // Pin the six-sense fixture to the real lesson UI. Do not open the lookup via Desk.pick.
            ui.runOnIdle {Playback.running.value!!.listen(cue,false)}
            ui.waitUntil(5000) {ui.runOnIdle {
                Playback.running.value?.let {it.studied==cue && !it.engine.playWhenReady}==true
            }}
            tapLessonButton("voice")
            ui.waitUntil(15000) {ui.runOnIdle { !desk.lookupBusy && desk.entries.size>=5 }}
            val meaning=ui.runOnIdle {desk.entries.first().gloss}
            assertTrue(meaning.isNotBlank())
            val primary=ui.onNode(hasTestTag("lookup-primary-meaning") and hasText(meaning))
            val save=ui.onNode(hasText("Lưu từ và câu") and hasClickAction())
            val close=ui.onNode(hasText("Đóng bảng tra") and hasClickAction())
            // Lookup completion is not proof that the dialog has its first visible frame.
            // Wait for all three controls to be displayed together without scrolling.
            try { ui.waitUntil(5000) { primary.isDisplayed() && save.isDisplayed() && close.isDisplayed() } }
            catch(e:ComposeTimeoutException) {
                throw AssertionError("Lookup dialog did not show the primary meaning and both footer controls together: "+
                    "primary=${primary.isDisplayed()} save=${save.isDisplayed()} close=${close.isDisplayed()} "+
                    footerReceipt(desk,meaning),e)
            }
            // A frame can look correct just before an auto-focused editor opens the IME.
            // Typing has not been requested: keep the initial definition visible.
            if(ui.onNode(hasSetTextAction() and hasText("Nghĩa đã chọn hoặc ghi riêng")).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused){false}) {
                throw AssertionError("Untouched lookup unexpectedly focused its editor: "+footerReceipt(desk,meaning))
            }
            primary.assertIsDisplayed()
            close.assertIsDisplayed()
            assertTrue("The save control must be visible before the learner scrolls a long definition",
                save.isDisplayed())
            assertFalse(save.fetchSemanticsNode().boundsInRoot.overlaps(close.fetchSemanticsNode().boundsInRoot))
            save.assertIsEnabled().performTouchInput { click() }
            ui.waitUntil(10000) { cards().size==1 && ui.runOnIdle {desk.selection==null} }
            assertEquals(meaning,cards().single().gloss)
        } finally {
            for(card in cards()) runBlocking {desk.dao.delete(card.id)}
        }
    }
}
