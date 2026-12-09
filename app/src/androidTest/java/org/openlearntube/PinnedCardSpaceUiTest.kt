package org.openlearntube

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * A phone-sized study pane just past the pinning height, with large text: the player and the
 * footer leave too little room to pin the sentence card and still show the transcript, so the card
 * scrolls with it and every line stays reachable.
 */
class PinnedCardSpaceUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())

    @Test fun theTranscriptKeepsItsRoomUnderATallPlayer() {
        // MainActivity connects the playback service; the test only resizes its content.
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        ui.runOnUiThread { ui.activity.setContent {
            val base=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density,1.3f)) {
                Box(Modifier.wrapContentSize(Alignment.TopStart,unbounded=true).requiredSize(400.dp,780.dp)) { App(desk) }
            }
        } }
        button("Học thử bài mẫu cục bộ").scrollIntoView().performClick()
        ui.waitUntil(15_000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        button("Bật chế độ Học").performClick()
        ui.waitUntil(10_000) { ui.onAllNodesWithText("ticket").fetchSemanticsNodes().isNotEmpty() }
        val list=ui.onNodeWithTag("lesson-list")
        val height=list.getUnclippedBoundsInRoot().height
        // 160 dp of transcript at 130% body text; pinning the card here would leave about 160 dp.
        assertTrue("transcript is only $height tall",height>=200.dp)
        // The card scrolls with the transcript instead of sitting above it.
        val cue=ui.onAllNodes(hasText("Can you pick up my ticket?") and !hasClickAction())[0]
        assertTrue(cue.getUnclippedBoundsInRoot().top>=list.getUnclippedBoundsInRoot().top)
        val last=hasText("The train is on time.") and hasClickAction()
        list.performScrollToNode(last)
        ui.onNode(last).assertIsDisplayed().performClick()
        ui.waitUntil(5_000) { ui.runOnIdle { Playback.running.value!!.engine.currentPosition>=6000 } }
        ui.runOnIdle { Playback.running.value!!.engine.pause() }
    }
}
