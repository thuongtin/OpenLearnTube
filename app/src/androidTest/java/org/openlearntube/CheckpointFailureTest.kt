package org.openlearntube

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class CheckpointFailureTest {
    private fun await(label:String,ready:()->Boolean) {
        val deadline=SystemClock.elapsedRealtime()+15_000
        while(SystemClock.elapsedRealtime()<deadline) {
            if(ready())return
            Thread.sleep(40)
        }
        error(label)
    }

    @Test fun rejectedPositionWriteKeepsCueClockAndRecovers() {
        val registry=InstrumentationRegistry.getInstrumentation()
        assumeTrue(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val room=StudyDb.get(registry.targetContext)
        val dao=room.dao()
        fun sql(statement:String)=runBlocking(Dispatchers.IO) {
            room.openHelper.writableDatabase.execSQL(statement)
        }
        fun position()=runBlocking { dao.lesson(Sample.id)?.position }
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            fun player(block:(Playback)->Unit)=activity.onActivity {
                block(checkNotNull(Playback.running.value))
            }
            lateinit var desk:Desk
            activity.onActivity { desk=ViewModelProvider(it)[Desk::class.java];desk.open(Sample.id,3200,fresh=true) }
            await("Sample should open and start playing") {
                var playing=false
                activity.onActivity {
                    playing=!desk.busy && Playback.running.value?.let { p->p.source?.id==Sample.id && p.engine.isPlaying }==true
                }
                playing && position()!=null
            }
            val loops=AtomicInteger()
            val listener=object:Player.Listener{
                override fun onPositionDiscontinuity(oldPosition:Player.PositionInfo,newPosition:Player.PositionInfo,reason:Int){
                    // The loop turns before the next sentence starts at 6000, so after most of this one.
                    if(reason==Player.DISCONTINUITY_REASON_SEEK &&
                        oldPosition.positionMs>=5500 && newPosition.positionMs==3000L)loops.incrementAndGet()
                }
            }
            sql("""CREATE TRIGGER olt_reject_checkpoint BEFORE UPDATE OF position ON Lesson
                BEGIN SELECT RAISE(ABORT, 'OLT checkpoint fixture rejects write'); END""")
            try {
                val before=checkNotNull(position())
                player {
                    it.engine.addListener(listener)
                    val track=checkNotNull(it.source?.en)
                    it.listen(track.lines.single { line->line.start==3000L && line.end==6000L },true)
                }
                Log.i("OLT-CheckpointTest","faultArmed=true")
                await("Cue clock should still loop twice while Room rejects checkpoint writes"){loops.get()>=2}
                assertEquals("Failed checkpoints must leave the previous position",before,position())
                player {
                    it.engine.removeListener(listener)
                    it.continuous()
                    it.engine.pause()
                    it.engine.seekTo(7200)
                }
                sql("DROP TRIGGER olt_reject_checkpoint")
                await("A later checkpoint should persist the actual player position"){position()==7200L}
                assertTrue(loops.get()>=2)
                Log.i("OLT-CheckpointTest","loops=${loops.get()} storedAfterRecovery=7200")
            } finally {
                sql("DROP TRIGGER IF EXISTS olt_reject_checkpoint")
                player { it.engine.removeListener(listener);it.engine.pause() }
            }
        }
    }
}
