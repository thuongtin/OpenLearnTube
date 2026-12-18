package org.openlearntube

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.*

class ShadowPanelTest {
    @get:Rule val ui=createComposeRule()
    @Test fun onlineClipExplainsOfflineDownload() {
        ui.setContent { Column { ShadowPanel("https://example.com/video",Line(1000,2000,"test")) } }
        ui.onNodeWithText("So giọng theo câu").performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithText("Nếu bài có gói tải",substring=true).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("chọn gói có âm thanh",substring=true).assertExists()
        ui.onNodeWithText("mở gói đó trong Thư viện",substring=true).assertExists()
    }

    @Test fun offlineClipWithoutMic() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("clip",".m4a",ctx.cacheDir)
        try {
            ctx.assets.open("sample/audio.m4a").use { input -> file.outputStream().use { input.copyTo(it) } }
            ui.setContent { Column { ShadowPanel(Uri.fromFile(file).toString(),Line(1000,2000,"test")) } }
            ui.onNodeWithText("So giọng theo câu").performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Gốc:",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Ghi giọng của tôi").assertExists()
            ui.onNodeWithText("So sánh giọng của bạn",substring=true).assertExists()
            ui.onNodeWithText("Tự động lưu bản ghi mới trên máy").assertExists()
            ui.onNodeWithText("Bản đã lưu vẫn nằm trên máy.",substring=true).assertExists()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Chưa có bản ghi nào được lưu cho câu này.").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Chưa có bản ghi nào được lưu cho câu này.").assertExists()
            ui.onNodeWithContentDescription("Tự động lưu bản ghi mới trên máy").performClick()
            ui.onNodeWithContentDescription("Tự động lưu bản ghi mới trên máy").assertIsOn()
            ui.onNodeWithText("Đóng so giọng").performClick()
            ui.onNodeWithText("So giọng theo câu").performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Gốc:",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithContentDescription("Tự động lưu bản ghi mới trên máy").assertIsOff()
            ui.onNodeWithText("Đóng so giọng").performClick()
            ui.onNodeWithText("Ghi giọng của tôi").assertDoesNotExist()
        } finally { file.delete() }
    }

    @Test fun savedClipActionsNameTheirClip() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("clip",".m4a",ctx.cacheDir)
        val cue=Line(1000,2000,"test")
        val lesson="shadow-panel-test"
        val root=File(ctx.noBackupFilesDir,"practice")
        VoiceJournal.clear(root)
        try {
            ctx.assets.open("sample/audio.m4a").use { input -> file.outputStream().use { input.copyTo(it) } }
            VoiceJournal(root,lesson,cue).writer()(ShortArray(1600))
            ui.setContent { Column { ShadowPanel(Uri.fromFile(file).toString(),cue,lesson) } }
            ui.onNodeWithText("So giọng theo câu").performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Bản ghi đã lưu cho câu này: 1").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Nghe bản ghi",substring=true).assertExists()
            ui.onNodeWithText("Xóa bản ghi",substring=true).assertExists()
            ui.onNodeWithText("Xóa bản ghi",substring=true).performClick()
            ui.onNodeWithText("Xóa bản ghi này?").assertExists()
            ui.onNodeWithText("Không thể hoàn tác.").assertExists()
            ui.onNodeWithText("Hủy").performClick()
            ui.onNodeWithText("Xóa bản ghi này?").assertDoesNotExist()
            ui.onNodeWithText("Xóa bản ghi",substring=true).performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Xóa bản ghi này?").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Xóa").performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Chưa có bản ghi nào được lưu cho câu này.").fetchSemanticsNodes().isNotEmpty() }
        } finally { VoiceJournal.clear(root); file.delete() }
    }
}
