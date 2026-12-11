package org.openlearntube

import android.media.MediaExtractor
import android.media.MediaFormat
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
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** This lab uses only sample media and two ephemeral localhost TLS origins. */
class SplitStreamJourneyTest {
    companion object {
        @JvmStatic @org.junit.BeforeClass fun dedicatedOnly() {
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("splitPhase"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val ctx get()=ui.activity.applicationContext
    private val db get()=StudyDb.get(ctx).dao()
    private val desk get()=ViewModelProvider(ui.activity)[Desk::class.java]
    private val record get()=File(ctx.cacheDir,"g4-split-download.pid")
    private fun rows()=runBlocking{db.forId(Sample.id)}
    private fun cardRows()=runBlocking{db.cards().first()}
    private fun click(t:String)=ui.onNodeWithText(t).scrollIntoView().performClick()
    private fun nav(t:String)=ui.openTab(t)
    private fun present(t:String)=ui.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(f:()->Boolean)=ui.waitUntil(20000,f)
    private fun log(s:String) {
        val run=InstrumentationRegistry.getArguments().getString("splitRun","manual")
        Log.i("OLT-Split","run=$run $s")
    }
    private fun path(kind:String)=File(ctx.noBackupFilesDir,"packs/${rows().single{it.kind==kind}.directory}")
    private fun tracks(file:File):Set<String>{
        val extractor=MediaExtractor()
        return try{
            extractor.setDataSource(file.path)
            (0 until extractor.trackCount).mapNotNull{
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.substringBefore('/')
            }.toSet()
        }finally{extractor.release()}
    }
    private fun ready(kind:String,enabled:Boolean=true):SemanticsNodeInteraction{
        val selector=hasTestTag("offline-pack-open-$kind-${Sample.id}") and hasText("Học gói")
        val list=ui.onNode(hasScrollAction())
        // The library starts from an empty pack list until Room emits, which can be after a
        // fresh process opens the tab; scrolling once could search an empty list.
        waitFor { runCatching { list.performScrollToNode(selector) }.isSuccess }
        val node=ui.onNode(selector)
        waitFor {
            val state=if(enabled)isEnabled() else isNotEnabled()
            ui.onAllNodes(selector and state).fetchSemanticsNodes().size==1 && node.isDisplayed() &&
                (enabled || present("Gói hỏng hoặc thiếu file"))
        }
        return node
    }
    private fun assertSelected(kind:String) {
        waitFor { ui.runOnIdle{
            val p=Playback.running.value
            val local=p?.source
            val e=p?.engine
            val g=e?.currentTracks?.groups
            local?.audio?.startsWith("file:")==true && (if(kind=="video")
                local.split && local.video?.startsWith("file:")==true
                else !local.split && local.video==null) && e?.isPlaying==true &&
                g?.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}==true &&
                g.any{it.type==C.TRACK_TYPE_VIDEO && it.isSelected}==(kind=="video")
        }}
    }
    @Test fun downloadBothStreams() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("splitPhase")=="download")
        assertTrue(rows().isEmpty())
        assertTrue(cardRows().isEmpty())
        click("Học thử bài mẫu")
        // A lesson opens in study mode; the download buttons below sit in the watch view.
        waitFor{present("Tắt chế độ Học")};click("Tắt chế độ Học");waitFor{present("Bật chế độ Học")}
        val v=ctx.assets.open("sample/split-video.mp4").use{it.readBytes()}
        val a=ctx.assets.open("sample/audio.m4a").use{it.readBytes()}
        PartialTlsOrigin(ctx,v,0,"/only-video.mp4").use{ video ->
            PartialTlsOrigin(ctx,a,0).use{ audio ->
                // Inject only stream metadata; the on-screen player keeps its bundled file.
                // All persistence is by the normal download buttons and repository.
                ui.runOnIdle {
                    Playback.activeSource.value=Sample.read(ctx).copy(video=video.url,audio=audio.url,split=true)
                }
                waitFor{ui.runOnIdle{desk.video?.video==video.url}}
                val videoFull=video.expect(PartialTlsOrigin.Mode.CHUNKED_FULL)
                val audioFull=audio.expect(PartialTlsOrigin.Mode.FULL)
                click("Tải video có tiếng")
                waitFor{rows().any{it.kind=="video"}}
                assertTrue(videoFull.done.await(3,TimeUnit.SECONDS))
                assertTrue(audioFull.done.await(3,TimeUnit.SECONDS))
                video.healthy();audio.healthy()
                assertEquals(1,video.requests.get())
                assertEquals(1,audio.requests.get())
                val audioOnly=audio.expect(PartialTlsOrigin.Mode.FULL)
                click("Tải chỉ âm thanh")
                waitFor{rows().size==2}
                assertTrue(audioOnly.done.await(3,TimeUnit.SECONDS))
                video.healthy();audio.healthy()
                assertEquals(1,video.requests.get())
                assertEquals(2,audio.requests.get())
                assertArrayEquals(v,File(path("video"),"video").readBytes())
                assertArrayEquals(a,File(path("video"),"audio").readBytes())
                assertArrayEquals(a,File(path("audio"),"audio").readBytes())
                assertFalse(File(path("audio"),"video").exists())
                assertEquals(setOf("video"),tracks(File(path("video"),"video")))
                assertEquals(setOf("audio"),tracks(File(path("video"),"audio")))
                val repo=DownloadRepository(ctx,db)
                assertTrue(runBlocking(Dispatchers.IO){repo.open(rows().single{it.kind=="video"})}.split)
                assertFalse(runBlocking(Dispatchers.IO){repo.open(rows().single{it.kind=="audio"})}.split)
                log("downloadVideoGets=1 downloadAudioGets=2 exactFileBytes=true videoBytes=${v.size} audioBytes=${a.size} singleTrackFiles=true rows=2")
            }
        }
        record.writeText(Process.myPid().toString())
    }

