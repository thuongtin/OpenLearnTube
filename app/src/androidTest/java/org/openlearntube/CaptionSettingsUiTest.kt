package org.openlearntube

import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import android.app.Application
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.concurrent.CountDownLatch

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
            ui.onNode(hasText("Cài đặt") and hasClickAction()).performClick()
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
        val store=ModelStore(scratch,fetch={ url,_,_ -> urls+=url;throw ModelFailure("offline fixture") })
        var held=0
        var released=0
        val c=OnDeviceCaptions(context.applicationContext as Application,this,store=store,network={ network },totalRam={ 8L shl 30 },
            hold={ held++;NetworkHold(null) { released++ } })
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
            // Only the download without mobile-data consent is held to the network, and let go after.
            assertEquals(1,held)
            assertEquals(1,released)
            Log.i("OLT-AsrSettings","offlineBlocked=true meteredAsks=true meteredAllowedOnce=true unmeteredDownloads=true held=1")
        } finally {
            scratch.deleteRecursively()
        }
    }

    @Test fun theNetworkIsLetGoOffTheMainThread() = runBlocking<Unit> {
        val scratch=File(context.cacheDir,"asr-release").apply { deleteRecursively();mkdirs() }
        val fetch=Stalling(200_000)
        var calls=0
        val store=ModelStore(scratch,fetch={ url,from,last -> if(calls++==0) fetch.open(url,from,last) else throw ModelFailure("offline fixture") },
            freeBytes={ Long.MAX_VALUE })
        val releasedOn=java.util.concurrent.CopyOnWriteArrayList<Thread>()
        // The page's scope runs on the main thread; letting the network go closes connections.
        val main=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val c=OnDeviceCaptions(context.applicationContext as Application,main,store=store,network={ NetworkKind.UNMETERED },
            totalRam={ 8L shl 30 },hold={ NetworkHold(null) { releasedOn+=Thread.currentThread() } })
        try {
            // A download the learner stops, and one that fails on its own.
            withContext(Dispatchers.Main) { c.download() }
            withTimeout(5_000) { while(store.partial(AsrModel.Q8)<fetch.prefix) delay(20) }
            withContext(Dispatchers.Main) { c.cancel() }
            settle(c)
            withTimeout(5_000) { while(c.resumable!=fetch.prefix.toLong()) delay(20) }
            withContext(Dispatchers.Main) { c.download() }
            withTimeout(5_000) { while(c.problem==null || c.transfer!=null) delay(20) }
            assertEquals(ModelProblem.FAILED,c.problem)
            assertEquals(2,releasedOn.size)
            releasedOn.forEach { assertNotEquals(Looper.getMainLooper().thread,it) }
            Log.i("OLT-AsrSettings","releasedOffMain=true cancelledSettles=true threads=${releasedOn.map { it.name }}")
        } finally {
            main.cancel()
            scratch.deleteRecursively()
        }
    }

    /** Serves [prefix] bytes of the Q8 model from wherever it is asked, then blocks until the body is closed. */
    private class Stalling(val prefix:Int):RangeFetch {
        val asked=java.util.concurrent.CopyOnWriteArrayList<Long>()
        override fun open(url:String,from:Long,last:Long):RangeBody {
            asked+=from
            val closed=CountDownLatch(1)
            var sent=0
            val stream=object:InputStream() {
                override fun read()=throw UnsupportedOperationException()
                override fun read(b:ByteArray,off:Int,len:Int):Int {
                    if(sent<prefix) { val n=minOf(len,prefix-sent);sent+=n;return n }
                    closed.await()
                    throw IOException("closed")
                }
            }
            return if(from>0) RangeBody(206,ModelStore.contentRange(from,AsrModel.Q8.bytes),stream) { closed.countDown() }
                else RangeBody(200,null,stream) { closed.countDown() }
        }
    }

    private suspend fun settle(c:OnDeviceCaptions) = withTimeout(5_000) { while(c.transfer!=null) delay(20) }

    @Test fun leavingTheUnmeteredNetworkStopsTheDownloadAndKeepsItsPart() = runBlocking<Unit> {
        val scratch=File(context.cacheDir,"asr-leave").apply { deleteRecursively();mkdirs() }
        val fetch=Stalling(200_000)
        val store=ModelStore(scratch,fetch,freeBytes={ Long.MAX_VALUE })
        var leave:((NetworkKind)->Unit)?=null
        var released=0
        val c=OnDeviceCaptions(context.applicationContext as Application,this,store=store,network={ NetworkKind.UNMETERED },
            totalRam={ 8L shl 30 },hold={ leave=it;NetworkHold(null) { released++ } })
        try {
            for((round,kind) in listOf(NetworkKind.METERED,NetworkKind.NONE).withIndex()) {
                c.download()
                // Leave only once this round's request is out and its bytes are on disk.
                withTimeout(5_000) { while(fetch.asked.size<=round || store.partial(AsrModel.Q8)<fetch.prefix.toLong()*(round+1)) delay(20) }
                leave!!(kind)
                settle(c)
                assertEquals(kind.problem(),c.problem)
                withTimeout(5_000) { while(c.resumable!=store.partial(AsrModel.Q8)) delay(20) }
            }
            // The second attempt continued the part the first one kept, and both let the network go.
            assertEquals(listOf(0L,200_000L),fetch.asked)
            assertEquals(400_000L,store.partial(AsrModel.Q8))
            assertEquals(2,released)
            Log.i("OLT-AsrSettings","meteredStops=true lostStops=true partKept=true resumed=true")
        } finally {
            c.cancel()
            settle(c)
            scratch.deleteRecursively()
        }
    }

    @Test fun aDownloadWaitsForTheDeletionToFinish() = runBlocking<Unit> {
        val scratch=File(context.cacheDir,"asr-delete").apply { deleteRecursively();mkdirs() }
        File(scratch,AsrModel.Q8.file+".part").writeBytes(ByteArray(1000))
        val asked=mutableListOf<Long>()
        val store=ModelStore(scratch,fetch={ _,from,_ -> asked+=from;throw ModelFailure("offline fixture") },freeBytes={ Long.MAX_VALUE })
        val c=OnDeviceCaptions(context.applicationContext as Application,this,store=store,network={ NetworkKind.UNMETERED },
            totalRam={ 8L shl 30 },hold={ NetworkHold(null) {} })
        try {
            withTimeout(5_000) { while(c.resumable!=1000L) delay(20) }
            // "Bỏ phần đã tải" and then "Tải tiếp" before the deletion ran: the second press does nothing.
            c.delete()
            c.download()
            c.cancel()
            withTimeout(5_000) { while(c.resumable!=0L) delay(20) }
            assertEquals(emptyList<Long>(),asked)
            assertEquals(0,scratch.listFiles().orEmpty().size)
            c.download()
            withTimeout(5_000) { while(c.problem==null || c.transfer!=null) delay(20) }
            assertEquals(listOf(0L),asked)
            Log.i("OLT-AsrSettings","downloadWaitsForDelete=true cancelKeepsDelete=true")
        } finally {
            scratch.deleteRecursively()
        }
    }
}
