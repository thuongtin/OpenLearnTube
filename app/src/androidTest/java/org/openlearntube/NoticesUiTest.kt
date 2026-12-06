package org.openlearntube

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.os.PatternMatcher
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NoticesUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun dictionaryScopeSourceLinksAndFullLocalLicense() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val assets=instrumentation.targetContext.assets
        val license=assets.open("dictionary/LICENSE-CC-BY-SA-4.0.txt").bufferedReader().use{it.readText()}
        val notice=assets.open("dictionary/NOTICE.md").bufferedReader().use{it.readText()}
        fun monitor(authority:String?=null,path:String?=null):Instrumentation.ActivityMonitor {
            val filter=IntentFilter(Intent.ACTION_VIEW).apply {
                addDataScheme("https")
                if(authority!=null) addDataAuthority(authority,null)
                if(path!=null) addDataPath(path,PatternMatcher.PATTERN_LITERAL)
            }
            return Instrumentation.ActivityMonitor(filter,Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null),true)
        }
        val wiktionary=monitor("vi.wiktionary.org","/")
        val enjoy=monitor("github.com","/thuongtin/everyone-can-use-english/tree/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/dictionaries")
        val unexpected=monitor()
        val monitors=listOf(wiktionary,enjoy,unexpected)
        fun click(label:String) = ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
        monitors.forEach(instrumentation::addMonitor)
        try {
            click("Quyền riêng tư và giấy phép")
            ui.onNodeWithText("Giấy phép").assertIsDisplayed()
            ui.onNodeWithText("en-vi.archive",substring=true).performScrollTo().assertIsDisplayed()
            ui.onNodeWithText("các sửa chữa biên tập",substring=true).performScrollTo().assertIsDisplayed()
            ui.onNodeWithText(notice).assertExists()
            ui.onNodeWithText(license).assertDoesNotExist()
            click("Đọc toàn văn CC BY-SA 4.0 offline")
            ui.onNodeWithText(license).performScrollTo().assertIsDisplayed().assertTextEquals(license)
            click("Ẩn toàn văn giấy phép")
            ui.onNodeWithText(license).assertDoesNotExist()
            ui.runOnIdle { assertEquals(listOf(0,0,0),monitors.map{it.hits}) }
            Log.i("OLT-Notices","archiveScope=true editorialSummary=true fullPackagedLicenseOffline=true noImplicitExternalIntent=true")
            click("Mở nguồn Wiktionary tiếng Việt")
            click("Mở bộ dữ liệu Enjoy")
            ui.runOnIdle { assertEquals(listOf(1,1,0),monitors.map{it.hits}) }
            Log.i("OLT-Notices","twoExpectedSourceIntentsIntercepted=true")
            ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
            ui.onNodeWithText("Quyền riêng tư và giấy phép").performScrollTo().assertIsDisplayed()
        } finally {
            monitors.forEach(instrumentation::removeMonitor)
        }
    }
}
