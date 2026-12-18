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
            click("Cài đặt")
            click("Quyền riêng tư và giấy phép")
            ui.onNodeWithText("Giấy phép").performScrollTo().assertIsDisplayed()
            ui.onNodeWithText("Bản ghi mặc định chỉ xử lý trong RAM",substring=true).performScrollTo().assertIsDisplayed()
            ui.onNodeWithText("Không gửi âm thanh micro hay bản ghi đi.",substring=true).assertIsDisplayed()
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
            // Back returns to Settings, which opened the page, rather than to Today.
            ui.onNode(hasText("Cài đặt") and isHeading()).assertIsDisplayed()
            ui.onNodeWithText("Quyền riêng tư và giấy phép").performScrollTo().assertIsDisplayed()
        } finally {
            monitors.forEach(instrumentation::removeMonitor)
        }
    }
    @Test fun dependencyNoticesAreReadableOfflineAndDoNotOpenLinks() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val assets=instrumentation.targetContext.assets
        val checks=listOf(
            "Apache-2.0" to "APACHE-2.0.txt",
            "nanojson" to "NANOJSON-NOTICE.txt",
            "Rhino: giấy phép" to "RHINO-LICENSE.txt",
            "Rhino: thông báo" to "RHINO-NOTICE.txt",
            "Protobuf" to "PROTOBUF-LICENSE.txt",
            "Android desugaring: giấy phép" to "DESUGAR-LICENSE.txt",
            "Android desugaring: ngoại lệ Classpath" to "DESUGAR-ADDITIONAL.txt",
            "Phông Be Vietnam Pro" to "BEVIETNAMPRO-OFL.txt",
            "Phông Literata" to "LITERATA-OFL.txt",
            "CrispASR và ggml" to "CRISPASR-NOTICES.txt",
        )
        val filter=IntentFilter(Intent.ACTION_VIEW).apply { addDataScheme("https") }
        val monitor=Instrumentation.ActivityMonitor(filter,Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null),true)
        fun click(label:String) = ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
        instrumentation.addMonitor(monitor)
        try {
            click("Cài đặt")
            click("Quyền riêng tư và giấy phép")
            ui.onNodeWithText("AndroidX, Media3, OkHttp và nanojson: Apache-2.0.",substring=true).assertExists()
            click("Đọc giấy phép thư viện offline")
            for((label,file) in checks) {
                val expected=assets.open("licenses/dependencies/$file").bufferedReader().use { it.readText() }
                check(expected.isNotBlank())
                click("Đọc: $label")
                ui.onNodeWithTag("dependency-notice").performScrollTo().assertIsDisplayed().assertTextEquals(expected)
                click("Đóng: $label")
                ui.onNodeWithTag("dependency-notice").assertDoesNotExist()
            }
            click("Ẩn giấy phép thư viện")
            ui.onNodeWithText("Đọc: Apache-2.0").assertDoesNotExist()
            ui.runOnIdle { assertEquals(0,monitor.hits) }
            Log.i("OLT-Notices","dependencyTexts=${checks.size} noImplicitExternalIntent=true")
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

}
