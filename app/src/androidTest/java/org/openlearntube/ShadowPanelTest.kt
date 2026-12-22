package org.openlearntube

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.*

class ShadowPanelTest {
    @get:Rule val ui=createComposeRule()
    @Test fun offlineClipWithoutMic() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("clip",".m4a",ctx.cacheDir)
        try {
            ctx.assets.open("sample/audio.m4a").use { input -> file.outputStream().use { input.copyTo(it) } }
            ui.setContent { Column(Modifier.verticalScroll(rememberScrollState())) { ShadowPanel(Uri.fromFile(file).toString(),Line(1000,2000,"test")) } }
            ui.onNodeWithText("So giọng theo câu").performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Gốc:",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Ghi giọng của tôi").assertExists()
            // Gemini help stays closed until asked for, and sending the voice needs its own consent.
            ui.onNodeWithText("Đọc câu mẫu").assertDoesNotExist()
            ui.onNodeWithText("Giọng mẫu và nhận xét (Gemini)").performScrollTo().performClick()
            // The chosen mode is marked as selected, not shown as a locked button.
            ui.onNodeWithText("Đọc câu mẫu").assertIsSelected().assertIsEnabled()
            ui.onNodeWithText("Nhận xét giọng tôi").assertIsNotSelected().assertIsEnabled()
            ui.onNodeWithText("Nhận xét giọng tôi").performScrollTo().performClick()
            ui.onNodeWithText("Nhận xét giọng tôi").assertIsSelected().assertIsEnabled()
            ui.onNodeWithText("Đọc câu mẫu").assertIsNotSelected().assertIsEnabled()
            ui.onNodeWithContentDescription("Đồng ý gửi bản ghi giọng của tôi").assertIsOff()
            ui.onNodeWithText("Hãy ghi giọng của bạn trước.").assertExists()
            ui.onNodeWithText("Đóng so giọng").performScrollTo().performClick()
            ui.onNodeWithText("Ghi giọng của tôi").assertDoesNotExist()
        } finally { file.delete() }
    }

    @Test fun nothingRecordsWhileSomethingElseHoldsTheMicrophone() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("clip",".m4a",ctx.cacheDir)
        try {
            ctx.assets.open("sample/audio.m4a").use { input -> file.outputStream().use { input.copyTo(it) } }
            ui.setContent { Column(Modifier.verticalScroll(rememberScrollState())) {
                ShadowPanel(Uri.fromFile(file).toString(),Line(1000,2000,"test"),blocked=true)
            } }
            ui.onNodeWithText("So giọng theo câu").performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Gốc:",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Ghi giọng của tôi").assertIsNotEnabled()
        } finally { file.delete() }
    }
    @Test fun liveTalkIsClosedAndWithoutConsentByDefault() {
        ui.setContent { Column(Modifier.verticalScroll(rememberScrollState())) { GeminiLive("How are you?") } }
        ui.onNodeWithContentDescription("Đồng ý gửi giọng nói trực tiếp của tôi").assertDoesNotExist()
        ui.onNodeWithText("Luyện nói trực tiếp (Gemini)").performClick()
        ui.onNodeWithContentDescription("Đồng ý gửi giọng nói trực tiếp của tôi").assertIsOff()
        ui.onNodeWithText("Bắt đầu nói chuyện").assertDoesNotExist()
        ui.waitUntil(5000) { ui.onAllNodesWithText("Cần khóa Gemini để bắt đầu luyện nói.").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Đóng luyện nói trực tiếp").performScrollTo().performClick()
        ui.onNodeWithText("How are you?").assertDoesNotExist()
    }
}
