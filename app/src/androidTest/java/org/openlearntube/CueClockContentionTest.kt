package org.openlearntube

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.room.withTransaction
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class CueClockContentionTest {
    private fun await(label:String,ready:()->Boolean) {
        val deadline=SystemClock.elapsedRealtime()+15_000
        while(SystemClock.elapsedRealtime()<deadline) {
            if(ready())return
            Thread.sleep(30)
        }
        error(label)
    }

    @Test fun onceStopsWhileRoomWriterIsOccupied() {
        assumeTrue(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val room=StudyDb.get(ctx)
        val start=3000L
        val end=6000L
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            fun player(block:(Playback)->Unit)=activity.onActivity {
                block(checkNotNull(Playback.running.value))
            }
            activity.onActivity { ViewModelProvider(it)[Desk::class.java].open(Sample.id,start,fresh=true) }
            await("Ready local sample") {
                var ready=false
                activity.onActivity {
                    ready=Playback.running.value?.let { p->p.source?.id==Sample.id && p.engine.isPlaying }==true
                }
                ready
            }
            player { it.engine.pause() }
            val entered=CompletableDeferred<Unit>()
            val release=CompletableDeferred<Unit>()
            val lock=CoroutineScope(Dispatchers.IO).async {
                room.withTransaction {
                    entered.complete(Unit)
                    release.await()
                }
            }
            val pausedAt=AtomicLong(-1)
            val window=object:Player.Listener {
                override fun onIsPlayingChanged(isPlaying:Boolean) {
                    if(!isPlaying) Playback.running.value?.engine?.let { engine ->
                        if(!engine.playWhenReady)pausedAt.compareAndSet(-1,engine.currentPosition)
                    }
                }
            }
            try {
                runBlocking { withTimeout(5000) { entered.await() } }
                // The cues abut, so the sentence pauses at its speech stop, before the next one starts.
                var stop=-1L
                player { p->
                    val lines=checkNotNull(p.source?.en).lines
                    val cue=lines.single { it.start==start && it.end==end }
                    stop=CueStop.of(lines,cue)
                    p.listen(cue,false)
                    p.engine.addListener(window)
                }
                var position=-1L
                await("Native pause or playhead past the cue while the transaction is held") {
                    player { position=it.engine.currentPosition }
                    pausedAt.get()>=0L || position>=stop+450
                }
                assertTrue("The Room writer must still be occupied",!lock.isCompleted)
                val observed=pausedAt.get()
                Log.i("OLT-CueContention","writerHeld=true pauseMs=$observed nativeMs=$position expectedStopMs=$stop nextStartMs=$end")
                assertTrue("One-shot escaped its cue with the writer held: pause=$observed native=$position",
                    observed in stop until end)
                // The pause callback and the frozen audio clock are different observations.
                // Compare persistence to the actual settled playhead, not the callback sample.
                fun stoppedPosition():Long? {
                    var value:Long?=null
                    player { p->
                        if(!p.engine.isPlaying && !p.engine.playWhenReady)value=p.engine.currentPosition
                    }
                    return value
                }
                var stable:Long?=null
                await("Native playhead should settle while the writer is still held") {
                    val first=stoppedPosition()
                    if(first==null)false else {
                        Thread.sleep(80)
                        val second=stoppedPosition()
                        if(first==second)stable=second
                        stable!=null
                    }
                }
                val frozen=checkNotNull(stable)
                assertTrue("Settled playhead escaped the cue: frozen=$frozen",frozen in stop until end)
                assertTrue("The Room writer must still be occupied when the playhead settles",!lock.isCompleted)
                release.complete(Unit)
                runBlocking { withTimeout(5000) { lock.await() } }
                var stored:Long?=null
                try {
                    await("History checkpoints should resume after the transaction") {
                        stored=runBlocking { room.dao().lesson(Sample.id)?.position }
                        stored==frozen
                    }
                } finally {
                    Log.i("OLT-CueContention","callbackMs=$observed stableMs=$frozen checkpointAfterReleaseMs=$stored")
                }
            } finally {
                release.complete(Unit)
                runBlocking { withTimeout(5000) { lock.await() } }
                player { it.engine.removeListener(window);it.engine.pause() }
            }
        }
    }
}
