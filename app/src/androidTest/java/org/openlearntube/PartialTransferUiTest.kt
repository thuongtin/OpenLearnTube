package org.openlearntube

import android.net.ConnectivityManager
import android.os.Process
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.C
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runners.model.Statement

/** Three distinct processes. The harness supplies source metadata, never writes cards or pack rows/files. */
class PartialTransferUiTest {
    companion object {
        @JvmStatic @BeforeClass fun optIn(){
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("g4Partial"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    private val scenarioRule = ActivityScenarioRule(MainActivity::class.java)
    private val phase get()=InstrumentationRegistry.getArguments().getString("g4Partial")
    private val hardSpaceWindow get() = phase == "hardSpace" || phase == "hardSpaceRetry"

    // Keep semantics and gestures from Compose testing, but launch this real-media
    // activity with Android's normal window recomposer. The virtual test dispatcher
    // can otherwise drive the View tree on a Room query thread (or Room on main).
    @OptIn(InternalComposeUiApi::class)
    private val realWindow = TestRule { base, description ->
        val activity = scenarioRule.apply(base, description)
        object : Statement() {
            override fun evaluate() {
                // Cold recovery traverses the Library while real Android frames arrive.
                // Keep it on the lifecycle recomposer instead of interleaving the test
                // dispatcher with a native draw. Hold and the offline assertions are unchanged.
                if (hardSpaceWindow || phase == "recoverProcessLoss") {
                    WindowRecomposerPolicy.withFactory(WindowRecomposerFactory.LifecycleAware) {
                        activity.evaluate()
                    }
                } else {
                    activity.evaluate()
                }
            }
        }
    }

    @get:Rule val ui = AndroidComposeTestRule(realWindow) {
        lateinit var current: MainActivity
        scenarioRule.scenario.onActivity { current = it }
        current
    }
    private val ctx get()=ui.activity.applicationContext
    private val db get()=StudyDb.get(ctx).dao()
    private val root get()=File(ctx.noBackupFilesDir,"packs")
    private val receipt get()=File(ctx.cacheDir,"g4-baseline.txt")
    private val title="Bài mẫu: At the station"
    private fun log(message:String) {
        val run=InstrumentationRegistry.getArguments().getString("g4Run","manual")
        Log.i("OLT-G4","run=$run $message")
    }
    private fun until(f:()->Boolean)=ui.waitUntil(15000,f)
    private fun present(t:String)=ui.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
    private fun click(t:String)=ui.onNodeWithText(t).scrollIntoView().performClick()
    // Today keeps the open lesson in a mini player under the scrolling page, so it needs no scroll.
    private fun backToPlayer()=ui.onNode(hasText("Về trình phát") and hasClickAction()).assertIsDisplayed().performClick()
    // Toggling study mode recomposes the lesson list. Matching it before exactly one list
    // exists sends fetchOneOrThrow into its error path, which prints the semantics tree off
    // the UI thread and crashes with a SnapshotStateObserver error that hides the miss.
    private fun lessonList():SemanticsNodeInteraction {
        until{ui.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().size==1}
        return ui.onNode(hasScrollToIndexAction())
    }
    // The bounded preflight tap uses real uptime on the real activity window.
    private fun pressInRealWindow(node: SemanticsNodeInteraction) {
        node.assertIsDisplayed().assertIsEnabled()
        // The default window uses real frames; a semantics assertion alone can
        // observe a moving target immediately after scrolling.
        var last = node.fetchSemanticsNode().boundsInWindow
        var stable = 0
        val deadline = SystemClock.uptimeMillis() + 1_000
        while (stable < 4 && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(32)
            val current = node.fetchSemanticsNode().boundsInWindow
            stable = if (current == last && !current.isEmpty) stable + 1 else 0
            last = current
        }
        assertEquals("Download control must settle before tapping", 4, stable)
        val center = last.center
        val origin = ui.runOnIdle {
            val content = ui.activity.findViewById<View>(android.R.id.content)
            val screen = IntArray(2).also(content::getLocationOnScreen)
            val window = IntArray(2).also(content::getLocationInWindow)
            (screen[0] - window[0]) to (screen[1] - window[1])
        }
        val input = InstrumentationRegistry.getInstrumentation().uiAutomation
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            if (action == MotionEvent.ACTION_UP) SystemClock.sleep(45)
            val event = MotionEvent.obtain(
                down, SystemClock.uptimeMillis(), action, center.x + origin.first, center.y + origin.second, 0,
            ).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
            try {
                assertTrue("Real-window touch was not accepted", input.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
    }
    // The sample plays on open. In study mode the card at the top of the lesson list follows the
    // playing line and changes height with it, which moves every row below it. Pause so taps land.
    private fun hold()=ui.runOnIdle{Playback.running.value?.engine?.pause()}
    // The status banner appears after the pack row is stored and shifts the page under a tap
    // computed from one frame. Tap with real input once the target has settled.
    private fun settledClick(t:String){
        val node=ui.onNode(hasText(t) and hasClickAction())
        node.scrollIntoView()
        pressInRealWindow(node)
    }
    // Studying moves the pack rows into the app bar's download dialog; watching keeps them in
    // the lesson list. The dialog is its own window and holds still, so a semantics click lands
    // where a tap computed against the activity window would not.
    private fun tapPackRow(t:String){
        val row=hasText(t) and hasClickAction()
        if(!present("Tải gói về máy")) return settledClick(t)
        if(ui.onAllNodes(row).fetchSemanticsNodes().isEmpty()) ui.onNodeWithText("Tải gói về máy").performClick()
        until{ui.onAllNodes(row).fetchSemanticsNodes().isNotEmpty()}
        ui.onNode(row).scrollIntoView().assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun assertVisibleOrScroll(node:SemanticsNodeInteraction) {
        if(!node.isDisplayed())node.performScrollTo()
        node.assertIsDisplayed()
    }
    private fun nav(t:String)=ui.openTab(t)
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
    // The Today cards load after the page appears, so tap the sample row once it has settled.
    private fun localSample(){
        settledClick("Học thử bài mẫu")
        until {present("Bật chế độ Học") || present("Tắt chế độ Học")}
        hold()
    }
    private fun prepareExisting(){
        assertTrue(rows().isEmpty());assertTrue(runBlocking{db.cards().first().isEmpty()})
        localSample();tapPackRow("Tải video có tiếng");until{rows().size==1}
        if(present("Bật chế độ Học"))settledClick("Bật chế độ Học")
        until{present("Tắt chế độ Học")}
        val watch=lessonList()
        val cue=hasText("Can you pick up my ticket?") and hasClickAction()
        watch.performScrollToNode(cue)
        // A one-frame Compose click at the edge of the short lesson viewport is not delivered
        // reliably here, so the lesson rows take real input like the preflight tap.
        pressInRealWindow(ui.onNode(cue))
        // The saved-card seed uses the actual cue and UI. Hold within that cue so
        // a compact viewport can scroll to the token before the cue ends.
        until{ui.runOnIdle{
            val player=Playback.running.value!!.engine
            (player.currentPosition in 3050L..5600L).also { if(it)player.pause() }
        }}
        val ticket=hasText("ticket") and hasClickAction()
        watch.performScrollToIndex(0)
        watch.performScrollToNode(ticket)
        // The token sits inside the tall first item. The two-row status banner leaves a
        // short compact viewport, so finish with the node's own scroll-into-view.
        ui.onNode(ticket).performScrollTo()
        pressInRealWindow(ui.onNode(ticket))
        until{ui.runOnIdle {ViewModelProvider(ui.activity)[Desk::class.java].gloss.isNotBlank()}}
        ui.onNodeWithText("Lưu từ và câu").assertIsDisplayed().performClick()
        until { runBlocking { db.cards().first().size == 1 } }
        // Persistence completes before the lookup dialog is removed from the real window.
        if (hardSpaceWindow) {
            until { present("Đã lưu vào sổ từ.") && !present("Đóng bảng tra") }
            ui.onNode(hasText("Đóng") and hasClickAction()).assertIsDisplayed().performClick()
            until { !present("Đã lưu vào sổ từ.") }
        }
    }
    private fun attach(origin:PartialTlsOrigin){
        ui.runOnIdle {
            val p=Playback.running.value!!
            // The player reads the bundled muxed video; only the downloader GETs this audio URL.
            p.open(Sample.read(ctx).copy(audio=origin.url),0)
        }
        until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].video?.audio==origin.url}}
        hold()
    }
    private fun startPartial(origin:PartialTlsOrigin,mode:PartialTlsOrigin.Mode):PartialTlsOrigin.Exchange {
        val ex=origin.expect(mode)
        tapPackRow("Tải chỉ âm thanh")
        until {
            origin.healthy()
            ex.prefixSent.count==0L && parts().singleOrNull()?.let{File(it,"audio").length()}==PartialTlsOrigin.PREFIX.toLong() &&
                ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].transfer?.bytes==PartialTlsOrigin.PREFIX.toLong()}
        }
        val progress = ui.onNodeWithText("Đang tải: 8 kB", substring = true)
        if (hardSpaceWindow) {
            // The disk and Desk checkpoints can complete before the real window
            // has rendered the next frame. Wait for the same on-screen assertion.
            until { progress.isDisplayed() }
            progress.assertIsDisplayed()
        } else {
            assertVisibleOrScroll(progress)
        }
        assertTrue(rows().none{it.kind=="audio"})
        log("$mode HTTP200 prefix=${PartialTlsOrigin.PREFIX}/${origin.media.size} stage=8192 progress=8kB audioRows=0")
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
        val library=ui.onNode(hasScrollToIndexAction())
        val readyPack=hasTestTag("offline-pack-open-video-${Sample.id}")
        library.performScrollToNode(readyPack)
        until{ui.onAllNodes(readyPack and isEnabled()).fetchSemanticsNodes().size==1}
        ui.onNode(readyPack).assertIsDisplayed().assertIsEnabled()
        library.performScrollToNode(hasText("$title · video có tiếng"))
        ui.onNodeWithText("$title · video có tiếng").assertIsDisplayed()
        ui.onNodeWithText("$title · âm thanh").assertDoesNotExist()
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
            assertNotNull(runBlocking(Dispatchers.IO) { repo.open(p).vi })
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
            assertNotNull(runBlocking(Dispatchers.IO) { repo.open(pack).vi })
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
            val attribution="Gói đang tải: $title · âm thanh"
            val cancel=hasText("Hủy tải") and hasClickAction()
            nav("Thư viện")
            val libraryCanCancel=ui.onAllNodes(cancel).fetchSemanticsNodes().size==1
            log("whileOnLibrary cancelAvailable=$libraryCanCancel stagedBytes=8192")
            assertTrue("Library must allow cancellation of the existing download",libraryCanCancel)
            ui.onNodeWithText(attribution).assertIsDisplayed()
            ui.onNodeWithText("Đang tải: 8 kB",substring=true).assertIsDisplayed()
            nav("Hôm nay");backToPlayer()
            ui.runOnIdle {
                // Change only current playback to a different bundled fixture without captions.
                val other=Sample.read(ctx).copy(id="g4_other_01",title="Different lesson",en=null,vi=null)
                Playback.running.value!!.open(other,0)
            }
            until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].video?.id=="g4_other_01"}}
            assertVisibleOrScroll(ui.onNodeWithText(attribution))
            assertVisibleOrScroll(ui.onNode(cancel))
            log("whileOnOtherLesson captionless=true cancelAvailable=true originalOwner=true stagedBytes=8192")
            ui.runOnIdle {
                // A separate lesson has a long transcript; only local media is played.
                val sample=Sample.read(ctx)
                val transcript=checkNotNull(sample.en).copy(lines=List(60){ i->
                    Line(i*120L,(i+1)*120L,"Transcript fixture cue ${i+1}")
                })
                Playback.running.value!!.open(sample.copy(id="g4_long_text",title="Transcript fixture",
                    en=transcript,vi=null),0)
            }
            until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].video?.id=="g4_long_text"}}
            if(present("Bật chế độ Học"))click("Bật chế độ Học")
            val transcript=ui.onNode(hasScrollToIndexAction())
            transcript.performScrollToIndex(50)
            ui.onNodeWithText("Transcript fixture cue 50").assertIsDisplayed()
            val shown=ui.onAllNodes(cancel).fetchSemanticsNodes().any { it.boundsInRoot.height>0 }
            log("deepTranscript cue=50 visible=true cancelVisible=$shown stagedBytes=${parts().single().resolve("audio").length()}")
            assertTrue("Cancel must stay in reach after scrolling the transcript",shown)
            ui.onNodeWithText(attribution).assertIsDisplayed()
            val cancelNode=ui.onNode(cancel).assertIsDisplayed()
            val started=android.os.SystemClock.elapsedRealtime()
            cancelNode.performTouchInput { click() }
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
            nav("Hôm nay");backToPlayer();attach(s)
            val full=s.expect(PartialTlsOrigin.Mode.FULL)
            tapPackRow("Tải chỉ âm thanh")
            until{present("Gói đã tải và kiểm tra đủ thành phần.")}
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
                tapPackRow("Tải chỉ âm thanh")
                try {
                    until { present("Không đủ dung lượng.") }
                } catch (e: ComposeTimeoutException) {
                    val diagnostic = ui.runOnIdle {
                        val desk = ViewModelProvider(ui.activity)[Desk::class.java]
                        "message=${desk.message} transfer=${desk.transfer != null} free=${root.usableSpace}"
                    }
                    throw AssertionError("Expected preflight rejection; $diagnostic", e)
                }
                ui.onNodeWithText("Không đủ dung lượng.").assertIsDisplayed()
                libraryOnlyVideo()
                log("preflight capacity=${root.totalSpace} baselineFree=$free available=${root.usableSpace} needGreaterThan=${s.media.size+1048576} ready=video stage=0 snapshotEqual=true")
            }
            assertEquals(free,root.usableSpace)
            nav("Hôm nay");backToPlayer()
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
            tapPackRow("Tải chỉ âm thanh");until{present("Gói đã tải và kiểm tra đủ thành phần.")}
            assertTrue(full.done.await(2,TimeUnit.SECONDS));s.healthy()
            val audio=File(File(root,rows().single{it.kind=="audio"}.directory),"audio")
            assertEquals(sha(s.media),sha(audio.readBytes()));unchanged()
            assertEquals(1,s.requests.get())
            nav("Thư viện")
            // The open lesson strip under the page leaves room for one pack at a time on a short
            // window, so reach each pack before checking it: "Học gói" turns on once it is ready.
            for(kind in listOf("audio","video")) {
                val ready=hasTestTag("offline-pack-open-$kind-${Sample.id}")
                ui.onNodeWithTag(LIBRARY_LIST).performScrollToNode(ready)
                until{ui.onAllNodes(ready and isEnabled()).fetchSemanticsNodes().size==1}
            }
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
            tapPackRow("Tải chỉ âm thanh");until{present("Gói đã tải và kiểm tra đủ thành phần.")}
            assertTrue(full.done.await(2,TimeUnit.SECONDS));s.healthy()
            val audio=File(File(root,rows().single{it.kind=="audio"}.directory),"audio")
            assertEquals(sha(s.media),sha(audio.readBytes()))
            assertEquals(1,s.requests.get());unchanged()
            receipt.appendText("\n${Process.myPid()}")
            log("manualRetryAfterKill=true bodyBytes=${audio.length()} shaMatch=true requests=1 readyKinds=audio,video")
        }
    }

    @Test fun recoveredAudioOffline(){
        assumeTrue(phase=="offline")
        assertNotEquals(receipt.readLines()[3].toInt(),Process.myPid())
        assertEquals(1,Settings.Global.getInt(ctx.contentResolver,"airplane_mode_on"))
        until{ctx.getSystemService(ConnectivityManager::class.java).activeNetwork==null}
        unchanged();nav("Thư viện")
        val packs=rows()
        assertEquals(setOf("audio","video"),packs.map{it.kind}.toSet())
        assertEquals(2,packs.size)
        assertTrue(packs.all{it.source==Sample.id})
        val list=ui.onNode(hasScrollAction())
        fun readyPack(kind:String):SemanticsNodeInteraction {
            val open=hasTestTag("offline-pack-open-$kind-${Sample.id}") and hasText("Học gói")
            // A lazy viewport need not show or compose both packs at once.
            list.performScrollToNode(open)
            try {
                until {ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size==1}
            } catch (timeout: ComposeTimeoutException) {
                val matching=ui.onAllNodes(open).fetchSemanticsNodes().size
                val enabled=ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size
                val pack=packs.single { it.kind==kind }
                // Diagnose the selected row after timeout, without steering validation or scrolling.
                val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
                val validation=runBlocking(Dispatchers.IO) { runCatching { desk.downloads.open(pack) } }
                val reason=validation.exceptionOrNull()?.javaClass?.simpleName ?: "valid"
                throw AssertionError("Offline pack $kind not enabled: matching=$matching enabled=$enabled " +
                    "checking=${present("Đang kiểm tra…")} invalid=${present("Gói hỏng hoặc thiếu file")} " +
                    "onDisk=$reason",timeout)
            }
            return ui.onNode(open).assertIsDisplayed().assertIsEnabled().also {log("offlinePack=$kind readyAction=true")}
        }
        readyPack("video")
        readyPack("audio").performClick()
        until{ui.runOnIdle{
            val p=Playback.running.value
            p?.source?.audio?.startsWith("file:")==true && p.source?.video==null &&
                p.engine.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}
        }}
        if(present("Bật chế độ Học"))click("Bật chế độ Học")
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
        // Where the transcript keeps its room the sentence card is pinned above the list, so only
        // scroll the list for a line the pinned card does not already show.
        val pinned=!hasAnyAncestor(hasTestTag("lesson-list"))
        val show={ m:SemanticsMatcher ->
            if(ui.onAllNodes(m and pinned).fetchSemanticsNodes().isEmpty()) watch.performScrollToNode(m)
        }
        val translation=hasText("Bạn có thể lấy vé giúp tôi không?")
        show(translation)
        ui.onNode(translation).assertIsDisplayed()
        val ticket=hasText("ticket") and hasClickAction()
        show(ticket)
        // The token sits inside the tall first item. The two-row status banner leaves a
        // short compact viewport, so finish with the node's own scroll-into-view.
        val inList=ui.onAllNodes(ticket and pinned).fetchSemanticsNodes().isEmpty()
        ui.onNode(ticket).apply { if(inList) performScrollTo() }.assertIsDisplayed().performClick()
        until{ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].gloss.isNotBlank()}}
        ui.onNodeWithText("Đóng bảng tra").assertIsDisplayed()
        unchanged()
        log("offline afterRestart=true network=none ready=2 localAudio=true EN/VI=true progressMs>=200 lookup=true snapshotEqual=true")
    }
}
