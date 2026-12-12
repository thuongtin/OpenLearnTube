package org.openlearntube

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.*

class GeminiConsentTest {
    @get:Rule val ui=createComposeRule()
    @Test fun noSendWithoutKey() {
        ui.setContent { Column { AiConsent(GEMINI_HOST,"Gửi đến Google",true){ error("Unexpected send") } } }
        ui.onNodeWithText(GEMINI_HOST,substring=true).assertExists()
        ui.onNodeWithText("Gửi đến Google").assertDoesNotExist()
        ui.onNodeWithText("Lưu khóa trên máy").assertIsNotEnabled()
    }
}
