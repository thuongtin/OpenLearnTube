package org.openlearntube

import android.net.ConnectivityManager
import android.os.FileObserver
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
import java.util.concurrent.atomic.AtomicIntegerArray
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
        val p=rows().single{it.kind=="video" && it.source==Sample.id}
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

    @Test fun chunkedContainerCompleteness(){
        assumeTrue(phase=="chunked")
        prepareExisting()
        val saved=snapshot()
        val media=ctx.assets.open("sample/video.mp4").use{it.readBytes()}
        val source=Sample.read(ctx).copy(id="g4-chunked-mp4",title="G4 chunked MP4",videoBytes=null)
        val repo=DownloadRepository(ctx,db)
        PartialTlsOrigin(ctx,media,0,"/video.mp4").use { server ->
            val remote=source.copy(video=server.url)
            val truncated=server.expect(PartialTlsOrigin.Mode.CHUNKED_PREFIX)
            val short=runBlocking{runCatching{repo.download(remote,"video",true){}}}
            assertTrue(truncated.done.await(3,TimeUnit.SECONDS));server.healthy()
            val accepted=short.getOrNull()
            val persisted=accepted?.let { File(File(root,it.directory),"video").length() }
            log("chunked HTTP200 terminalChunk=true bytes=${PartialTlsOrigin.PREFIX}/${media.size} accepted=${accepted!=null} committedBytes=$persisted")
            assertTrue("A clean chunk ending cannot make a truncated MP4 ready: committedBytes=$persisted",short.isFailure)
            assertTrue(short.exceptionOrNull()?.message.orEmpty().contains("Tệp MP4 chưa đủ dữ liệu."))
            assertTrue(runBlocking {db.forId(source.id).isEmpty()})
            receipt.writeText(saved)
            libraryOnlyVideo()
            val complete=server.expect(PartialTlsOrigin.Mode.CHUNKED_FULL)
            val p=runBlocking{repo.download(remote,"video",true){}}
            assertTrue(complete.done.await(3,TimeUnit.SECONDS));server.healthy()
            assertEquals(sha(media),sha(File(File(root,p.directory),"video").readBytes()))
            assertNotNull(repo.open(p).vi)
            assertEquals(saved,snapshot())
            assertEquals(2,server.requests.get())
            log("chunked completeBytes=${media.size} shaMatch=true oldPackAndCardUnchanged=true requests=2")
        }
    }

    @Test fun chunkedWebmSegmentCompleteness(){
        assumeTrue(phase=="chunked-webm")
        checkChunkedWebm(false)
    }

    @Test fun chunkedWebmUnknownSegmentCompleteness(){
        assumeTrue(phase=="chunked-webm-stream")
        checkChunkedWebm(true)
    }

    private fun checkChunkedWebm(unknownSegment:Boolean){
        prepareExisting()
        val saved=snapshot()
        val media=InstrumentationRegistry.getInstrumentation().context.assets.open("g4/audio.webm").use{it.readBytes()}
        if(unknownSegment) {
            // Preserve the genuine audio/Cluster bytes and replace only the fixture's eight-byte Segment size.
            assertEquals("1853806701",media.copyOfRange(36,41).joinToString(""){"%02x".format(it)})
            media.fill(0xff.toByte(),41,48)
        }
        val source=Sample.read(ctx).copy(id="g4-chunked-webm",title="G4 chunked audio",audioBytes=null)
        val repo=DownloadRepository(ctx,db)
        PartialTlsOrigin(ctx,media,0,"/audio.webm").use { server ->
            val remote=source.copy(audio=server.url)
            val truncated=server.expect(PartialTlsOrigin.Mode.CHUNKED_PREFIX)
            val short=runBlocking{runCatching{repo.download(remote,"audio",true){}}}
            assertTrue(truncated.done.await(3,TimeUnit.SECONDS));server.healthy()
            val accepted=short.getOrNull()
            val persisted=accepted?.let { File(File(root,it.directory),"audio").length() }
            log("chunkedWebm unknownSegment=$unknownSegment prefix=${PartialTlsOrigin.PREFIX}/${media.size} accepted=${accepted!=null} committedBytes=$persisted")
            assertTrue("A clean chunk ending cannot make a truncated WebM ready: committedBytes=$persisted",short.isFailure)
            assertEquals("Tệp WebM chưa đủ dữ liệu.",short.exceptionOrNull()?.message)
            assertTrue(runBlocking { db.forId(source.id).isEmpty() })
            receipt.writeText(saved)
            libraryOnlyVideo()
            val full=server.expect(PartialTlsOrigin.Mode.CHUNKED_FULL)
            val pack=runBlocking{repo.download(remote,"audio",true){}}
            assertTrue(full.done.await(3,TimeUnit.SECONDS));server.healthy()
            assertEquals(sha(media),sha(File(File(root,pack.directory),"audio").readBytes()))
            assertNotNull(repo.open(pack).vi)
            assertEquals(saved,snapshot())
            assertEquals(1,Settings.Global.getInt(ctx.contentResolver,Settings.Global.AIRPLANE_MODE_ON))
            val open=hasTestTag("offline-pack-open-audio-"+source.id)
            ui.onNode(hasScrollAction()).performScrollToNode(open)
            until{ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size==1}
            ui.onNode(open).performClick()
            until{ui.runOnIdle {
                val playback=Playback.running.value
                playback?.source?.id==source.id && playback.source?.audio?.startsWith("file:")==true &&
                    playback.engine.isPlaying && playback.engine.currentPosition>=300 &&
                    playback.engine.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}
            }}
            assertEquals(2,server.requests.get())
            log("chunkedWebm unknownSegment=$unknownSegment full=${media.size} shaMatch=true oldPackAndCardUnchanged=true requests=2 localAudioPlaying=true airplane=true")
        }
    }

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
    // Only used with the dedicated 4 MiB tmpfs mounted at packs, never on shared /data.
    private fun checkPackMount(){
        val fs=android.system.Os.statvfs(root.path)
        check(fs.f_blocks*fs.f_frsize==4194304L)
        check(android.system.Os.stat(root.path).st_dev!=android.system.Os.stat(ctx.noBackupFilesDir.path).st_dev)
        check(root.totalSpace==4194304L)
    }
    private fun withReserve(leave:Long, block:(java.io.RandomAccessFile)->Unit){
        checkPackMount()
        val file=File.createTempFile("fixture-reserve-",null,root)
        java.io.RandomAccessFile(file,"rw").use { r->
            check(file.delete()) // Anonymous fixture; closing this fd returns its pages.
            val page=android.system.Os.statvfs(root.path).f_frsize.toInt()
            require(leave>=0 && leave%page==0L)
            val chunk=ByteArray(page)
            val count=(root.usableSpace-leave)/page
            check(count in 1..4194304L/page)
            repeat(count.toInt()){r.write(chunk)}
            check(root.usableSpace==leave)
            block(r)
        }
    }

    @Test fun hardSpaceFailures(){
        assumeTrue(phase=="hardSpace")
        checkPackMount();prepareExisting()
        origin(0).use { s->
            receipt.writeText(listOf(snapshot(),s.boundPort,Process.myPid()).joinToString("\n"))
            val free=root.usableSpace
            // Known-length asset: the original usableSpace check must reject it before copying.
            withReserve(524288){ _->
                click("Tải chỉ âm thanh")
                until{present("Không đủ dung lượng.")}
                ui.onNodeWithText("Không đủ dung lượng.").assertIsDisplayed()
                libraryOnlyVideo()
                log("preflight capacity=${root.totalSpace} baselineFree=$free available=${root.usableSpace} needGreaterThan=${s.media.size+1048576} ready=video stage=0 snapshotEqual=true")
            }
            assertEquals(free,root.usableSpace)
            nav("Hôm nay");click("Về trình phát")
            attach(s);val ex=startPartial(s,PartialTlsOrigin.Mode.HOLD_THEN_FULL)
            val atPrefix=root.usableSpace
            withReserve(0){ r->
                // An independent syscall by the app UID proves the actual filesystem errno.
                val error=try {
                    android.system.Os.write(r.fd,byteArrayOf(1),0,1);0
                } catch(e:android.system.ErrnoException){e.errno}
                assertEquals(android.system.OsConstants.ENOSPC,error)
                ex.cut.countDown()
                until{present("Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói.")}
                ui.onNodeWithText("Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói.").assertIsDisplayed()
                assertTrue(ex.done.await(2,TimeUnit.SECONDS));s.healthy()
                libraryOnlyVideo()
                log("writeErrno=$error prefixFree=$atPrefix atResumeFree=0 afterStageCleanup=${root.usableSpace} originFull=${s.media.size} ready=video stage=0 snapshotEqual=true")
            }
            assertEquals(free,root.usableSpace);assertEquals(1,s.requests.get())
            log("onlyReserveClosed restoredFree=${root.usableSpace}")
        }
    }

    @Test fun hardSpaceRetry(){
        assumeTrue(phase=="hardSpaceRetry")
        checkPackMount();val lines=receipt.readLines()
        assertNotEquals(lines[2].toInt(),Process.myPid())
        libraryOnlyVideo();nav("Hôm nay");localSample()
        origin(lines[1].toInt()).use { s->
            attach(s);val full=s.expect(PartialTlsOrigin.Mode.FULL)
            click("Tải chỉ âm thanh");until{present("Gói đã tải và kiểm tra đủ thành phần.")}
            assertTrue(full.done.await(2,TimeUnit.SECONDS));s.healthy()
            val audio=File(File(root,rows().single{it.kind=="audio"}.directory),"audio")
            assertEquals(sha(s.media),sha(audio.readBytes()));unchanged()
            assertEquals(1,s.requests.get())
            nav("Thư viện")
            ui.onNode(hasScrollAction() and hasAnyDescendant(hasText("Bài đã mở"))).performScrollToNode(hasText("Gói đã tải"))
            until{ui.onAllNodesWithText("Sẵn sàng học offline").fetchSemanticsNodes().size==2}
            log("coldRetry bodyBytes=${audio.length()} free=${root.usableSpace} shaMatch=true ready=audio,video stage=0 snapshotEqual=true")
        }
    }

    @Test fun holdForProcessLoss(){
        assumeTrue(phase=="holdProcessLoss")
        prepareExisting()
        origin(0).use { s->
            receipt.writeText(listOf(snapshot(),s.boundPort,Process.myPid()).joinToString("\n"))
            attach(s)
            val ex=startPartial(s,PartialTlsOrigin.Mode.HOLD_THEN_FULL)
            assertEquals(1,s.requests.get())
            log("hostKillReady=true pid=${Process.myPid()} stagedBytes=8192 requests=1")
            assertFalse("The host should terminate the process while the body is held",
                ex.done.await(14,TimeUnit.SECONDS))
            fail("No external process termination was observed")
        }
    }

    @Test fun recoverAfterProcessLoss(){
        assumeTrue(phase=="recoverProcessLoss")
        val lines=receipt.readLines()
        assertNotEquals(lines[2].toInt(),Process.myPid())
        until{parts().isEmpty()}
        libraryOnlyVideo()
        log("coldCleanup=true oldPid=${lines[2]} newPid=${Process.myPid()} stageCount=0 readyKinds=video snapshotEqual=true")
        nav("Hôm nay");localSample()
        origin(lines[1].toInt()).use { s->
            attach(s)
            val full=s.expect(PartialTlsOrigin.Mode.FULL)
            click("Tải chỉ âm thanh");until{present("Gói đã tải và kiểm tra đủ thành phần.")}
            assertTrue(full.done.await(2,TimeUnit.SECONDS));s.healthy()
            val audio=File(File(root,rows().single{it.kind=="audio"}.directory),"audio")
            assertEquals(sha(s.media),sha(audio.readBytes()))
            assertEquals(1,s.requests.get());unchanged()
            receipt.appendText("\n${Process.myPid()}")
            log("manualRetryAfterKill=true bodyBytes=${audio.length()} shaMatch=true requests=1 readyKinds=audio,video")
        }
    }

    /** Counts fixture validation reads without opening the files or reporting their paths. */
    @Suppress("DEPRECATION") // String-based constructor is available on minSdk 24 as well.
    private class PackReadTrace(dir:File,private val media:String) {
        private val counts=AtomicIntegerArray(4)
        val observer=object:FileObserver(dir.absolutePath,FileObserver.OPEN or FileObserver.CLOSE_NOWRITE) {
            override fun onEvent(event:Int,path:String?) {
                val offset=when(path) { "lesson.json" -> 0; media -> 2; else -> return }
                if(event and FileObserver.OPEN != 0) counts.incrementAndGet(offset)
                if(event and FileObserver.CLOSE_NOWRITE != 0) counts.incrementAndGet(offset+1)
            }
        }
        fun summary()="manifestOpen/Close=${counts[0]}/${counts[1]} mediaOpen/Close=${counts[2]}/${counts[3]}"
    }

    @Test fun recoveredAudioOffline(){
        assumeTrue(phase=="offline")
        assertNotEquals(receipt.readLines()[3].toInt(),Process.myPid())
        assertEquals(1,Settings.Global.getInt(ctx.contentResolver,"airplane_mode_on"))
        until{ctx.getSystemService(ConnectivityManager::class.java).activeNetwork==null}
        unchanged()
        val packs=rows()
        assertEquals(setOf("audio","video"),packs.map{it.kind}.toSet())
        assertEquals(2,packs.size)
        assertTrue(packs.all{it.source==Sample.id})
        val traces=packs.associate { it.kind to PackReadTrace(File(root,it.directory),it.kind) }
        val list=ui.onNode(hasScrollAction())
        fun readyPack(kind:String):SemanticsNodeInteraction {
            val open=hasTestTag("offline-pack-open-$kind-${Sample.id}") and hasText("Học gói")
            // A lazy viewport need not show or compose both packs at once.
            list.performScrollToNode(open)
            try {
                until {ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size==1}
            } catch (timeout: ComposeTimeoutException) {
                val matches=ui.onAllNodes(open).fetchSemanticsNodes()
                val enabled=ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size
                val bounds=matches.singleOrNull()?.boundsInRoot
                val displayed=matches.size==1 && ui.onNode(open).isDisplayed()
                val checking=present("Đang kiểm tra…")
                val invalid=present("Gói hỏng hoặc thiếu file")
                val reads=traces.getValue(kind).summary()
                val pack=packs.single { it.kind==kind }
                // Snapshot reads before validating the pack directly, which also opens those files.
                val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
                val validation=runCatching { desk.downloads.open(pack) }
                val reason=validation.exceptionOrNull()?.javaClass?.simpleName ?: "valid"
                throw AssertionError("Offline pack $kind not enabled: matching=${matches.size} enabled=$enabled " +
                    "displayed=$displayed y=${bounds?.top} height=${bounds?.height} " +
                    "checking=$checking invalid=$invalid $reads onDisk=$reason",timeout)
            }
            return ui.onNode(open).assertIsDisplayed().assertIsEnabled().also {
                log("offlinePack=$kind readyAction=true ${traces.getValue(kind).summary()}")
            }
        }
        try {
            traces.values.forEach { it.observer.startWatching() }
            nav("Thư viện")
            readyPack("video")
            readyPack("audio").performClick()
        } finally {
            traces.values.forEach { it.observer.stopWatching() }
        }
        until{ui.runOnIdle{
            val p=Playback.running.value
            p?.source?.audio?.startsWith("file:")==true && p.source?.video==null &&
                p.engine.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}
        }}
        click("Bật chế độ Học")
        ui.onNode(hasScrollAction())
            .performScrollToNode(hasText("Can you pick up my ticket?") and hasClickAction())
        ui.onNode(hasText("Can you pick up my ticket?") and hasClickAction()).performClick()
        until{ui.runOnIdle{Playback.running.value!!.engine.currentPosition in 3000L..5700L}}
        val before=ui.runOnIdle{Playback.running.value!!.engine.currentPosition}
        // Verify actual progress while playing, then pause within that cue before scrolling back.
        // The translated line and the word button need not share a narrow viewport.
        until{ui.runOnIdle{Playback.running.value!!.engine.let {
            (it.isPlaying && it.currentPosition in before+200..5999).also { advanced ->
                if(advanced)it.pause()
            }
        }}}
        val watch=ui.onNode(hasScrollAction())
        val translation=hasText("Bạn có thể lấy vé giúp tôi không?")
        watch.performScrollToNode(translation)
        ui.onNode(translation).assertIsDisplayed()
        val ticket=hasText("ticket") and hasClickAction()
        watch.performScrollToNode(ticket)
        ui.onNode(ticket).assertIsDisplayed().performClick()
        until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].gloss.isNotBlank()}}
        ui.onNodeWithText("Đóng bảng tra").assertIsDisplayed()
        unchanged()
        log("offline afterRestart=true network=none ready=2 localAudio=true EN/VI=true progressMs>=200 lookup=true snapshotEqual=true")
    }
}
