package org.openlearntube

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The Gemini key can be entered, replaced and deleted on Settings, and is never shown again. */
class GeminiKeySettingUiTest {
    private val vault=AiVault(ApplicationProvider.getApplicationContext<Context>(),GEMINI_HOST)
    @Before fun noKeyBefore()=vault.forget()
    @After fun noKeyAfter()=vault.forget()
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    private fun desk()=ViewModelProvider(ui.activity)[Desk::class.java]
    private fun appears(text:String)=ui.waitUntil(10_000) { ui.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    // A touch can miss while the keyboard is still moving the page, so act on the button itself.
    private fun click(label:String)=ui.onNode(hasText(label) and hasClickAction()).performScrollTo()
        .performSemanticsAction(SemanticsActions.OnClick)
    private fun enter(label:String,value:String)=ui.onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(value)

    @Test fun savesReplacesAndDeletesTheKeyWithoutShowingIt() {
        ui.runOnUiThread { desk().navigate("settings") }
        appears("Chưa có khóa Gemini.")
        enter("Khóa API Gemini","  first-test-key-123 ")
        click("Lưu khóa Gemini")
        appears("Đã lưu khóa.")
        assertEquals("first-test-key-123",vault.read())
        ui.onNodeWithText("first-test-key-123",substring=true).assertDoesNotExist()
        enter("Khóa API Gemini mới","second-test-key-456")
        click("Thay khóa Gemini")
        ui.waitUntil(10_000) { vault.read()=="second-test-key-456" }
        click("Xóa khóa Gemini")
        ui.onNodeWithText("Xóa").performClick()
        appears("Chưa có khóa Gemini.")
    }

    @Test fun rejectsAKeyThatCannotBeOne() {
        ui.runOnUiThread { desk().navigate("settings") }
        appears("Chưa có khóa Gemini.")
        enter("Khóa API Gemini","short")
        click("Lưu khóa Gemini")
        appears("Khóa không hợp lệ. Hãy dán lại đúng khóa API.")
        ui.onNodeWithText("Chưa có khóa Gemini.").assertExists()
    }

    @Test fun backFromSettingsReturnsToThePageThatNeededTheKey() {
        ui.runOnUiThread { desk().navigate("vocab"); desk().openSettings() }
        appears("Chưa có khóa Gemini.")
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.runOnIdle { assertEquals("vocab",desk().page) }
    }
}
