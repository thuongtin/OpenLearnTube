package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import androidx.test.platform.app.InstrumentationRegistry

class LearningUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun saveReviewAndQuiz() {
        val db=StudyDb.get(ui.activity).dao()
        // Use a separate context/sentence unique to this test; remove only this test's card afterward.
        ui.onNodeWithText("Học thử bài mẫu cục bộ").performScrollTo().performClick()
        ui.waitUntil(20000){ui.onAllNodesWithText("Bật chế độ Học").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("Bật chế độ Học").performClick()
        ui.runOnIdle {
            val p=Playback.running.value!!;p.engine.pause();p.engine.seekTo(3300)
        }
        ui.waitUntil(5000){ui.onAllNodesWithText("pick").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("pick").performScrollTo().performClick()
        ui.onNodeWithText("Thêm từ sau").performScrollTo().performClick()
        ui.onNodeWithText("pick up",substring=false).assertExists()
        ui.waitUntil(20000){ui.onAllNodesWithText("Đang mở từ điển…").fetchSemanticsNodes().isEmpty()}
        ui.onNodeWithText("Nghĩa đã chọn hoặc ghi riêng").performScrollTo().performTextReplacement("đón ai đó")
        ui.onNodeWithText("Lưu từ và câu").performScrollTo().performClick()
        ui.waitUntil(10000){runBlocking {db.cards().first().any{it.word()=="pick up" && it.gloss=="đón ai đó"}}}
        val saved=runBlocking {db.cards().first().first {it.word()=="pick up" && it.gloss=="đón ai đó"}}
        try {
            ui.onNodeWithText("Hôm nay").performClick()
            ui.onNodeWithText("Ôn thẻ đến hạn").performScrollTo().performClick()
            ui.onNodeWithText("Lật thẻ").performClick()
            ui.onNodeWithText("Nhớ").performScrollTo().performClick()
            ui.onNodeWithText("Hôm nay").performClick()
            ui.waitUntil(10000){ui.onAllNodesWithText("Quiz từ câu đã lưu").fetchSemanticsNodes().size==1}
            ui.onNodeWithText("Quiz từ câu đã lưu").performScrollTo().performClick()
            val before=runBlocking {db.schedule(saved.id)}
            ui.onNodeWithText("Điền từ hoặc cụm").performTextInput("wrong")
            ui.onNodeWithText("Kiểm tra").performScrollTo().performClick()
            ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
            ui.onNodeWithText("Điền từ hoặc cụm").performTextReplacement("pick up")
            ui.onNodeWithText("Kiểm tra").performScrollTo().performClick()
            ui.onNodeWithText("Đúng!").assertExists()
            assertEquals(before,runBlocking {db.schedule(saved.id)})
        } finally {runBlocking {db.delete(saved.id)}}
    }
}
