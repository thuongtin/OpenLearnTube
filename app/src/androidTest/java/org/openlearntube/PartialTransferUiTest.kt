package org.openlearntube

import android.net.ConnectivityManager
import android.os.Process
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.C
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

/** Three distinct processes. The harness supplies source metadata, never writes cards or pack rows/files. */
class PartialTransferUiTest {
    companion object {
        @JvmStatic @BeforeClass fun optIn(){
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("g4Partial"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val phase get()=InstrumentationRegistry.getArguments().getString("g4Partial")
    private val ctx get()=ui.activity.applicationContext
    private val db get()=StudyDb.get(ctx).dao()
    private val root get()=File(ctx.noBackupFilesDir,"packs")
    private val receipt get()=File(ctx.cacheDir,"g4-baseline.txt")
    private val title="Bài mẫu cục bộ: At the station"
    private fun log(message:String) {
        val run=InstrumentationRegistry.getArguments().getString("g4Run","manual")
        Log.i("OLT-G4","run=$run $message")
    }
    private fun until(f:()->Boolean)=ui.waitUntil(15000,f)
    private fun present(t:String)=ui.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
    private fun click(t:String)=ui.onNodeWithText(t).performScrollTo().performClick()
    private fun nav(t:String)=ui.onNode(hasText(t) and hasClickAction()).performClick()
    private fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
    private fun rows()=runBlocking{db.packs().first()}
    private fun parts()=root.listFiles().orEmpty().filter{it.name.endsWith(".part")}
    private fun snapshot():String{
        val card=runBlocking{db.cards().first().single()}
        val schedule=runBlocking{db.schedule(card.id)}!!
        val p=rows().single{it.kind=="video"}
        val dir=File(root,p.directory)
        val files=dir.walkTopDown().filter{it.isFile}.sortedBy{it.name}.map{it.relativeTo(dir).path+":"+sha(it.readBytes())}.toList()
        check(files.isNotEmpty())
        return sha(listOf(card.toString(),schedule.toString(),p.toString(),files.joinToString(";")).joinToString("\n").toByteArray())
    }
    private fun localSample(){
        click("Học thử bài mẫu cục bộ")
        until {present("Bật chế độ Học") || present("Tắt chế độ Học")}
    }
    private fun prepareExisting(){
        assertTrue(rows().isEmpty());assertTrue(runBlocking{db.cards().first().isEmpty()})
        localSample();click("Tải video có tiếng");until{rows().size==1}
        click("Bật chế độ Học")
        ui.onNode(hasScrollAction() and hasAnyDescendant(hasText("Lời theo thời gian")))
            .performScrollToNode(hasText("Can you pick up my ticket?") and hasClickAction())
        ui.onNode(hasText("Can you pick up my ticket?") and hasClickAction()).performClick()
        until{present("ticket")};click("ticket")
        until{ui.runOnIdle {ViewModelProvider(ui.activity)[Desk::class.java].gloss.isNotBlank()}}
        click("Lưu từ và câu");until{runBlocking{db.cards().first().size==1}}
    }
    private fun attach(origin:PartialTlsOrigin){
        ui.runOnIdle {
            val p=Playback.running.value!!
            // The player reads the bundled muxed video; only the downloader GETs this audio URL.
            p.open(Sample.read(ctx).copy(audio=origin.url),0)
        }
        until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].video?.audio==origin.url}}
    }
    private fun startPartial(origin:PartialTlsOrigin,mode:PartialTlsOrigin.Mode):PartialTlsOrigin.Exchange {
        val ex=origin.expect(mode); click("Tải chỉ âm thanh")
        until {
            origin.healthy()
            ex.prefixSent.count==0L && parts().singleOrNull()?.let{File(it,"audio").length()}==PartialTlsOrigin.PREFIX.toLong() &&
                ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].transfer?.bytes==PartialTlsOrigin.PREFIX.toLong()}
        }
        ui.onNodeWithText("Đang tải: 8 KiB",substring=true).performScrollTo().assertIsDisplayed()
        assertTrue(rows().none{it.kind=="audio"})
        log("$mode HTTP200 prefix=${PartialTlsOrigin.PREFIX}/${origin.media.size} stage=8192 progress=8KiB audioRows=0")
        return ex
    }
    private fun unchanged(){
        val saved=receipt.readLines().first(); assertEquals(saved,snapshot())
        assertTrue(parts().isEmpty())
        val expected=rows().map{it.directory}.toSet()
        assertEquals(expected,root.listFiles().orEmpty().map{it.name}.toSet())
    }
    private fun libraryOnlyVideo(){
        nav("Thư viện")
        ui.onNode(hasScrollAction() and hasAnyDescendant(hasText("Bài đã mở"))).performScrollToNode(hasText("Gói đã tải"))
        until{present("Sẵn sàng học offline")}
        ui.onNodeWithText("$title · video có tiếng").assertExists()
        ui.onNodeWithText("$title · âm thanh").assertDoesNotExist()
        ui.onAllNodesWithText("Học gói").assertCountEquals(1)
        assertEquals(listOf("video"),rows().map{it.kind});unchanged()
    }
    private fun origin(port:Int)=PartialTlsOrigin(ctx,ctx.assets.open("sample/audio.m4a").use{it.readBytes()},port)

    @Test fun cutAtOrigin(){
        assumeTrue(phase=="cut")
        prepareExisting()
        origin(0).use { s->
            receipt.writeText(listOf(snapshot(),s.boundPort,Process.myPid()).joinToString("\n"))
            attach(s);val ex=startPartial(s,PartialTlsOrigin.Mode.CUT)
            ex.cut.countDown()
            val msg="Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói."
            until{present(msg)};ui.onNodeWithText(msg).assertIsDisplayed()
            assertTrue(ex.done.await(2,TimeUnit.SECONDS));s.healthy()
            libraryOnlyVideo();assertEquals(1,s.requests.get())
            log("cut errorVisible=true stageGone=true readyKinds=video snapshotEqual=true originRequests=1")
        }
    }
    @Test fun cancelThenManualRetry(){
        assumeTrue(phase=="cancelRetry")
        val lines=receipt.readLines();assertNotEquals(lines[2].toInt(),Process.myPid())
        libraryOnlyVideo();nav("Hôm nay");localSample()
        origin(lines[1].toInt()).use {s->
            attach(s);val ex=startPartial(s,PartialTlsOrigin.Mode.CANCEL)
            val started=android.os.SystemClock.elapsedRealtime()
            click("Hủy tải")
            until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].transfer==null}}
            val result=when {
                present("Đã hủy tải.")->"cancelled"
                present("Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói.")->"interrupted"
                else->"other"
            }
            log("afterCancel ui=$result ms=${android.os.SystemClock.elapsedRealtime()-started} stageCount=${parts().size} peerClosed=${ex.peerClosed}")
            assertEquals("explicit UI cancellation", "cancelled",result)
            ui.onNodeWithText("Đã hủy tải.").assertIsDisplayed()
            assertTrue("server did not observe client disconnect",ex.done.await(3,TimeUnit.SECONDS))
            s.healthy();assertTrue(ex.peerClosed);libraryOnlyVideo()
            log("cancel afterRestart=true peerClosed=true stageGone=true readyKinds=video snapshotEqual=true")
            nav("Hôm nay");click("Về trình phát")
            val full=s.expect(PartialTlsOrigin.Mode.FULL)
            click("Tải chỉ âm thanh");until{present("Gói đã tải và kiểm tra đủ thành phần.")}
            assertTrue(full.done.await(2,TimeUnit.SECONDS));s.healthy();assertEquals(2,s.requests.get())
            val p=rows().single{it.kind=="audio"}
            val f=File(File(root,p.directory),"audio")
            assertEquals(sha(s.media),sha(f.readBytes()));unchanged()
            receipt.appendText("\n${Process.myPid()}")
            log("retry manual=true sameURL=true bodyBytes=${f.length()} shaMatch=true readyKinds=audio,video")
        }
    }
    @Test fun recoveredAudioOffline(){
        assumeTrue(phase=="offline")
        assertNotEquals(receipt.readLines()[3].toInt(),Process.myPid())
        assertEquals(1,Settings.Global.getInt(ctx.contentResolver,"airplane_mode_on"))
        until{ctx.getSystemService(ConnectivityManager::class.java).activeNetwork==null}
        unchanged();nav("Thư viện")
        ui.onNode(hasScrollAction() and hasAnyDescendant(hasText("Bài đã mở"))).performScrollToNode(hasText("Gói đã tải"))
        until {ui.onAllNodesWithText("Sẵn sàng học offline").fetchSemanticsNodes().size==2}
        ui.onAllNodesWithText("Học gói")[0].performScrollTo().performClick()
        until{ui.runOnIdle{
            val p=Playback.running.value
            p?.source?.audio?.startsWith("file:")==true && p.source?.video==null &&
                p.engine.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}
        }}
        click("Bật chế độ Học")
        ui.onNode(hasScrollAction() and hasAnyDescendant(hasText("Lời theo thời gian")))
            .performScrollToNode(hasText("Can you pick up my ticket?") and hasClickAction())
        ui.onNode(hasText("Can you pick up my ticket?") and hasClickAction()).performClick()
        until{present("Bạn có thể lấy vé giúp tôi không?") && present("ticket")}
        val before=ui.runOnIdle{Playback.running.value!!.engine.currentPosition}
        assertTrue(before in 3000L..5800L)
        until{ui.runOnIdle{Playback.running.value!!.engine.let{it.isPlaying && it.currentPosition in before+200..5999}}}
        click("ticket")
        until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].gloss.isNotBlank()}}
        ui.onNodeWithText("Đóng bảng tra").performScrollTo().assertIsDisplayed()
        unchanged()
        log("offline afterRestart=true network=none ready=2 localAudio=true EN/VI=true progressMs>=200 lookup=true snapshotEqual=true")
    }
}
