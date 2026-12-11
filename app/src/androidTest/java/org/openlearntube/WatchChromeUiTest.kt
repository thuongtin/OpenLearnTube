package org.openlearntube

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.media3.ui.PlayerView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** The lesson's app bar, its video frame and its one-row footer. */
class WatchChromeUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())

    private fun openSample():Desk {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        button("Học thử bài mẫu").scrollIntoView().performClick()
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Tắt chế độ Học") and hasClickAction()).fetchSemanticsNodes().size==1 }
        return desk
    }

    @Test fun backTitleAndLessonActionsShareOneBar() {
        openSample()
        val bar=ui.onNodeWithTag("watch-top-bar").getBoundsInRoot()
        val title=ui.onNode(hasText("Bài mẫu: At the station") and isHeading()).assertIsDisplayed()
        for(node in listOf(button("Quay lại"),button("Tắt chế độ Học"),button("Đánh dấu bài"),title)) {
            val box=node.assertIsDisplayed().getBoundsInRoot()
            assertTrue("$box is outside the bar $bar",box.top>=bar.top-1.dp && box.bottom<=bar.bottom+1.dp)
        }
        // The bar replaces the separate back row: it is the only row above the video.
        val frame=ui.onNodeWithTag("player-frame").getBoundsInRoot()
        assertTrue("player starts at ${frame.top}, bar ends at ${bar.bottom}",frame.top>=bar.bottom)
        assertTrue(frame.top-bar.bottom<=8.dp)
        // Leaving study moves the switch's label, not the switch.
        button("Tắt chế độ Học").performClick()
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Bật chế độ Học") and hasClickAction()).fetchSemanticsNodes().size==1 }
        val off=button("Bật chế độ Học").getBoundsInRoot()
        assertTrue(off.top>=bar.top-1.dp && off.bottom<=bar.bottom+1.dp)
    }

    @Test fun lessonOpensInStudyMode() {
        val desk=openSample()
        assertTrue(ui.runOnIdle { desk.learning })
        // The whole-lesson captions show without a tap on the Study switch.
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Phụ đề cả bài") and isHeading()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun videoFrameHasTheVideoShape() {
        openSample()
        val player=ui.runOnIdle { Playback.running.value!!.engine }
        ui.waitUntil(10000) { ui.runOnIdle { player.videoSize.width>0 } }
        ui.waitForIdle()
        val frame=ui.onNodeWithTag("player-frame").getBoundsInRoot()
        val size=ui.runOnIdle { player.videoSize }
        val expected=size.width*size.pixelWidthHeightRatio/size.height
        val actual=(frame.right-frame.left)/(frame.bottom-frame.top)
        assertTrue("frame $frame has aspect $actual, video $expected",abs(actual-expected)<.03f)
    }

    @Test fun speedIsAMenuInTheFooterRow() {
        val desk=openSample()
        // The engine outlives a test, and another test may leave it at a speed outside the menu.
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000);setPlaybackSpeed(1f) } }
        ui.waitUntil(10000) { ui.onAllNodesWithText("ticket").fetchSemanticsNodes().isNotEmpty() }
        // A short window keeps only the listen button in the footer and puts the speeds inline.
        if(ui.onAllNodes(hasText("Tốc độ 1.0×") and hasClickAction()).fetchSemanticsNodes().isEmpty()) {
            ui.onAllNodesWithText("1.0×").fetchSemanticsNodes().isNotEmpty().let(::assertTrue)
            return
        }
        val listen=button("Nghe câu này").getBoundsInRoot()
        val speed=button("Tốc độ 1.0×").assertIsDisplayed().getBoundsInRoot()
        // One footer row: the speed sits beside the sentence controls, not on a row of its own.
        assertTrue("speed $speed and listen $listen",speed.top<listen.bottom && speed.bottom>listen.top)
        button("Tốc độ 1.0×").performClick()
        val radio=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.RadioButton)
        for((_,label) in studySpeeds) ui.onNode(hasText(label) and radio).assertIsDisplayed()
        ui.onNode(hasText("1.0×") and radio).assertIsSelected()
        ui.onNode(hasText("1.25×") and radio).performClick()
        ui.waitUntil(5000) { ui.runOnIdle { Playback.running.value!!.engine.playbackParameters.speed==1.25f } }
        button("Tốc độ 1.25×").assertIsDisplayed()
        ui.runOnIdle { Playback.running.value!!.engine.setPlaybackSpeed(1f) }
        assertEquals(Sample.id,desk.video?.id)
    }

    @Test fun studySwitchKeepsThePlayerViewAttached() {
        openSample()
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        ui.waitForIdle()
        val root=ui.activity.window.decorView
        val before=ui.runOnIdle { playerViews(root).single() }
        var detached=0
        ui.runOnIdle {
            before.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v:View) {}
                override fun onViewDetachedFromWindow(v:View) { detached++ }
            })
        }
        // A re-attached SurfaceView loses the paused frame, which showed as a black video.
        button("Tắt chế độ Học").performClick()
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Bật chế độ Học") and hasClickAction()).fetchSemanticsNodes().size==1 }
        ui.waitForIdle()
        ui.runOnIdle {
            assertEquals(0,detached)
            assertSame(before,playerViews(root).single())
        }
        button("Bật chế độ Học").performClick()
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Tắt chế độ Học") and hasClickAction()).fetchSemanticsNodes().size==1 }
        ui.waitForIdle()
        ui.runOnIdle { assertEquals(0,detached) }
    }

    private fun playerViews(view:View):List<PlayerView> = when(view) {
        is PlayerView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { playerViews(view.getChildAt(it)) }
        else -> emptyList()
    }
}
