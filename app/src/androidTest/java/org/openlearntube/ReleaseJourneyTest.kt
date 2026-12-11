package org.openlearntube

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.C
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Dedicated empty AVD only. All persistent writes under test go through the user interface. */
class ReleaseJourneyTest {
    companion object {
        @JvmStatic @org.junit.BeforeClass fun dedicatedRunOnly() {
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("journey"))
            check(android.os.Build.HARDWARE in setOf("goldfish","ranchu")) { "Dedicated emulator required" }
        }
    }
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val phase get() = InstrumentationRegistry.getArguments().getString("journey")
    private val dao get() = StudyDb.get(ui.activity).dao()
    private fun click(text: String) = ui.onNodeWithText(text).scrollIntoView().performClick()
    private fun nav(text: String) = ui.openTab(text)
    private fun waitFor(check: () -> Boolean) = ui.waitUntil(30000, check)
    private fun present(text: String) = ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun packAction(kind: String, enabled: Boolean): SemanticsNodeInteraction {
        val match = hasTestTag("offline-pack-open-$kind-${Sample.id}") and hasText("Học gói")
        val library = ui.onNode(hasScrollAction())
        val action = ui.onNode(match)
        val state = if (enabled) isEnabled() else isNotEnabled()
        // Only the selected pack needs to be composed in the lazy viewport.
        library.performScrollToNode(match)
        try {
            waitFor {
                ui.onAllNodes(match and state).fetchSemanticsNodes().size == 1 && action.isDisplayed()
            }
        } catch (timeout: ComposeTimeoutException) {
            val nodes = ui.onAllNodes(match).fetchSemanticsNodes()
            throw AssertionError(
                "Pack action state not reached: kind=$kind expectedEnabled=$enabled " +
                    "nodes=${nodes.size} bounds=${nodes.singleOrNull()?.boundsInRoot} " +
                    "checking=${present("Đang kiểm tra…")} invalid=${present("Gói hỏng hoặc thiếu file")}",
                timeout,
            )
        }
        Log.i("OLT-JOURNEY", "packAction phase=$phase kind=$kind displayed=true enabled=$enabled")
        return action
    }
    private fun sample() {
        click("Học thử bài mẫu")
        // A lesson opens in study mode; these journeys start from the watch view.
        waitFor { present("Tắt chế độ Học") }
        click("Tắt chế độ Học")
        waitFor { present("Bật chế độ Học") }
    }
    private fun counters() = Process.myUid().let { TrafficStats.getUidRxBytes(it) to TrafficStats.getUidTxBytes(it) }
    private fun delta(start: Pair<Long, Long>): Pair<Long, Long> {
        val end = counters()
        check(listOf(start.first,start.second,end.first,end.second).all { it >= 0 })
        return end.first-start.first to end.second-start.second
    }

    @Test fun downloadWithButtons() {
        assumeTrue(phase in listOf("asset","https"))
        val db = dao
        assertTrue(runBlocking { db.packs().first().isEmpty() })
        val start = counters()
        sample()
        if (phase == "https") {
            // Source fixture only: immutable public project media. No pack, file, or DB seeding.
            val root = "https://raw.githubusercontent.com/thuongtin/OpenLearnTube/90b14b2d4d58ad7d7b7c7fb4917075afe0062a8f/app/src/main/assets/sample/"
            ui.runOnIdle {
                val p = Playback.running.value!!
                p.open(p.source!!.copy(video=root+"video.mp4",audio=root+"audio.m4a",en=null,vi=null,
                    pendingCaptions=listOf("en","vi").map { CaptionRef(it,false,true,root+it+".ttml") }),0)
            }
            waitFor { ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java].video?.video == root+"video.mp4" } }
            click("Nạp lời để tải bài")
            waitFor { present("Tải chỉ âm thanh") }
        }
        for ((kind,label) in listOf("audio" to "Tải chỉ âm thanh","video" to "Tải video có tiếng")) {
            click(label)
            waitFor { runBlocking { db.forId(Sample.id).any { it.kind==kind } } }
            val pack = runBlocking { db.forId(Sample.id).single { it.kind == kind } }
            val v = runBlocking(Dispatchers.IO) { DownloadRepository(ui.activity,db).open(pack) }
            assertEquals(3,v.en?.lines?.size); assertEquals(3,v.vi?.lines?.size)
            assertTrue((v.video ?: v.audio)!!.startsWith("file:"))
        }
        val (rx,tx)=delta(start)
        if (phase=="https") { assertTrue(rx>0); assertTrue(tx>0) }
        Log.i("OLT-JOURNEY","download=$phase before=0 after=2 EN=3 VI=3 uidRx=$rx uidTx=$tx")
    }

    @Test fun studyAfterRestart() {
        assumeTrue(phase in listOf("airplane","connected"))
        val db=dao
        val offline = phase=="airplane"
        assertEquals(if(offline) 1 else 0,Settings.Global.getInt(ui.activity.contentResolver,"airplane_mode_on"))
        val network=ui.activity.getSystemService(ConnectivityManager::class.java)
        fun expectedNetwork(): Boolean {
            val active=network.activeNetwork
            return if(offline) active==null
            else network.getNetworkCapabilities(active)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true
        }
        waitFor {expectedNetwork()}
        val start=counters()
        for (kind in listOf("audio", "video")) {
            nav("Thư viện")
            packAction(kind, enabled = true).performTouchInput { click() }
            waitFor { ui.runOnIdle {
                val p=Playback.running.value
                val v=p?.source
                p!=null && (v?.video ?: v?.audio)?.startsWith("file:")==true &&
                    p.engine.currentTracks.groups.any{it.isSelected && it.type==C.TRACK_TYPE_AUDIO} &&
                    (kind=="video")==p.engine.currentTracks.groups.any{it.isSelected && it.type==C.TRACK_TYPE_VIDEO}
            } }
            if (present("Bật chế độ Học")) click("Bật chế độ Học")
            // A transcript-row tap is a real seek; the word button pauses for lookup.
            // Match the lesson list itself: its transcript header leaves composition while it scrolls.
            ui.onNode(hasScrollToIndexAction())
                .performScrollToNode(hasText("Can you pick up my ticket?") and hasClickAction())
            ui.onNode(hasText("Can you pick up my ticket?") and hasClickAction()).performClick()
            waitFor { present("ticket") && present("Bạn có thể lấy vé giúp tôi không?") }
            val first=ui.runOnIdle { Playback.running.value!!.engine.currentPosition }
            assertTrue("seek into the expected cue",first in 3000L..5800L)
            waitFor { ui.runOnIdle {
                val engine=Playback.running.value!!.engine
                engine.isPlaying && engine.currentPosition >= first+200 && engine.currentPosition < 6000
            } }
            click("ticket")
            waitFor { ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java].gloss.isNotBlank() } }
            if (offline && kind=="video") ui.onNodeWithText("Lưu từ và câu").assertIsDisplayed().performClick() else ui.onNodeWithText("Đóng bảng tra").assertIsDisplayed().performClick()
            Log.i("OLT-JOURNEY","study=$phase kind=$kind local=true selectedAudio=true selectedVideo=${kind=="video"} seekLookup=true progressMs>=200")
        }
        if(offline) {
            waitFor {runBlocking {db.cards().first().size==1}}
            nav("Hôm nay"); waitFor { present("Ôn thẻ đến hạn") }; click("Ôn thẻ đến hạn"); click("Lật thẻ"); click("Nhớ")
            waitFor {runBlocking {db.reviewed(today()).first()==1}}
        }
        nav("Hôm nay"); click("Quiz từ sổ từ")
        val id=runBlocking {db.cards().first().single().id}
        val before=runBlocking {db.schedule(id)}
        ui.onNodeWithText("Điền từ hoặc cụm").performTextInput("wrong")
        click("Kiểm tra");ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
        ui.onNodeWithText("Điền từ hoặc cụm").performTextReplacement("ticket")
        click("Kiểm tra");ui.onNodeWithText("Đúng!").assertExists()
        assertEquals(before,runBlocking {db.schedule(id)})
        assertTrue("network state changed during study",expectedNetwork())
        val (rx,tx)=delta(start)
        Log.i("OLT-JOURNEY","study=$phase uidRx=$rx uidTx=$tx quizScheduleUnchanged=true")
        assertEquals(0L,rx);assertEquals(0L,tx)
    }

    @Test fun brokenPackIsNotReadyAndDeletionKeepsCard() {
        assumeTrue(phase=="negative")
        val db=dao
        val packs=runBlocking { db.packs().first() }
        val card=runBlocking { db.cards().first().single() }
        assertEquals("ticket",card.word());assertEquals(Sample.id,card.source)
        assertEquals(listOf("audio","video"),packs.map{it.kind})
        assertTrue(packs.all{it.source==Sample.id})
        val schedule=runBlocking {db.schedule(card.id)}
        // Controlled loss of exactly one downloaded fixture file on this disposable AVD.
        val dir=packs.first().directory
        require(java.util.UUID.fromString(dir).toString()==dir)
        assertTrue(java.io.File(ui.activity.noBackupFilesDir,"packs/$dir/audio").delete())
        nav("Thư viện")
        packAction("video", enabled = true)
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Sẵn sàng học offline"))
        ui.onNodeWithText("Sẵn sàng học offline").assertIsDisplayed()
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Gói hỏng hoặc thiếu file"))
        ui.onNodeWithText("Gói hỏng hoặc thiếu file").assertIsDisplayed()
        val audio = packAction("audio", enabled = false).fetchSemanticsNode().boundsInRoot
        val deleteAudio = hasText("Xóa gói") and hasClickAction() and SemanticsMatcher("same row as audio action") {
            val bounds = it.boundsInRoot
            bounds.height > 0 && bounds.width > 0 && bounds.left >= audio.right &&
                bounds.top < audio.bottom && bounds.bottom > audio.top
        }
        ui.onNode(deleteAudio).assertIsDisplayed().performTouchInput { click() }
        ui.onNodeWithText("Xóa gói, giữ nguyên sổ từ?").assertIsDisplayed()
        ui.onNodeWithText("Xóa").performClick()
        waitFor { runBlocking {db.forId(Sample.id).map{it.kind}==listOf("video")} }
        assertEquals(card,runBlocking {db.card(card.id)})
        assertEquals(schedule,runBlocking {db.schedule(card.id)})
        nav("Hôm nay");click("Quiz từ sổ từ");click("Hiện đáp án")
        ui.onNodeWithText(card.sentence).assertExists()
    }

    @androidx.test.filters.SdkSuppress(minSdkVersion=29)
    @Test fun visibleDefinitions() {
        assumeTrue(phase=="latency")
        val terms="apple water money hand head ear eye house car green red blue black book school word learn dog cat bird fish friend father mother sister brother morning time train ticket".split(" ")
        val dictionary=Dictionary(ui.activity)
        val glosses=terms.associateWith { dictionary.lookup(it).first().gloss }
        sample();click("Bật chế độ Học")
        val times=terms.map { term ->
            // Untimed setup: one short synthetic cue, unchanged production lookup and panel.
            ui.runOnIdle {
                val p=Playback.running.value!!
                val v=Sample.read(ui.activity).copy(en=Track("en",false,listOf(Line(0,9000,"Study $term."))))
                p.open(v,0);p.engine.pause()
            }
            waitFor {present(term)}
            val word=ui.onNodeWithText(term).performScrollTo()
            val t=SystemClock.elapsedRealtimeNanos()
            word.performClick()
            val definition=ui.onNode(hasText(glosses.getValue(term)) and hasClickAction() and
                androidx.compose.ui.test.SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsProperties.EditableText))
            waitFor { runCatching {definition.assertIsDisplayed()}.isSuccess }
            val frame=CountDownLatch(1)
            // Measure the window displaying the definition, not the activity behind the dialog.
            val view=(definition.fetchSemanticsNode().root as androidx.compose.ui.platform.ViewRootForTest).view
            ui.activity.runOnUiThread {
                view.viewTreeObserver.registerFrameCommitCallback {frame.countDown()}
                view.invalidate()
            }
            assertTrue(frame.await(3,TimeUnit.SECONDS))
            val ms=(SystemClock.elapsedRealtimeNanos()-t)/1000000.0
            ui.onNodeWithText("Đóng bảng tra").assertIsDisplayed().performClick();ms
        }
        val p95=times.sorted()[28]
        Log.i("OLT-JOURNEY","visibleFrameMs=${times.joinToString(","){"%.1f".format(java.util.Locale.US,it)}} n=30 p95=$p95")
        assertTrue("p95=$p95 ms on this AVD",p95<=300)
    }
}
