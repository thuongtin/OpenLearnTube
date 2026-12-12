package org.openlearntube

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.*

class TutorUiTest {
    @get:Rule val ui=createComposeRule()
    @Test fun vaultRoundTripAndIsolation() {
        val ctx=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val host=java.util.UUID.randomUUID().toString()+".invalid"
        val vault=AiVault(ctx,host)
        val value=java.util.UUID.randomUUID().toString()
        try {
            vault.save(value)
            Assert.assertTrue(vault.exists())
            Assert.assertTrue(value==vault.read())
            Assert.assertFalse(AiVault(ctx,"other.$host").exists())
            Assert.assertFalse(ctx.getSharedPreferences("ai",0).getString("olt.ai.$host",null).orEmpty().contains(value))
        } finally { vault.forget() }
        Assert.assertFalse(vault.exists())
    }
    @Test fun closedByDefaultAndDisclosesDestination() {
        ui.setContent { Column { TutorPanel("go","I go home.") } }
        ui.onNodeWithText("Khóa API").assertDoesNotExist()
        ui.onNodeWithText("Trợ giảng AI").performClick()
        ui.onNodeWithText("Tới api.openai.com",substring=true).assertExists()
        ui.onNodeWithText("Anthropic").performClick()
        ui.onNodeWithText("Tới api.anthropic.com",substring=true).assertExists()
        ui.onNodeWithText("I go home.").assertExists()
        ui.onNodeWithText("Lưu khóa trên máy").assertIsNotEnabled()
    }
}
