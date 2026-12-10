package org.openlearntube

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.OpenLearnTubeTheme

/** The transcript follows the playing line until the learner scrolls it away by hand (V7). */
class TranscriptFollowUiTest {
    @get:Rule val ui=createComposeRule()
    private val lines=(0 until 60).map { Line(it*2000L,it*2000L+1500,"Line number $it") }
    private var playing by mutableStateOf<Line?>(null)

    private fun show(follow:Boolean=true,lines:List<Line> =this.lines) {
        ui.setContent {
            OpenLearnTubeTheme(dark=false) {
                TranscriptList(rememberLazyListState(),lines,playing,showLines=true,follow=follow,screenReader=false,onChoose={},
                    modifier=Modifier.height(320.dp)) { Text("Header") }
            }
        }
    }
    private fun row(i:Int)=ui.onNode(hasText("Line number $i") and hasClickAction())

    @Test fun playingLineScrollsIntoView() {
        show()
        ui.runOnIdle { playing=lines[40] }
        ui.waitUntil(5000) { row(40).isDisplayed() }
        // One line of context stays above the playing one.
        row(39).assertIsDisplayed()
        ui.runOnIdle { playing=lines[41] }
        ui.waitForIdle()
        row(41).assertIsDisplayed()
    }

    @Test fun aHandScrollPausesFollowingUntilResumed() {
        show()
        ui.runOnIdle { playing=lines[30] }
        ui.waitUntil(5000) { row(30).isDisplayed() }
        // The learner drags back up to read earlier lines.
        repeat(4) { ui.onNodeWithTag("lesson-list").performTouchInput { swipeDown() } }
        ui.waitForIdle()
        row(30).assertIsNotDisplayed()
        ui.runOnIdle { playing=lines[31] }
        ui.waitForIdle()
        row(31).assertIsNotDisplayed()
        button("Về câu đang phát").assertIsDisplayed().performClick()
        ui.waitUntil(5000) { row(31).isDisplayed() }
        ui.onNode(hasText("Về câu đang phát") and hasClickAction()).assertDoesNotExist()
    }

    @Test fun aHandScrollIsNeverUndoneByTheClock() {
        show()
        ui.runOnIdle { playing=lines[30] }
        ui.waitUntil(5000) { row(30).isDisplayed() }
        repeat(4) { ui.onNodeWithTag("lesson-list").performTouchInput { swipeDown() } }
        ui.waitForIdle()
        row(30).assertIsNotDisplayed()
        // A paused lesson, or a cue looping in place, leaves the line unchanged: nothing may pull the list back.
        idleFor(8000)
        row(30).assertIsNotDisplayed()
        button("Về câu đang phát").assertIsDisplayed()
    }

    @Test fun leavingThePlayingLineInViewKeepsFollowing() {
        show()
        ui.runOnIdle { playing=lines[30] }
        ui.waitUntil(5000) { row(30).isDisplayed() }
        // A short drag that keeps the playing line on screen gives the list straight back to playback.
        ui.onNodeWithTag("lesson-list").performTouchInput { swipeUp(startY=centerY,endY=centerY-30f,durationMillis=400) }
        ui.waitForIdle()
        row(30).assertIsDisplayed()
        ui.runOnIdle { playing=lines[45] }
        ui.waitUntil(5000) { row(45).isDisplayed() }
    }

    @Test fun playbackReachingTheReadPlaceDoesNotTakeTheListBack() {
        show()
        ui.runOnIdle { playing=lines[30] }
        ui.waitUntil(5000) { row(30).isDisplayed() }
        // The learner reads ahead with a slow drag, so the list stops where the finger does.
        ui.onNodeWithTag("lesson-list").performTouchInput { swipeUp(startY=bottom-10f,endY=top+10f,durationMillis=800) }
        ui.waitForIdle()
        row(30).assertIsNotDisplayed()
        // Playback catches up with a line the resting list shows, then moves on past the bottom.
        val reached=(31 until 60).first { row(it).isDisplayed() }+1
        ui.runOnIdle { playing=lines[reached] }
        ui.waitForIdle()
        ui.runOnIdle { playing=lines[reached+12] }
        ui.waitForIdle()
        row(reached).assertIsDisplayed()
        row(reached+12).assertIsNotDisplayed()
        button("Về câu đang phát").assertIsDisplayed()
    }

    @Test fun choosingALineGivesTheListBack() {
        var chosen:Line?=null
        ui.setContent {
            OpenLearnTubeTheme(dark=false) {
                TranscriptList(rememberLazyListState(),lines,playing,showLines=true,follow=true,screenReader=false,
                    onChoose={ chosen=it; playing=it },modifier=Modifier.height(320.dp)) { Text("Header") }
            }
        }
        ui.runOnIdle { playing=lines[30] }
        ui.waitUntil(5000) { row(30).isDisplayed() }
        repeat(2) { ui.onNodeWithTag("lesson-list").performTouchInput { swipeDown() } }
        ui.waitForIdle()
        // A line near the top: the chip floats over the bottom of the list.
        val picked=(0 until 30).first { row(it).isDisplayed() }+1
        row(picked).performClick()
        ui.runOnIdle { assertEquals(lines[picked],chosen) }
        ui.runOnIdle { playing=lines[picked+15] }
        ui.waitUntil(5000) { row(picked+15).isDisplayed() }
    }

    @Test fun aTallEarlierLineNeverPushesThePlayingLineOffScreen() {
        // Line 29 wraps far past the 320 dp list, as long captions do at large text sizes.
        val tall=lines.mapIndexed { i,l -> if(i==29) l.copy(text="Line number 29 "+"with many more words ".repeat(80)) else l }
        show(lines=tall)
        ui.runOnIdle { playing=tall[30] }
        ui.waitUntil(5000) { row(30).isDisplayed() }
        ui.waitForIdle()
        row(30).assertIsDisplayed()
    }

    @Test fun followOffLeavesTheListAlone() {
        show(follow=false)
        ui.runOnIdle { playing=lines[40] }
        ui.waitForIdle()
        row(40).assertIsNotDisplayed()
        ui.onNodeWithText("Header").assertIsDisplayed()
    }

    /** Lets real and test time pass together, since a pause may be measured on either clock. */
    private fun idleFor(ms:Long) {
        repeat((ms/250).toInt()) { ui.mainClock.advanceTimeBy(250);Thread.sleep(250) }
        ui.waitForIdle()
    }
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
}
