package org.openlearntube

import android.graphics.Rect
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
            ui.onNode(hasText("Học thử bài mẫu cục bộ") and hasClickAction()).performScrollTo().performClick()
            ui.waitUntil(15000) {ui.runOnIdle {
                desk.page=="watch" && !desk.busy && desk.video?.id==Sample.id &&
                    Playback.running.value?.source?.id==Sample.id
            }}
            ui.runOnIdle {desk.pick(cue,2)}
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
