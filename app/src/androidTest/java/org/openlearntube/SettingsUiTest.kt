package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Today keeps only the study; the occasional tools sit on Settings, and Back retraces the way in. */
class SettingsUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    private fun page()=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java].page }
    private fun click(label:String)=ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    private fun back()=ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun todayLinksToSettingsAndEachToolReturnsThere() {
        ui.waitUntil(10_000) { ui.onAllNodes(hasText("Hôm nay") and isHeading()).fetchSemanticsNodes().isNotEmpty() }
        val tools=listOf("Phụ đề trên máy" to "captions","Khôi phục dữ liệu học" to "restore","Quyền riêng tư và giấy phép" to "licenses")
        for((label,_) in tools) ui.onAllNodes(hasText(label) and hasClickAction()).assertCountEquals(0)

        click("Cài đặt")
        ui.onNode(hasText("Cài đặt") and isHeading()).assertIsDisplayed()
        assertEquals("settings",page())
        for((label,route) in tools) {
            click(label)
            assertEquals(route,page())
            back()
            assertEquals("settings",page())
            ui.onNode(hasText("Cài đặt") and isHeading()).assertIsDisplayed()
        }
        back()
        assertEquals("home",page())
    }

    @Test fun settingsDeleteAllPracticeRequiresConfirmation() {
        val root=File(ui.activity.noBackupFilesDir,"practice")
        val cue=Line(0,1000,"hello")
        val journal=VoiceJournal(root,"settings-delete-all",cue)
        VoiceJournal.clear(root)
        try {
            journal.writer()(shortArrayOf(1))
            assertEquals(1,journal.list().size)
            click("Cài đặt")
            ui.onNodeWithText("Xóa mọi bản ghi so giọng").performScrollTo().performClick()
            ui.waitUntil(10_000) { ui.onAllNodesWithText("Xóa mọi bản ghi so giọng?").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Không thể hoàn tác.").assertExists()
            ui.onNodeWithText("Hủy").performClick()
            ui.waitUntil(10_000) { ui.onAllNodesWithText("Xóa mọi bản ghi so giọng?").fetchSemanticsNodes().isEmpty() }
            assertEquals(1,journal.list().size)
            ui.onNodeWithText("Xóa mọi bản ghi so giọng").performScrollTo().performClick()
            ui.waitUntil(10_000) { ui.onAllNodesWithText("Xóa mọi bản ghi so giọng?").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Xóa").performClick()
            ui.waitUntil(10_000) { ui.onAllNodesWithText("Đã xóa mọi bản ghi so giọng.").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(0,journal.list().size)
        } finally { VoiceJournal.clear(root) }
    }
}