    @Test fun studyOfflineAndRejectMissingHalf() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("splitPhase")=="offline")
        assertNotEquals(record.readText().toInt(),Process.myPid())
        assertEquals(1,Settings.Global.getInt(ctx.contentResolver,"airplane_mode_on"))
        val network=ctx.getSystemService(ConnectivityManager::class.java)
        waitFor{network.activeNetwork==null}
        assertTrue(cardRows().isEmpty())
        assertEquals(setOf("audio","video"),rows().map{it.kind}.toSet())
        nav("Thư viện")
        ready("audio").performTouchInput{click()}
        assertSelected("audio")
        nav("Thư viện")
        ready("video").performTouchInput{click()}
        assertSelected("video")
        if(present("Bật chế độ Học")) click("Bật chế độ Học")
        val list=ui.onNode(hasScrollAction())
        val cue=hasText("Can you pick up my ticket?") and hasClickAction()
        list.performScrollToNode(cue)
        ui.onNode(cue).performClick()
        val ticket=hasText("ticket") and hasClickAction()
        list.performScrollToNode(ticket)
        val from=ui.runOnIdle{Playback.running.value!!.engine.currentPosition}
        val end=longArrayOf(-1)
        waitFor{ ui.runOnIdle{
            val e=Playback.running.value!!.engine
            val pos=e.currentPosition
            (e.isPlaying && pos in (maxOf(3000L,from)+170)..5800L).also{ if(it){ end[0]=pos;e.pause() } }
        }}
        list.performScrollToNode(hasText("Bạn có thể lấy vé giúp tôi không?"))
        ui.onNodeWithText("Bạn có thể lấy vé giúp tôi không?").assertIsDisplayed()
        list.performScrollToNode(ticket)
        ui.onNode(ticket).performClick()
        waitFor{ui.runOnIdle{desk.gloss=="Vé."}}
        ui.onNodeWithText("Lưu từ và câu").assertIsDisplayed().performClick()
        waitFor{cardRows().size==1}
        nav("Hôm nay");waitFor{present("Ôn thẻ đến hạn")};click("Ôn thẻ đến hạn");click("Lật thẻ");click("Nhớ")
        val card=cardRows().single()
        waitFor{runBlocking{db.schedule(card.id)?.revision==1}}
        val stored=runBlocking{db.schedule(card.id)}
        assertEquals("ticket",card.word())
        assertEquals(3000L,card.start)
        log("coldOffline=true bothPacksPlayable=true splitBothSelected=true seekMs=$from advancedMs=${end[0]} ENVI=true glossAndReview=true")

        // Remove only this disposable fixture's split companions. The audio-only pack stays intact.
        val folder=path("video")
        require(java.util.UUID.fromString(folder.name).toString()==folder.name)
        assertTrue(File(folder,"audio").delete())
        assertTrue(File(folder,"video").isFile)
        assertTrue(File(path("audio"),"audio").isFile)
        nav("Thư viện")
        ready("video",false).assertIsNotEnabled()
        ready("audio").assertIsEnabled()
        assertEquals(card,cardRows().single())
        assertEquals(stored,runBlocking{db.schedule(card.id)})
        assertNull(network.activeNetwork)
        log("missingSplitAudioRejected=true separateAudioRemainsReady=true cardAndScheduleUnchanged=true")
    }
}
