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
    @Test fun offlineClipWithoutMic() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("clip",".m4a",ctx.cacheDir)
        try {
            ctx.assets.open("sample/audio.m4a").use { input -> file.outputStream().use { input.copyTo(it) } }
            ui.setContent { Column { ShadowPanel(Uri.fromFile(file).toString(),Line(1000,2000,"test")) } }
            ui.onNodeWithText("So giọng theo câu").performClick()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Gốc:",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Ghi giọng của tôi").assertExists()
            ui.onNodeWithText("Đóng so giọng").performClick()
            ui.onNodeWithText("Ghi giọng của tôi").assertDoesNotExist()
        } finally { file.delete() }
    }
}
