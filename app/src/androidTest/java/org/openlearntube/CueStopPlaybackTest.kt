package org.openlearntube

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A sentence heard on its own pauses or loops back before the next sentence is said. The sample's
 * cues abut (3 to 6 s, then 6 to 9 s), so a stop at the caption's own end would already let the
 * first sound of the next sentence through.
 */
class CueStopPlaybackTest {
    private val start=3000L
    private val nextStart=6000L

    private fun await(label:String,timeout:Long=15_000,ready:()->Boolean) {
        val deadline=SystemClock.elapsedRealtime()+timeout
        while(SystemClock.elapsedRealtime()<deadline) {
            if(ready())return
            Thread.sleep(20)
        }
        error(label)
    }

    private fun withSample(block:(ActivityScenario<MainActivity>,(((Playback)->Unit)->Unit))->Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            fun player(f:(Playback)->Unit)=activity.onActivity { f(checkNotNull(Playback.running.value)) }
            lateinit var desk:Desk
            activity.onActivity { desk=ViewModelProvider(it)[Desk::class.java];desk.open(Sample.id,0,fresh=true) }
            // The player outlives the activity: an earlier test may have left the sample playing, so
            // only the end of this open, not a playing sample, makes the player ours to drive.
            await("Ready local sample") {
                var ready=false
                activity.onActivity {
                    ready=!desk.busy && Playback.running.value?.let { p->p.source?.id==Sample.id && p.engine.isPlaying }==true
                }
                ready
            }
            player { it.engine.pause() }
            try { block(activity,::player) } finally { player { it.continuous();it.engine.pause() } }
        }
    }

    /** The position where the player next pauses itself. */
    private fun pauseListener(at:AtomicLong)=object:Player.Listener {
        override fun onIsPlayingChanged(isPlaying:Boolean) {
            if(!isPlaying) Playback.running.value?.engine?.let { e -> if(!e.playWhenReady) at.compareAndSet(-1,e.currentPosition) }
        }
    }

    private fun stopOf(p:Playback)=CueStop.of(checkNotNull(p.source?.en).lines,checkNotNull(p.source?.en).lines.single { it.start==start })

    @Test fun oncePausesBeforeTheNextSentence() = withSample { _,player ->
        val paused=AtomicLong(-1); var stop=-1L
        val listener=pauseListener(paused)
        player { p ->
            stop=stopOf(p)
            p.engine.addListener(listener)
            p.listen(p.source!!.en!!.lines.single { it.start==start },false)
        }
        try {
            await("Pause after the sentence") { paused.get()>=0 }
            var settled=-1L
            Thread.sleep(300)
            player { settled=it.engine.currentPosition }
            Log.i("OLT-CueStop","mode=once stopMs=$stop pauseMs=${paused.get()} settledMs=$settled nextStartMs=$nextStart")
            assertTrue("Paused before its stop: ${paused.get()}",paused.get()>=stop-20)
            assertTrue("Ran into the next sentence: pause=${paused.get()} settled=$settled",paused.get()<nextStart && settled<nextStart)
        } finally { player { it.engine.removeListener(listener) } }
    }

    @Test fun loopReturnsBeforeTheNextSentence() = withSample { _,player ->
        val turns=java.util.Collections.synchronizedList(ArrayList<Long>())
        var stop=-1L
        val listener=object:Player.Listener {
            override fun onPositionDiscontinuity(old:Player.PositionInfo,new:Player.PositionInfo,reason:Int) {
                if(reason==Player.DISCONTINUITY_REASON_SEEK && old.positionMs>start+500) turns+=old.positionMs
            }
        }
        player { p ->
            stop=stopOf(p)
            p.engine.addListener(listener)
            p.listen(p.source!!.en!!.lines.single { it.start==start },true)
        }
        try {
            await("Two passes of the loop",20_000) { turns.size>=2 }
            Log.i("OLT-CueStop","mode=loop stopMs=$stop turnsMs=$turns nextStartMs=$nextStart")
            for(t in turns.toList()) assertTrue("Loop turned at $t",t>=stop-20 && t<nextStart)
        } finally { player { it.engine.removeListener(listener) } }
    }

    @Test fun aSavedCardSentencePausesBeforeTheNextSentence() {
        val dao=StudyDb.get(InstrumentationRegistry.getInstrumentation().targetContext).dao()
        val cue=Line(start,nextStart,"Can you pick up my ticket?")
        val id=runBlocking { dao.save(Card(source=Sample.id,title="Cue stop fixture",start=cue.start,end=cue.end,
            sentence=cue.text,lo=20,hi=26,gloss="Vé",createdDay=today())) }
        try {
            withSample { activity,player ->
                val paused=AtomicLong(-1); var stop=-1L
                val listener=pauseListener(paused)
                player { p -> stop=stopOf(p); p.engine.addListener(listener) }
                activity.onActivity { ViewModelProvider(it)[Desk::class.java].playCardSentence(checkNotNull(runBlocking { dao.card(id) })) }
                try {
                    await("Card sample playing") { var on=false; player { on=it.engine.isPlaying && it.cardSample!=null }; on }
                    await("Pause after the card sentence") { paused.get()>=0 }
                    Log.i("OLT-CueStop","mode=card stopMs=$stop pauseMs=${paused.get()} nextStartMs=$nextStart")
                    assertTrue("Ran into the next sentence: pause=${paused.get()}",paused.get() in (stop-20) until nextStart)
                } finally { player { it.engine.removeListener(listener) } }
            }
        } finally { runBlocking { dao.delete(id) } }
    }
}
