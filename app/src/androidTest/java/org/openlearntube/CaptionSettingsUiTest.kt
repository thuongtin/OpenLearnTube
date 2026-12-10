package org.openlearntube

import android.content.Context
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import android.app.Application
import java.io.File
import java.io.RandomAccessFile

/**
 * The on-device captions page with a model already in place: it shows the model and its size,
 * keeps the opt-in switch, and deleting the model returns it to the download offer. Nothing is
 * downloaded: the model is a sparse file of the pinned size with the verified marker beside it.
 */
class CaptionSettingsUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private val dir=File(context.filesDir,"models")

    private fun seed(model:AsrModel) {
        dir.mkdirs()
        RandomAccessFile(File(dir,model.file),"rw").use { it.setLength(model.bytes) }
        File(dir,model.file+".verified").writeText(model.sha256)
    }

    @Test fun anInstalledModelShowsItsSizeAndCanBeDeleted() {
        assumeTrue("this build carries no caption runner",File(context.applicationInfo.nativeLibraryDir,CrispAsr.BINARY).isFile)
        val prefs=context.getSharedPreferences("olt-asr",Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        dir.deleteRecursively()
        seed(AsrModel.Q8)
        try {
            ui.onNode(hasText("Phụ đề trên máy") and hasClickAction()).performScrollTo().performClick()
            ui.waitUntil(5_000) { ui.onAllNodesWithText("Đã tải",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Đã tải (Q8_0). Dùng 504 MB bộ nhớ máy.").assertIsDisplayed()
            ui.onNodeWithText("chính tả Mỹ",substring=true).performScrollTo().assertIsDisplayed()

            ui.onNodeWithTag("asr-enabled").assertIsOff().performClick().assertIsOn()
            assertEquals(true,prefs.getBoolean("enabled",false))

            ui.onNode(hasText("Xóa model") and hasClickAction()).performScrollTo().performClick()
            ui.onNodeWithText("Xóa model?").assertIsDisplayed()
            ui.onNodeWithText("Giải phóng 504 MB.").assertIsDisplayed()
            ui.onNode(hasText("Xóa") and hasClickAction()).performClick()
            ui.waitUntil(5_000) { ui.onAllNodes(hasText("Tải model") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Mặc định chỉ tải qua Wi-Fi",substring=true).assertIsDisplayed()
            assertFalse(File(dir,AsrModel.Q8.file).exists())
            assertEquals(0,dir.listFiles().orEmpty().size)
            Log.i("OLT-AsrSettings","installedShown=true switchSaved=true deleteReturnsToOffer=true noDownload=true")
        } finally {
            dir.deleteRecursively()
            prefs.edit().clear().commit()
        }
    }

    @Test fun theModelComesOnlyOverAnUnmeteredNetworkUnlessAllowed() = runBlocking<Unit> {
        val urls=mutableListOf<String>()
        val scratch=File(context.cacheDir,"asr-gate").apply { deleteRecursively();mkdirs() }
        var network=NetworkKind.NONE
        val store=ModelStore(scratch,fetch={ url,_ -> urls+=url;throw ModelFailure("offline fixture") })
        val c=OnDeviceCaptions(context.applicationContext as Application,this,store=store,network={ network },totalRam={ 8L shl 30 })
        try {
            c.download()
            assertEquals(ModelProblem.OFFLINE,c.problem)
            network=NetworkKind.METERED
            c.download()
            assertEquals(ModelProblem.METERED,c.problem)
            assertEquals(emptyList<String>(),urls)
            c.download(allowMetered=true)
            withTimeout(5_000) { while(c.problem==null || c.transfer!=null) delay(20) }
            assertEquals(ModelProblem.FAILED,c.problem)
            assertEquals(listOf(AsrModel.Q8.url),urls)
            network=NetworkKind.UNMETERED
            urls.clear()
            c.download()
            withTimeout(5_000) { while(c.problem==null || c.transfer!=null) delay(20) }
            assertEquals(listOf(AsrModel.Q8.url),urls)
            Log.i("OLT-AsrSettings","offlineBlocked=true meteredAsks=true meteredAllowedOnce=true unmeteredDownloads=true")
        } finally {
            scratch.deleteRecursively()
        }
    }
}
