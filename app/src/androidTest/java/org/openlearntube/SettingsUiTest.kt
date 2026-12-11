package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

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
}
