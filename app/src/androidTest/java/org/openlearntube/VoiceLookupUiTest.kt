package org.openlearntube

import android.net.ConnectivityManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

class VoiceLookupUiTest {
    companion object{
        @JvmStatic @BeforeClass fun guard(){
            assumeTrue(InstrumentationRegistry.getArguments().getString("f3Voice") in listOf("none","network","local","dismiss"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun present(t:String)=ui.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
    private fun click(t:String)=ui.onNode(hasText(t) and hasClickAction()).performScrollTo().performClick()
    private fun until(f:()->Boolean)=ui.waitUntil(20000,f)
    private fun shell(command:String):String {
        val fd=InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use{it.readText().trim()}
    }
    private fun awaitVoiceLabel(mode:String,expected:String){
        try { until{present(expected)} }
        catch(e:ComposeTimeoutException){
            // Static UI labels and allowlisted fixture values only, not semantics dumps.
            val configured=shell("run-as lab.openlearn.voice cat files/mode")
                .takeIf{it in listOf("none","network","local")}?:"unavailable"
            val pending=present("Đang kiểm tra giọng EN cục bộ…")
            val missing=present("Thiếu giọng EN cục bộ")
            val local=present("Đọc bằng giọng EN")
            val panel=present("Đóng bảng tra")
            val receipt="mode=$mode fixture=$configured panel=$panel pending=$pending missing=$missing local=$local"
            Log.i("OLT-F3","voiceLabelTimeout $receipt")
            throw AssertionError("Expected voice label not seen: $receipt",e)
        }
    }
    @Test fun lookup(){
        val mode=InstrumentationRegistry.getArguments().getString("f3Voice")!!
        var phase="setup"
        Log.i("OLT-F3","mode=$mode body=entered")
        try {
            verifyLookup(mode) { next ->
                phase=next
                Log.i("OLT-F3","mode=$mode phase=$next")
            }
            Log.i("OLT-F3","mode=$mode body=passed")
        } catch(error:Throwable) {
            // The Compose rule closes the Activity after this method. Capture the
            // first body failure before teardown can fail too. Never print messages.
            Log.i("OLT-F3","mode=$mode body=failed phase=$phase error=${error.javaClass.name}")
            throw error
        }
    }

    private fun verifyLookup(mode:String,phase:(String)->Unit){
        val ctx=ui.activity.applicationContext
        assertEquals("lab.openlearn.voice",Settings.Secure.getString(ctx.contentResolver,"tts_default_synth"))
        until{ctx.getSystemService(ConnectivityManager::class.java).activeNetwork==null}
        val dao=StudyDb.get(ctx).dao()
        phase("open-sample")
        click("Học thử bài mẫu cục bộ")
        until{present("Bật chế độ Học")}
        phase("enable-study")
        click("Bật chế độ Học")
        val row=hasText("Can you pick up my ticket?") and hasClickAction()
        // Anchor on the player's lazy list, not on an off-screen descendant of that list.
        // Only query a single node after the synchronized semantics snapshot has found it.
        val transcriptList=hasScrollToIndexAction()
        phase("find-transcript")
        until{ui.onAllNodes(transcriptList).fetchSemanticsNodes().size==1}
        phase("scroll-to-cue")
        ui.onNode(transcriptList).performScrollToNode(row)
        phase("select-cue")
        ui.onNode(row).assertIsDisplayed().performClick()
        // The cue row can scroll past the lazily composed learning controls in item zero.
        val ticket=hasText("ticket") and hasClickAction() and hasAnyAncestor(transcriptList)
        fun showLearningControls(){
            ui.onNode(transcriptList).performScrollToIndex(0)
        }
        fun selectTicket(){
            until{ui.onAllNodes(ticket).fetchSemanticsNodes().size==1}
            ui.onNode(ticket).performScrollTo().assertIsDisplayed().performClick()
        }
        phase("return-to-controls")
        showLearningControls()
        Log.i("OLT-F3","mode=$mode transcriptCueSelected=true")
        phase("await-cue-playback")
        val pl=ui.runOnIdle{Playback.running.value!!.engine}
        until{ui.runOnIdle{pl.isPlaying && pl.currentPosition in 3040..4900}}
        val wasPlaying=mode=="network"
        if(!wasPlaying)ui.runOnIdle{pl.pause()} // Establish the input state only.
        val lower=ui.runOnIdle{assertEquals(wasPlaying,pl.isPlaying);pl.currentPosition}
        phase("open-lookup")
        selectTicket();until{present("Vé.")}
        val panel=SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle,"Bảng tra từ")
        ui.onNode(panel and hasAnyAncestor(isDialog())).assertExists()
        ui.onNode(hasText("ticket") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
            and hasAnyAncestor(panel)).assertIsDisplayed()
        val firstMeaning=ui.onNode(hasTestTag("lookup-primary-meaning") and hasText("Vé.")
            and hasClickAction() and hasAnyAncestor(panel))
            .assertIsDisplayed().assertIsEnabled().fetchSemanticsNode()
        val adjust=ui.onNode(hasText("Thêm từ trước") and hasClickAction() and hasAnyAncestor(panel))
            .fetchSemanticsNode()
        assertTrue("The first meaning must precede selection controls",
            firstMeaning.positionInRoot.y < adjust.positionInRoot.y)
        Log.i("OLT-F3","mode=$mode firstMeaningVisibleBeforeSelection=true")
        val saved=ui.runOnIdle{
            val s=ViewModelProvider(ui.activity)[Desk::class.java].selection!!
            assertEquals(wasPlaying,s.playing);assertEquals(3000L,s.cue.start);assertFalse(pl.isPlaying)
            assertTrue(s.position in lower..lower+750);s.position
        }
        phase("verify-voice")
        if(mode=="dismiss"){
            // Observe an in-flight framework Binder call, not just the pre-init UI.
            fun busy()=shell("run-as lab.openlearn.voice ls files/catalog-active")=="files/catalog-active"
            try {
                until{busy()};ui.onNodeWithText("Đang kiểm tra giọng EN cục bộ…").assertIsNotEnabled()
                ui.onNodeWithText("Đóng bảng tra").assertIsDisplayed().performClick();until{!present("Đóng bảng tra")}
                click("Ẩn lời");until{present("Hiện lời")}
                assertTrue("UI must respond before the engine returns its catalog",busy())
                Log.i("OLT-F3","mode=dismiss controlWhileCatalogPending=true")
            } finally {shell("run-as lab.openlearn.voice rm -f files/initializing")}
            return
        }
        if(mode=="local"){
            try {
                val pending=ui.onNodeWithText("Đang kiểm tra giọng EN cục bộ…")
                pending.performScrollTo().assertIsDisplayed().assertIsNotEnabled()
                ui.onNodeWithText("Thiếu giọng EN cục bộ").assertDoesNotExist()
                Log.i("OLT-F3","mode=local pendingChecked=true")
            } finally {
                shell("run-as lab.openlearn.voice rm -f files/initializing")
            }
            awaitVoiceLabel(mode,"Đọc bằng giọng EN");ui.onNodeWithText("Đọc bằng giọng EN").assertIsEnabled()
            click("Đọc bằng giọng EN")
        }else{
            awaitVoiceLabel(mode,"Thiếu giọng EN cục bộ")
            val disabled=ui.onNodeWithText("Thiếu giọng EN cục bộ")
            disabled.performScrollTo().assertIsDisplayed().assertIsNotEnabled()
            disabled.performTouchInput{click()}
        }
        phase("change-meaning")
        click("Bông, phiếu.")
        ui.runOnIdle{
            assertFalse(pl.playWhenReady);assertTrue(abs(pl.currentPosition-saved)<=100)
            assertEquals("Bông, phiếu.",ViewModelProvider(ui.activity)[Desk::class.java].gloss)
        }
        val resumed=AtomicLong(-1)
        // Reading the running clock in onIsPlayingChanged includes any callback delay.
        // If closing seeks, measure the event's destination; otherwise use the held position.
        val held=ui.runOnIdle{pl.currentPosition}
        val destination=AtomicLong(-1)
        val listener=object:Player.Listener{
            override fun onPositionDiscontinuity(oldPosition:Player.PositionInfo,newPosition:Player.PositionInfo,reason:Int){
                destination.set(newPosition.positionMs)
            }
            override fun onIsPlayingChanged(isPlaying:Boolean){
                if(isPlaying)resumed.compareAndSet(-1,pl.currentPosition)
            }
        }
        phase("close-lookup")
        ui.runOnIdle{pl.addListener(listener)}
        try{
            ui.onNodeWithText("Đóng bảng tra").assertIsDisplayed().performClick();until{!present("Đóng bảng tra")}
            val actual=if(wasPlaying){
                until{resumed.get()>=0}
                ui.runOnIdle{assertTrue(pl.playWhenReady);destination.get().takeIf{it>=0} ?: held}
            }else ui.runOnIdle{assertFalse(pl.playWhenReady);pl.currentPosition}
            assertEquals("position at restoration",saved,actual)
            if(!wasPlaying){Thread.sleep(220);ui.runOnIdle{assertFalse(pl.isPlaying);assertEquals(actual,pl.currentPosition)}}
            Log.i("OLT-F3","mode=$mode wasPlaying=$wasPlaying retainedMs=$saved restoredMs=$actual playCallbackMs=${resumed.get()}")
        }finally{ui.runOnIdle{pl.removeListener(listener)}}
        if(wasPlaying){
            phase("listen-to-source")
            // This is the actual media control, not a TTS/button or player-only seek.
            Log.i("OLT-F3","onceStart elapsedNs="+SystemClock.elapsedRealtimeNanos())
            click("Nghe một lần")
            until{ui.runOnIdle{Playback.running.value!!.segment?.start==3000L && pl.isPlaying && pl.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}}}
            until{ui.runOnIdle{val p=Playback.running.value!!;p.segment==null && p.studied?.end==6000L && !pl.playWhenReady && pl.currentPosition in 5900..6300}}
            Log.i("OLT-F3","onceEnd elapsedNs="+SystemClock.elapsedRealtimeNanos()+" sampleLocal=true cue=3000:6000 selectedAudio=true")
        }
        if(mode!="local"){
            phase("save-card")
            val meaning=if(mode=="none")"Bông, phiếu." else "Thẻ, biển."
            showLearningControls();selectTicket();until{present(meaning)};click(meaning);ui.onNodeWithText("Lưu từ và câu").assertIsDisplayed().performClick()
            until{present("Đã lưu vào sổ từ.") && runBlocking{dao.cards().first().any{
                it.source==Sample.id && it.start==3000L && it.word()=="ticket" && it.gloss==meaning}}}
            ui.runOnIdle{assertFalse(pl.playWhenReady)}
            Log.i("OLT-F3","mode=$mode save=verified")
        }
    }
}
