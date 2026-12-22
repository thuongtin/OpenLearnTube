package org.openlearntube

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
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
        ui.waitUntil(5000) { ui.onAllNodesWithText("Cần khóa Gemini để dùng tính năng này.").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun aSavedGeminiKeyIsManagedInSettingsNotDeletedHere() {
        val ctx=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val vault=AiVault(ctx,GEMINI_HOST)
        vault.save("not-a-real-key")
        try {
            ui.setContent {
                CompositionLocalProvider(LocalOpenSettings provides {}) {
                    Column { AiConsent(GEMINI_HOST,"Gửi đến Google",true){ error("Unexpected send") } }
                }
            }
            ui.waitUntil(5000) { ui.onAllNodesWithText("Gửi đến Google").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Quản lý khóa Gemini trong Cài đặt").assertExists()
            ui.onNodeWithText("Xóa khóa").assertDoesNotExist()
        } finally { vault.forget() }
    }
    @Test fun offersTheSettingsEntryOnlyWhenAGeminiKeyIsMissing() {
        var opened=0
        ui.setContent {
            CompositionLocalProvider(LocalOpenSettings provides { opened++ }) {
                Column { AiConsent(GEMINI_HOST,"Gửi đến Google",true){ error("Unexpected send") } }
            }
        }
        ui.waitForIdle()
        ui.onNodeWithText("Khóa API").assertExists()
        ui.onNodeWithText("Quản lý khóa Gemini trong Cài đặt").performClick()
        ui.runOnIdle { Assert.assertEquals(1,opened) }
    }
}
