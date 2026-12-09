package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class CueDisplayUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun currentCueAndTranslationAdvanceDuringPlayback() {
        val hasWord={ word:String -> ui.onAllNodes(hasText(word) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        val button={ text:String -> ui.onNode(hasText(text) and hasClickAction()) }
        button("Học thử bài mẫu cục bộ").performClick()
        ui.waitUntil(15000) { hasWord("Bật chế độ Học") }
        val player=ui.runOnIdle { Playback.running.value!!.engine }
        ui.runOnIdle { player.pause();player.seekTo(0) }
        button("Bật chế độ Học").performScrollTo().performClick()
        ui.waitUntil(10000) { hasWord("learn") }
        // The redesigned study card puts its position row and display toggles above the
        // sentence, so a short phone may need to scroll to the word chips.
        button("learn").performScrollTo().assertIsDisplayed()
        ui.runOnIdle { player.play() }
        ui.waitUntil(10000) {
            hasWord("ticket") && ui.onAllNodesWithText("Bạn có thể lấy vé giúp tôi không?").fetchSemanticsNodes().isNotEmpty()
        }
        button("learn").assertDoesNotExist()
        button("ticket").performScrollTo().performClick()
        ui.waitUntil(10000) {
            ui.onAllNodes(hasText("Vé.") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() &&
                ui.runOnIdle { !player.isPlaying }
        }
        button("Đóng bảng tra").performClick()
        ui.waitUntil(10000) { ui.runOnIdle { player.isPlaying && player.currentPosition>=3000 } }
    }

    @Test fun closingSentenceStaysOpenAfterTheLessonEnds() {
        val hasWord={ word:String -> ui.onAllNodes(hasText(word) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        val button={ text:String -> ui.onNode(hasText(text) and hasClickAction()) }
        button("Học thử bài mẫu cục bộ").performClick()
        ui.waitUntil(15000) { hasWord("Bật chế độ Học") }
        val player=ui.runOnIdle { Playback.running.value!!.engine }
        ui.runOnIdle { player.pause();player.seekTo(6500) }
        button("Bật chế độ Học").performScrollTo().performClick()
        ui.waitUntil(10000) { hasWord("train") }
        // Continuous play runs past the last sentence into the end of the media.
        ui.runOnIdle { player.play() }
        ui.waitUntil(15000) { ui.runOnIdle { player.playbackState==androidx.media3.common.Player.STATE_ENDED } }
        // Let the 100 ms transcript sampler see the ended position several times before checking the card.
        // Its delay runs on the test clock, so advance that clock as well as real time.
        android.os.SystemClock.sleep(500)
        ui.mainClock.advanceTimeBy(500)
        ui.waitForIdle()
        // Pad QA: the card used to fall back to "choose a line" here, so the last sentence could not be looked up.
        ui.onAllNodesWithText("Chọn một dòng lời bên dưới để học câu đó.").assertCountEquals(0)
        // The closing sentence is over, so continuous play has nothing left to stop after.
        ui.onNode(hasText("Liên tục") and isToggleable()).assertIsNotEnabled()
        button("train").performScrollTo().performClick()
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Đóng bảng tra") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        button("Đóng bảng tra").performClick()
    }
}
