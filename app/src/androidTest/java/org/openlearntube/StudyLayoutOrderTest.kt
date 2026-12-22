package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StudyLayoutOrderTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun press(label:String)=button(label).scrollIntoView().performClick()

    // The design puts the study card (cue sentence and its word chips) above the transcript and keeps
    // the listen controls in a footer below it, so a learner reaches the sentence before the list.
    @Test fun studyCardPrecedesTranscriptAndListenStaysInFooter() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        press("Học thử bài mẫu")
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        ui.waitUntil(10000) { ui.onAllNodesWithText("ticket").fetchSemanticsNodes().isNotEmpty() }
        fun top(node:SemanticsNodeInteraction)=node.getUnclippedBoundsInRoot().top
        val cue=ui.onNode(hasText("Can you pick up my ticket?") and !hasClickAction())
        val listen=button("Nghe câu này")
        val word=button("ticket")
        val header=ui.onNodeWithText("Phụ đề cả bài")
        assertTrue(top(cue)<=top(word))
        assertTrue(top(word)<top(header))
        // On a short phone the card fills the list viewport, so bring the header in before
        // checking that the footer stays below it.
        header.performScrollTo()
        assertTrue(top(header)<top(listen))
        listen.assertIsDisplayed()
        press("Ẩn lời")
        ui.onNodeWithText("ticket").assertDoesNotExist()
        ui.onNodeWithText("Phụ đề cả bài").assertDoesNotExist()
        // The bookmark and the study switch live in the app bar, not below the transcript.
        button("Đánh dấu bài").assertIsDisplayed()
        listen.assertIsEnabled()
        val menu=ui.openPlaybackModes()
        button("Lặp câu").assertIsEnabled()
        ui.closePlaybackModes(menu)
        press("Hiện lời")
        word.assertExists()
        // Three fixture rows follow the learning header and nothing follows them; the lesson's
        // actions stay in the app bar at the last line.
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        button("Đánh dấu bài").assertIsDisplayed()
        button("Tắt chế độ Học").assertIsDisplayed()
        ui.onNodeWithText("Tải chỉ âm thanh").assertDoesNotExist()
    }
}
