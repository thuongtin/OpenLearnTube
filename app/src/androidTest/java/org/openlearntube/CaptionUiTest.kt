package org.openlearntube

import android.app.Instrumentation.ActivityMonitor
import android.content.IntentFilter
import android.speech.RecognizerIntent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.ConnectivityManager
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.C
import androidx.media3.ui.PlayerView
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.After
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

class CaptionUiTest {
    companion object {
        @JvmStatic @BeforeClass fun guard(){
            assumeTrue(InstrumentationRegistry.getArguments().getString("f2Case") in setOf("bookmark","cold","failed","limited","concurrent"))
            check(android.os.Build.HARDWARE in setOf("goldfish","ranchu"))
        }
        private val ids=mapOf("auto" to "F2autoEN001","vi" to "F2onlyVI001","none" to "F2noText001","failed" to "F2failed001","limited" to "F2limit0001")
    }
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private lateinit var recognition:ActivityMonitor
    @Before fun observeRecognition(){
        recognition=instrumentation.addMonitor(IntentFilter(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),null,false)
    }
    @After fun noSpeechActivity(){
        try { assertEquals(0,recognition.hits);Log.i("OLT-F2","recognitionActivityStarts=0") }
        finally { instrumentation.removeMonitor(recognition) }
    }
    private val ctx get()=ui.activity.applicationContext
    private fun until(f:()->Boolean)=ui.waitUntil(16000,f)
    private fun has(t:String)=ui.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
    private fun click(t:String)=ui.onNode(hasText(t) and hasClickAction()).scrollIntoView().performClick()
    private val missing="Video không có lời EN khả dụng. Bạn vẫn có thể xem và tìm lại trong lịch sử."
    private val failed="Chưa tải được lời EN. Bạn vẫn có thể xem và đánh dấu bài."
    private val limited="Nguồn đang giới hạn tải lời EN (HTTP 429). Bạn vẫn có thể xem và đánh dấu bài."
    private fun offline(){
        until{ctx.getSystemService(ConnectivityManager::class.java).activeNetwork==null}
        assertEquals(PackageManager.PERMISSION_DENIED,ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO))
    }
    private fun captionGeometry(k:String):String {
        val window=runCatching {
            ui.runOnIdle {
                val activity=ui.activity
                val decor=activity.window.decorView
                val visibleFrame=Rect().also(decor::getWindowVisibleDisplayFrame)
                val insets=ViewCompat.getRootWindowInsets(decor)
                val ime=WindowInsetsCompat.Type.ime()
                fun viewTree(view:View):Sequence<View> = sequence {
                    yield(view)
                    if(view is ViewGroup) for(i in 0 until view.childCount) yieldAll(viewTree(view.getChildAt(i)))
                }
                val players=viewTree(decor).filterIsInstance<PlayerView>().joinToString(","){ view ->
                    val visible=Rect()
                    "${view.width}x${view.height}/shown=${view.isShown}/visible=${view.getGlobalVisibleRect(visible)}"
                }
                val config=activity.resources.configuration
                "decorPx=${decor.width}x${decor.height} visiblePx=${visibleFrame.width()}x${visibleFrame.height()} "+
                    "deviceDp=${config.screenWidthDp}x${config.screenHeightDp} windowFocus=${decor.hasWindowFocus()} "+
                    "imeVisible=${insets?.isVisible(ime)} imeBottomPx=${insets?.getInsets(ime)?.bottom} playerViews=[$players]"
            }
        }.getOrDefault("windowGeometry=unavailable")
        val semantics=runCatching {
            fun bounds(matcher:SemanticsMatcher)=ui.onAllNodes(matcher,useUnmergedTree=true)
                .fetchSemanticsNodes(atLeastOneRootRequired=false).joinToString(",") { it.boundsInWindow.toString() }
            val heading=bounds(hasText("F2: $k"))
            val roots=bounds(isRoot())
            val lists=bounds(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            "roots=[$roots] lazyViewports=[$lists] headingUnmerged=[$heading]"
        }.getOrDefault("semanticsGeometry=unavailable")
        return "$window $semantics"
    }
    private fun awaitCaptionStage(k:String,stage:String,condition:()->Boolean) {
        try { until(condition) } catch(timeout:ComposeTimeoutException) {
            // Use only fixed fixture booleans and enum-like states, not titles, URLs or caption text.
            val state=runCatching {
                ui.runOnIdle {
                    val desk=ViewModelProvider(ui.activity)[Desk::class.java]
                    val source=Playback.activeSource.value
                    val engine=Playback.running.value?.engine
                    "route=${desk.page} busy=${desk.busy} learning=${desk.learning} loading=${desk.captionLoading} "+
                        "hasExpectedSource=${source?.id==ids[k]} deskVideo=${desk.video?.id==ids[k]} expectedMedia=${engine?.currentMediaItem?.mediaId==ids[k]} "+
                        "en=${source?.en!=null} vi=${source?.vi!=null} pending=${source?.pendingCaptions?.size} "+
                        "playerState=${engine?.playbackState} playerError=${engine?.playerError?.errorCode}"
                }
            }.getOrDefault("state=unavailable")
            val uiState=runCatching {
                "targetHeading=${has("F2: $k")} missing=${has(missing)} failed=${has(failed)} "+
                    "loading=${has("Đang nạp lời bài học…")} studyOn=${has("Tắt chế độ Học")}"
            }.getOrDefault("uiState=unavailable")
            val geometry=captionGeometry(k)
            throw AssertionError("Caption fixture $k stage=$stage $state $uiState $geometry",timeout)
        }
    }
    private fun open(k:String){
        ui.openTab("Tìm")
        val field=ui.onNodeWithText("Từ khóa hoặc liên kết YouTube")
        if(k!="vi") {
            field.performTextReplacement(ids.getValue(k))
            click("Tìm hoặc mở")
        } else {
            fun imeVisible()=ui.runOnIdle {
                ViewCompat.getRootWindowInsets(ui.activity.window.decorView)
                    ?.isVisible(WindowInsetsCompat.Type.ime())==true
            }
            val barrier=File(ctx.cacheDir,"f2-ime-block")
            val started=File(ctx.cacheDir,"f2-ime-started")
            started.delete()
            barrier.writeText("1")
            try {
                field.performScrollTo().performTouchInput { click() }
                ui.waitUntil(5000) { imeVisible() }
                field.performTextReplacement(ids.getValue(k))
                click("Tìm hoặc mở")
                ui.waitUntil(5000) { started.isFile }
                try { ui.waitUntil(2500) { !imeVisible() } }
                catch(e:ComposeTimeoutException) {
                    throw AssertionError("Search IME stayed visible while the resolver was working",e)
                }
                Log.i("OLT-F2","searchIme=true:hiddenWhileResolving")
            } finally {
                barrier.delete()
                started.delete()
            }
        }
        awaitCaptionStage(k,"open"){has("F2: $k")}
    }
    private fun advance(k:String):Long{
        val p=ui.runOnIdle{Playback.running.value!!.engine}
        until{ui.runOnIdle{p.currentMediaItem?.mediaId==ids[k] && p.isPlaying && p.playerError==null &&
            listOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_VIDEO).all { type->p.currentTracks.groups.any{it.type==type && it.isSelected} }}}
        val first=ui.runOnIdle{p.currentPosition}
        until{ui.runOnIdle{p.currentPosition>=first+180 && p.isPlaying}}
        val last=ui.runOnIdle{p.currentPosition}
        Log.i("OLT-F2","$k playing=true av=true position=$first:$last")
        return last
    }
    private fun study(k:String) {
        val off=hasText("Bật chế độ Học") and hasClickAction() and isEnabled()
        val on=hasText("Tắt chế độ Học") and hasClickAction() and isEnabled()
        val toggle=off or on
        fun toggleCount(matcher:SemanticsMatcher)=ui.onAllNodes(matcher)
            .fetchSemanticsNodes(atLeastOneRootRequired=false).size
        // Opening the lesson and composing its controls are separate observations.
        // Never interpret a missing toggle as proof that Học is already on.
        awaitCaptionStage(k,"study-toggle-ready") { toggleCount(toggle)==1 }
        if(toggleCount(off)==1) {
            ui.onNode(off).scrollIntoView().assertIsDisplayed().performClick()
        }
        awaitCaptionStage(k,"study-enabled") { toggleCount(on)==1 }
    }
    private fun assertAbsentControls(){
        for(t in listOf("Phụ đề tự động","Phụ đề gốc","Ẩn VI","Hiện VI","Nghe câu này","Lặp câu",PLAYBACK_MENU_LABEL,"Ẩn lời","Phụ đề cả bài","Chạm từ để tra hoặc mở rộng thành cụm","Tôi học một từ mới.")){
            ui.onNodeWithText(t).assertDoesNotExist()
        }
    }
    @Test fun failed(){
        offline()
        fixtureTlsServer(ctx).use{server->
            File(ctx.cacheDir,"f2-port").writeText(server.localPort.toString())
            val pool=Executors.newSingleThreadExecutor()
            val reply=pool.submit {
                server.soTimeout=12000
                server.accept().use{sock->
                    sock.soTimeout=10000;val input=sock.getInputStream().bufferedReader(Charsets.US_ASCII)
                    check(input.readLine()=="GET /en.ttml HTTP/1.1")
                    while(!input.readLine().isNullOrEmpty()){ }
                    sock.getOutputStream().apply{write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray());flush()}
                }
            }
            try{
                open("failed");study("failed");reply.get(15,TimeUnit.SECONDS)
                until{ui.runOnIdle{Playback.activeSource.value?.pendingCaptions?.isEmpty()==true}}
                val old=has(missing);Log.i("OLT-F2","fixtureHttp=404 missingLabel=$old errorLabel=${has(failed)}")
                ui.onNodeWithText(failed).assertExists();ui.onNodeWithText(missing).assertDoesNotExist()
                assertAbsentControls();advance("failed")
            }finally{server.close();pool.shutdownNow();File(ctx.cacheDir,"f2-port").delete()}
        }
    }
    @Test fun limited(){
        offline()
        fixtureTlsServer(ctx).use{server->
            val portFile=File(ctx.cacheDir,"f2-port")
            portFile.writeText(server.localPort.toString())
            val requests=java.util.concurrent.atomic.AtomicInteger()
            val pool=Executors.newSingleThreadExecutor()
            val reply=pool.submit {
                server.soTimeout=12000
                server.accept().use{sock->
                    requests.incrementAndGet()
                    sock.soTimeout=10000
                    val input=sock.getInputStream().bufferedReader(Charsets.US_ASCII)
                    check(input.readLine()=="GET /en.ttml HTTP/1.1")
                    while(!input.readLine().isNullOrEmpty()){ }
                    sock.getOutputStream().apply{
                        write("HTTP/1.1 429 Too Many Requests\r\nRetry-After: 120\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                        flush()
                    }
                }
                server.soTimeout=3500
                try{server.accept().use{requests.incrementAndGet()}}
                catch(_:java.net.SocketTimeoutException){ }
            }
            try{
                open("limited")
                // A lesson opens in study mode, which loads its captions without a tap.
                ui.onNodeWithText("Tắt chế độ Học").assertExists()
                until{ui.runOnIdle{
                    Playback.activeSource.value?.let{it.id==ids["limited"] && it.pendingCaptions.isEmpty()}==true
                }}
                val studyFirst=has(limited)
                advance("limited")
                click("Tắt chế độ Học");until{has("Bật chế độ Học")}
                val inWatch=has(limited)
                // Returning to study must not ask the limited source again.
                click("Bật chế độ Học");until{has("Tắt chế độ Học")}
                val inStudy=studyFirst && has(limited)
                reply.get(15,TimeUnit.SECONDS)
                Log.i("OLT-F2","fixtureHttp=429 requests=${requests.get()} watchLabel=$inWatch studyLabel=$inStudy downloadReady=${has("Tải video có tiếng") || has("Tải chỉ âm thanh")}")
                assertEquals(1,requests.get())
                assertTrue("A denied preload must explain why the download choices did not appear",inWatch)
                assertTrue("Study must show the same clear denial explanation",inStudy)
                ui.onNodeWithText(failed).assertDoesNotExist()
                ui.onNodeWithText(missing).assertDoesNotExist()
                ui.onAllNodesWithText("Tải video có tiếng",substring=true).assertCountEquals(0)
                ui.onAllNodesWithText("Tải chỉ âm thanh",substring=true).assertCountEquals(0)
                assertAbsentControls()
                click("Đánh dấu bài");until{has("Bỏ đánh dấu bài")}
                ui.runOnIdle{assertNull(Playback.running.value?.engine?.playerError)}
            }finally{server.close();pool.shutdownNow();portFile.delete()}
        }
    }
    @Test fun concurrent(){
        offline()
        fixtureTlsServer(ctx).use { server ->
            val firstSeen=CountDownLatch(1)
            val secondStarted=CountDownLatch(1)
            val requests=java.util.concurrent.atomic.AtomicInteger()
            val pool=Executors.newSingleThreadExecutor()
            fun respond429(sock:java.net.Socket) {
                sock.getOutputStream().apply {
                    write("HTTP/1.1 429 Too Many Requests\r\nRetry-After: 120\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    flush()
                }
            }
            fun readRequest(sock:java.net.Socket) {
                sock.soTimeout=5000
                val input=sock.getInputStream().bufferedReader(Charsets.US_ASCII)
                check(input.readLine()?.matches(Regex("GET /(?:first|second)\\.ttml HTTP/1\\.1"))==true)
                while(!input.readLine().isNullOrEmpty()){ }
                requests.incrementAndGet()
            }
            val reply=pool.submit {
                server.soTimeout=8000
                server.accept().use { first ->
                    readRequest(first)
                    firstSeen.countDown()
                    check(secondStarted.await(8,TimeUnit.SECONDS))
                    // Hold the first response until the overlapping caller has started.
                    // Count a second GET before issuing the first 429, if one is admitted.
                    server.soTimeout=2500
                    try { server.accept().use { second -> readRequest(second); respond429(second) } }
                    catch(_:SocketTimeoutException) { }
                    respond429(first)
                }
            }
            try {
                val sample=Sample.read(ctx)
                fun requested(name:String)=sample.copy(en=null,vi=null,pendingCaptions=listOf(
                    CaptionRef("en",false,true,"https://localhost:${server.localPort}/$name.ttml")
                ))
                val denied=runBlocking {
                    val first=async(Dispatchers.IO) { YoutubeSource.captions(requested("first")) }
                    check(firstSeen.await(8,TimeUnit.SECONDS))
                    val second=async(Dispatchers.IO) {
                        secondStarted.countDown()
                        YoutubeSource.captions(requested("second"))
                    }
                    listOf(first.await(),second.await())
                }
                reply.get(8,TimeUnit.SECONDS)
                Log.i("OLT-F2Parallel","started=2 gets=${requests.get()} bothLimited=${denied.all { "en" in it.rateLimitedCaptions }}")
                assertTrue(denied.all { "en" in it.rateLimitedCaptions && it.en==null && it.pendingCaptions.isEmpty() })
                assertEquals("A concurrent caption load must wait for the first denial",1,requests.get())
            } finally { server.close(); pool.shutdownNow() }
        }
    }
    @Test fun bookmark(){
        offline()
        for(k in listOf("auto","vi","none")){
            open(k);study(k)
            if(k=="auto"){
                until{has("Phụ đề tự động")};ui.onNodeWithText("Phụ đề gốc").assertDoesNotExist()
                val row=hasText("Can you pick up my ticket?") and hasClickAction()
                // Match the lesson list itself: its transcript header leaves composition while it scrolls.
                ui.onNode(hasScrollToIndexAction()).performScrollToNode(row)
                // The cue row sits inside a tall lesson item; bring the row itself into view before tapping it.
                ui.onNode(row,false).performScrollTo().performClick()
                // On a phone the study card is the list's first item, so it leaves composition while the cue row is in view.
                ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
                until{has("ticket")};ui.onNodeWithText("Nghe câu này").assertIsEnabled()
                for(t in listOf("Ẩn VI","Hiện VI","Bạn có thể lấy vé giúp tôi không?"))ui.onNodeWithText(t).assertDoesNotExist()
            }else{
                awaitCaptionStage(k,"missing-en"){has(missing)};ui.onNodeWithText(failed).assertDoesNotExist()
                ui.runOnIdle{val v=Playback.activeSource.value!!;assertNull(v.en);assertEquals(k=="vi",v.vi?.language=="vi")}
                assertAbsentControls()
            }
            advance(k)
            click("Đánh dấu bài");until{has("Bỏ đánh dấu bài")}
            val dao=StudyDb.get(ctx).dao()
            until{runBlocking{(dao.lesson(ids.getValue(k))?.position ?: 0)>0}}
            Log.i("OLT-F2","$k bookmarked=true")
        }
    }
    /** The row for [title] in the bookmark section: below its header and in its column on wide windows. */
    private fun bookmarkRow(title:String):SemanticsNodeInteraction {
        val jump=hasText("Đánh dấu") and hasClickAction()
        // Phones jump the single list to the bookmark section like a learner would.
        if(ui.onAllNodes(jump).fetchSemanticsNodes().isNotEmpty()) ui.onNode(jump).performClick()
        val header=hasText("Bài đánh dấu",substring=true)
        var target=-1
        ui.waitUntil(10_000) {
            val head=ui.onAllNodes(header).fetchSemanticsNodes().singleOrNull { it.layoutInfo.isPlaced }?.boundsInRoot
            target=head?.let { h -> ui.onAllNodes(hasText(title) and hasClickAction()).fetchSemanticsNodes()
                .singleOrNull { it.layoutInfo.isPlaced && it.boundsInRoot.top>=h.bottom && it.boundsInRoot.left>=h.left-1f }?.id } ?: -1
            target!=-1
        }
        return ui.onNode(SemanticsMatcher("bookmark row $title") { it.id==target })
    }
    @Test fun cold(){
        offline();assertNull(Playback.activeSource.value)
        for(k in listOf("auto","vi","none")){
            ui.openTab("Thư viện")
            // History and bookmark rows share the lesson title, so open the row under the bookmark header.
            bookmarkRow("F2: $k").performClick();until{has("Bỏ đánh dấu bài")};advance(k)
            assertEquals(ids[k],ui.runOnIdle{Playback.activeSource.value?.id})
            Log.i("OLT-F2","$k openedFromPersistedBookmark=true")
        }
    }
}
