package org.openlearntube

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.Dimens

/**
 * The Pad in portrait (668 x 1069 dp) with 200% text. The sentence card and its playback modes
 * do not fit above the transcript there, so nothing of them may hide under a pinned card's fold,
 * and the navigation rail grows with its labels.
 */
class LargeTextPlayerUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())

    /**
     * Lays the app out in a [width] x [height] dp frame with [scale] text, inside the screen's safe area,
     * which leaves the frame no system bars of its own, so the test screen's bars do not change it. The
     * CI emulators are 320 x 640 dp, smaller than the Pad, so the frame draws its dp with fewer pixels
     * until it fits. Its layout in dp stays the Pad's, bounds read back in the frame's dp, and all of it
     * is on screen, so "displayed" holds.
     */
    private fun show(width:Dp,height:Dp,scale:Float):Desk {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        ui.runOnUiThread { ui.activity.setContent {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val base=LocalDensity.current.density
                val fit=base*minOf(1f,maxWidth/width,maxHeight/height)
                CompositionLocalProvider(LocalDensity provides Density(fit,scale)) {
                    Box(Modifier.wrapContentSize(Alignment.TopStart,unbounded=true).requiredSize(width,height)) { App(desk) }
                }
            }
        } }
        return desk
    }

    @Test fun everyPlaybackModeIsReachableWhole() {
        val desk=show(668.dp,1069.dp,2f)
        button("Học thử bài mẫu cục bộ").scrollIntoView().performClick()
        ui.waitUntil(15_000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        button("Bật chế độ Học").performClick()
        ui.waitUntil(10_000) { ui.onAllNodesWithText("ticket").fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
        val list=ui.onNodeWithTag("lesson-list")
        for(label in listOf("Lặp câu","Câu trước","Câu sau","Liên tục","0.75×","1.0×","1.25×")) {
            val control=hasText(label) and hasClickAction()
            // The card scrolls with the transcript, so the list reaches every control.
            list.performScrollToNode(control)
            val node=ui.onNode(control and hasAnyAncestor(hasTestTag("lesson-list")))
            node.assertIsDisplayed()
            // Nothing of it is clipped by a fold above the transcript.
            val shown=node.getBoundsInRoot()
            val whole=node.getUnclippedBoundsInRoot()
            assertEquals("$label is cut",whole.height.value,shown.height.value,1f)
        }
        // Listening once stays in the footer, whole.
        val once=ui.onNode(hasText("Nghe một lần") and hasClickAction())
        once.assertIsDisplayed()
        assertEquals(once.getUnclippedBoundsInRoot().height.value,once.getBoundsInRoot().height.value,1f)
        // The transcript lines stay reachable below the card.
        val last=hasText("The train is on time.") and hasClickAction()
        list.performScrollToNode(last)
        ui.onNode(last).assertIsDisplayed()
    }

    @Test fun theRailGrowsWithItsLabels() {
        show(668.dp,1069.dp,1f)
        ui.waitUntil(5_000) { ui.onAllNodesWithTag("navigation-rail").fetchSemanticsNodes().size==1 }
        val normal=ui.onNodeWithTag("navigation-rail").getBoundsInRoot().width
        assertEquals(Dimens.rail.value,normal.value,1f)
        show(668.dp,1069.dp,2f)
        ui.waitForIdle()
        val rail=ui.onNodeWithTag("navigation-rail").getBoundsInRoot()
        assertTrue("rail ${rail.width}",rail.width>Dimens.rail*1.3f)
        // Each tab lies inside the rail instead of spilling past its start edge.
        for(label in listOf("Hôm nay","Kênh","Tìm","Thư viện","Sổ từ")) {
            val tab=ui.onNode(hasText(label) and hasAnyAncestor(hasTestTag("navigation-rail"))).getBoundsInRoot()
            assertTrue("$label $tab in $rail",tab.left>=rail.left && tab.right<=rail.right)
        }
    }
}
