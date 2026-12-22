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
    @Test fun retainedRequestSurvivesPanelRecreation() {
        val session=TutorSession(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main))
        val generation=androidx.compose.runtime.mutableIntStateOf(0)
        val result=kotlinx.coroutines.CompletableDeferred<String>()
        ui.setContent { androidx.compose.runtime.key(generation.intValue) { Column { TutorPanel("go","I go home.",session) } } }
        ui.runOnIdle {
            session.expanded=true
            session.draft="Explain the verb"
            session.submit { result.await() }
            session.submit { error("Duplicate") }
            generation.intValue++
        }
        ui.onNodeWithText("Đang xử lý…").assertExists()
        result.complete("Retained answer")
        ui.waitUntil(5000) { session.answer=="Retained answer" }
        ui.runOnIdle { generation.intValue++ }
        ui.onNodeWithText("Explain the verb").assertExists()
        ui.onNodeWithText("Retained answer").assertExists()
    }
    @Test fun aiQuestionRevealsTheAnswerAfterOnePick() {
        val picked=androidx.compose.runtime.mutableStateOf<Int?>(null)
        ui.setContent { Column { AiQuestionView(AiQuestion("Chọn nghĩa",listOf("a","b","c","d"),1,"Vì vậy"),picked.value) { picked.value=it } } }
        ui.onNodeWithText("Vì vậy").assertDoesNotExist()
        ui.onNodeWithText("c").performClick()
        ui.onNodeWithText("Chưa đúng.").assertExists()
        ui.onNodeWithText("b (đáp án đúng)").assertExists()
        ui.onNodeWithText("d").assertIsNotEnabled()
    }
    @Test fun closedByDefaultAndDisclosesDestination() {
        val session=TutorSession(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main))
        ui.setContent { Column { TutorPanel("go","I go home.",session) } }
        ui.onNodeWithText("Khóa API").assertDoesNotExist()
        ui.onNodeWithText("Trợ giảng AI").performClick()
        ui.onNodeWithText("Tới generativelanguage.googleapis.com",substring=true).assertExists()
        ui.onNodeWithText(GEMINI_DATA_USE).assertExists()
        ui.onNodeWithText("Gemini").assertIsSelected().assertIsEnabled()
        ui.onNodeWithText("OpenAI").performClick()
        ui.onNodeWithText("OpenAI").assertIsSelected()
        ui.onNodeWithText("Gemini").assertIsNotSelected()
        ui.onNodeWithText("Tới api.openai.com",substring=true).assertExists()
        ui.onNodeWithText("Anthropic").performClick()
        ui.onNodeWithText("Tới api.anthropic.com",substring=true).assertExists()
        ui.onNodeWithText("I go home.").assertExists()
        ui.onNodeWithText("Lưu khóa trên máy").assertIsNotEnabled()
    }
}
