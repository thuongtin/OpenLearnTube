package org.openlearntube

import android.graphics.Rect
import android.net.ConnectivityManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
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
import org.junit.Test

class VoiceLookupUiTest {
    companion object{
        @JvmStatic @BeforeClass fun guard(){
            assumeTrue(InstrumentationRegistry.getArguments().getString("f3Voice") in listOf("none","network","local","dismiss"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val automation get()=instrumentation.uiAutomation
    private val pkg get()=instrumentation.targetContext.packageName

    private fun until(label:String,condition:()->Boolean) {
        val deadline=SystemClock.elapsedRealtime()+20_000
        do {
            if(condition())return
            SystemClock.sleep(30)
        } while(SystemClock.elapsedRealtime()<deadline)
        throw AssertionError("Timed out waiting for $label")
    }

    private fun <T> onMain(block:()->T):T {
        var result:Result<T>?=null
        instrumentation.runOnMainSync { result=runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }

    private fun visible():List<AccessibilityNodeInfo> {
        if(Build.VERSION.SDK_INT>=33)automation.clearCache()
        val root=automation.rootInActiveWindow?.takeIf { it.packageName?.toString()==pkg } ?: return emptyList()
        fun visit(n:AccessibilityNodeInfo,depth:Int):Sequence<AccessibilityNodeInfo> = sequence {
            if(n.isVisibleToUser)yield(n)
            if(depth<20)for(i in 0 until n.childCount)n.getChild(i)?.let { yieldAll(visit(it,depth+1)) }
        }
        return visit(root,0).toList()
    }

    private fun match(nodes:List<AccessibilityNodeInfo>,label:String,merged:Boolean=false) =
        nodes.filter { n ->
            n.contentDescription?.toString()==label || n.text?.toString()?.let {
                it==label || merged && label in it.lines()
            }==true
        }

    private fun present(label:String)=match(visible(),label).isNotEmpty()
    private fun actionNode(node:AccessibilityNodeInfo)=generateSequence(node){it.parent}.take(5)
        .firstOrNull { it.isVisibleToUser && it.isClickable }
    private fun bounds(node:AccessibilityNodeInfo)=Rect().also(node::getBoundsInScreen)
    private fun scroll(nodes:List<AccessibilityNodeInfo>,direction:Int):Boolean =
        direction!=0 && nodes.singleOrNull { n -> n.isScrollable && n.actionList.any { it.id==direction } }
            ?.performAction(direction)==true

    private fun button(
        label:String,direction:Int=0,merged:Boolean=false,enabled:Boolean=true,
        stopScrollingOn:Set<String> = emptySet(),
    ):AccessibilityNodeInfo {
        var result:AccessibilityNodeInfo?=null
        until(label) {
            val nodes=visible()
            result=match(nodes,label,merged).mapNotNull { node ->
                // Android may report a disabled Compose button without ACTION_CLICK.
                actionNode(node) ?: node.takeIf {
                    !enabled && !it.isEnabled && it.className?.toString()=="android.widget.Button"
                }
            }.distinct().singleOrNull()?.takeIf { it.isEnabled==enabled }
            if(result==null && stopScrollingOn.none { match(nodes,it).isNotEmpty() } &&
                scroll(nodes,direction))SystemClock.sleep(230)
            result!=null
        }
        return checkNotNull(result)
    }

    private fun click(label:String,direction:Int=0,merged:Boolean=false) {
        click(button(label,direction,merged),label)
    }

    private fun click(node:AccessibilityNodeInfo,label:String) {
        assertTrue("Android declined click: $label",node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun touchDisabled(node:AccessibilityNodeInfo) {
        val area=bounds(node)
        assertFalse("Disabled control must be visible",area.isEmpty)
        val time=SystemClock.uptimeMillis()
        for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
            val event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,area.exactCenterX(),area.exactCenterY(),0)
            event.source=android.view.InputDevice.SOURCE_TOUCHSCREEN
            try { assertTrue("Android declined touch",automation.injectInputEvent(event,true)) }
            finally { event.recycle() }
        }
    }

    private fun shell(command:String):String {
        val fd=InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use{it.readText().trim()}
    }
    private val pendingVoice="Đang kiểm tra giọng đọc tiếng Anh…"
    private val missingVoice="Máy chưa có giọng đọc tiếng Anh"
    private val localVoice="Nghe cách đọc"

    private fun awaitVoiceLabel(mode:String,expected:String,positioned:Boolean=false):AccessibilityNodeInfo {
        // The label changes in place. A page scroll during the Binder response can
        // take the same button out of view, even after its enabled state is ready.
        try {
            return button(expected,if(positioned)0 else forward,enabled=expected==localVoice,
                stopScrollingOn=setOf(pendingVoice,missingVoice,localVoice))
        }
        catch(e:AssertionError){
            // Static UI labels and allowlisted fixture values only, not semantics dumps.
            val configured=shell("run-as lab.openlearn.voice cat files/mode")
                .takeIf{it in listOf("none","network","local")}?:"unavailable"
            val snapshot=visible()
            val pending=match(snapshot,pendingVoice).isNotEmpty()
            val missing=match(snapshot,missingVoice).isNotEmpty()
            val local=match(snapshot,localVoice).isNotEmpty()
            val panel=match(snapshot,"Đóng bảng tra").isNotEmpty()
            val receipt="mode=$mode fixture=$configured panel=$panel pending=$pending missing=$missing local=$local"
            Log.i("OLT-F3","voiceLabelTimeout $receipt")
            throw AssertionError("Expected voice label not seen: $receipt",e)
        }
    }
    private val forward=AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
    private val backward=AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD

    @Test fun lookup(){
        val mode=InstrumentationRegistry.getArguments().getString("f3Voice")!!
        var phase="setup"
        Log.i("OLT-F3","mode=$mode body=entered")
        // Use the real Android frame clock and accessibility window. Waiting for the
        // Compose test clock to go idle can re-enter measure/layout while Media3 updates.
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                lateinit var desk:Desk
                scenario.onActivity { desk=ViewModelProvider(it)[Desk::class.java] }
                verifyLookup(mode,desk) { next ->
                    phase=next
                    Log.i("OLT-F3","mode=$mode phase=$next")
                }
                Log.i("OLT-F3","mode=$mode body=passed")
            } catch(error:Throwable) {
                // Record the body failure before Activity teardown. Never log app text.
                Log.i("OLT-F3","mode=$mode body=failed phase=$phase error=${error.javaClass.name}")
                throw error
            }
        }
    }

    private fun verifyLookup(mode:String,desk:Desk,phase:(String)->Unit){
        val ctx=instrumentation.targetContext.applicationContext
        assertEquals("lab.openlearn.voice",Settings.Secure.getString(ctx.contentResolver,"tts_default_synth"))
        until("airplane mode"){ctx.getSystemService(ConnectivityManager::class.java).activeNetwork==null}
        val dao=StudyDb.get(ctx).dao()
        phase("open-sample")
        // A card saved by an earlier mode adds the review row above the sample on Today.
        click("Học thử bài mẫu",forward)
        phase("study-on-open")
        until("study mode"){desk.learning}
        phase("scroll-to-cue")
        click("Can you pick up my ticket?",forward,merged=true)
        phase("return-to-controls")
        val cueWord=button("ticket",backward)
        val lessonWindow=cueWord.windowId
        Log.i("OLT-F3","mode=$mode transcriptCueSelected=true")
        phase("await-cue-playback")
        until("player ready"){onMain{Playback.running.value!=null}}
        val pl=onMain{requireNotNull(Playback.running.value).engine}
        until("playing the selected cue"){onMain{pl.isPlaying && pl.currentPosition in 3040..4900}}
        val wasPlaying=mode=="network"
        if(!wasPlaying)onMain{pl.pause()} // Establish the input state only.
        val lower=onMain{assertEquals(wasPlaying,pl.isPlaying);pl.currentPosition}
        phase("open-lookup")
        click("ticket")
        val firstMeaning=button("Vé.")
        // On a small screen the part-of-speech line under each meaning can push the selection
        // buttons below the footer, so compare with the section heading above them.
        lateinit var adjust:AccessibilityNodeInfo
        until("Chọn cụm") { match(visible(),"Chọn cụm").singleOrNull()?.also { adjust=it }!=null }
        assertNotEquals("Lookup must have its own Android window",lessonWindow,firstMeaning.windowId)
        val heading=match(visible(),"ticket").singleOrNull { it.isHeading && it.windowId==firstMeaning.windowId }
        assertNotNull("Lookup entry must be an accessibility heading",heading)
        assertTrue("The first meaning must precede selection controls",
            firstMeaning.windowId==adjust.windowId && bounds(firstMeaning).top<bounds(adjust).top)
        assertTrue("The first meaning must belong to the lookup pane",generateSequence(firstMeaning){it.parent}
            .any { it.paneTitle?.toString()=="Bảng tra từ" })
        Log.i("OLT-F3","mode=$mode firstMeaningVisibleBeforeSelection=true")
        val saved=onMain{
            val s=desk.selection!!
            assertEquals(wasPlaying,s.playing);assertEquals(3000L,s.cue.start);assertFalse(pl.isPlaying)
            assertTrue(s.position in lower..lower+750);s.position
        }
        phase("verify-voice")
        if(mode=="dismiss"){
            // Observe an in-flight framework Binder call, not just the pre-init UI.
            fun busy()=shell("run-as lab.openlearn.voice ls files/catalog-active")=="files/catalog-active"
            try {
                until("framework voice request"){busy()}
                button(pendingVoice,forward,enabled=false)
                click("Đóng bảng tra");until("lookup dismissed"){!present("Đóng bảng tra")}
                // Caption visibility follows the word strip in study mode. The study card puts
                // its display controls above the sentence, so search back from the word chips.
                click("Ẩn lời",backward);until("caption control changed"){present("Hiện lời")}
                assertTrue("UI must respond before the engine returns its catalog",busy())
                Log.i("OLT-F3","mode=dismiss controlWhileCatalogPending=true")
            } finally {shell("run-as lab.openlearn.voice rm -f files/initializing")}
            return
        }
        if(mode=="local"){
            try {
                button(pendingVoice,forward,enabled=false)
                assertFalse(present(missingVoice))
                Log.i("OLT-F3","mode=local pendingChecked=true")
            } finally {
                shell("run-as lab.openlearn.voice rm -f files/initializing")
            }
            click(awaitVoiceLabel(mode,localVoice,positioned=true),localVoice)
        }else{
            touchDisabled(awaitVoiceLabel(mode,missingVoice))
        }
        phase("change-meaning")
        click("Bông, phiếu.",forward)
        onMain{
            assertFalse(pl.playWhenReady);assertTrue(abs(pl.currentPosition-saved)<=100)
            assertEquals("Bông, phiếu.",desk.gloss)
        }
        val resumed=AtomicLong(-1)
        // Reading the running clock in onIsPlayingChanged includes any callback delay.
        // If closing seeks, measure the event's destination; otherwise use the held position.
        val held=onMain{pl.currentPosition}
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
        onMain{pl.addListener(listener)}
        try{
            click("Đóng bảng tra");until("lookup dismissed"){!present("Đóng bảng tra")}
            val actual=if(wasPlaying){
                until("playback resumed"){resumed.get()>=0}
                onMain{assertTrue(pl.playWhenReady);destination.get().takeIf{it>=0} ?: held}
            }else onMain{assertFalse(pl.playWhenReady);pl.currentPosition}
            assertEquals("position at restoration",saved,actual)
            if(!wasPlaying){Thread.sleep(220);onMain{assertFalse(pl.isPlaying);assertEquals(actual,pl.currentPosition)}}
            Log.i("OLT-F3","mode=$mode wasPlaying=$wasPlaying retainedMs=$saved restoredMs=$actual playCallbackMs=${resumed.get()}")
        }finally{onMain{pl.removeListener(listener)}}
        if(wasPlaying){
            phase("listen-to-source")
            // This is the actual media control, not a TTS/button or player-only seek.
            Log.i("OLT-F3","onceStart elapsedNs="+SystemClock.elapsedRealtimeNanos())
            click("Nghe câu này",backward)
            until("audio selected in one-shot cue"){onMain{Playback.running.value!!.segment?.start==3000L && pl.isPlaying && pl.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}}}
            until("playback stopped at the cue end"){onMain{val p=Playback.running.value!!;p.segment==null && p.studied?.end==6000L && !pl.playWhenReady && pl.currentPosition in 5900..6300}}
            Log.i("OLT-F3","onceEnd elapsedNs="+SystemClock.elapsedRealtimeNanos()+" sampleLocal=true cue=3000:6000 selectedAudio=true")
        }
        if(mode!="local"){
            phase("save-card")
            val meaning=if(mode=="none")"Bông, phiếu." else "Thẻ, biển."
            click("ticket",forward)
            click(meaning,forward)
            click("Lưu từ và câu")
            until("saved message and persisted card"){present("Đã lưu vào sổ từ.") && runBlocking{dao.cards().first().any{
                it.source==Sample.id && it.start==3000L && it.word()=="ticket" && it.gloss==meaning}}}
            onMain{assertFalse(pl.playWhenReady)}
            Log.i("OLT-F3","mode=$mode save=verified")
        }
    }
}
