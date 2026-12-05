package org.openlearntube

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A same-source reopen uses the live player even without a Room checkpoint. */
class ActiveResumeTest {
    private fun await(condition:()->Boolean) {
        val deadline=SystemClock.elapsedRealtime()+10000
        while(SystemClock.elapsedRealtime()<deadline) {
            if(condition())return
            Thread.sleep(25)
        }
        error("OpenLearnTube activity/player did not reach the expected state")
    }

    @Test fun activeSourceResumeUsesLivePositionAndExplicitCueStillWins() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val room=StudyDb.get(ctx)
        val dao=room.dao()
        fun lesson()=runBlocking{dao.lesson(Sample.id)}
        ActivityScenario.launch(MainActivity::class.java).use { activity->
            fun step(block:(Desk)->Unit)=activity.onActivity{block(ViewModelProvider(it)[Desk::class.java])}
            fun read(test:(Desk)->Boolean):Boolean {
                var result=false
                step{result=test(it)}
                return result
            }

            step{it.open(Sample.id,at=0,fresh=true)}
            await{read{it.video?.id==Sample.id && Playback.running.value?.engine?.isPlaying==true}}
            val target=6200L
            step {
                val e=checkNotNull(Playback.running.value).engine
                e.pause()
                e.seekTo(target)
            }
            await{read{Playback.running.value!!.engine.currentPosition==target}}
            // Models the user clearing history while a bookmarked lesson remains active.
            // Periodic checkpoints are UPDATE-only and cannot recreate the deleted row.
            runBlocking(Dispatchers.IO) {
                room.openHelper.writableDatabase.execSQL("DELETE FROM Lesson WHERE id=?",arrayOf(Sample.id))
            }
            assertNull(lesson())
            step{it.open(Sample.id)}
            await{read{!it.busy} && lesson()!=null}
            val first=checkNotNull(lesson()).position
            Log.i("OLT-Resume","saved=$first expected=$target")
            assertTrue("Reopen should pick the live position, not the absent checkpoint: $first",first in target..target+500)
            assertTrue("Player should reopen near the active position",read{
                Playback.running.value!!.engine.currentPosition in target..target+1000
            })

            val cue=3200L
            val previousOpen=checkNotNull(lesson()).opened
            step{it.open(Sample.id,at=cue)}
            await{read{!it.busy} && (lesson()?.opened ?: 0)>previousOpen}
            val second=checkNotNull(lesson()).position
            Log.i("OLT-Resume","saved=$second explicit=$cue")
            assertTrue("Explicit cue must take precedence over the live position: $second",second in cue..cue+500)
            assertTrue("Player should return to the explicit cue",read{
                it.page=="watch" && Playback.running.value!!.engine.currentPosition in cue..cue+1000
            })
            step{Playback.running.value!!.engine.pause()}
        }
    }
    @Test fun finishedSourceWithNoHistoryStartsFromBeginning() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val room=StudyDb.get(ctx)
        val dao=room.dao()
        fun lesson()=runBlocking{dao.lesson(Sample.id)}
        ActivityScenario.launch(MainActivity::class.java).use { activity->
            fun step(block:(Desk)->Unit)=activity.onActivity{block(ViewModelProvider(it)[Desk::class.java])}
            fun read(test:(Desk)->Boolean):Boolean {
                var result=false
                step{result=test(it)}
                return result
            }
            step{it.open(Sample.id,at=8750,fresh=true)}
            await{read{it.video?.id==Sample.id && Playback.running.value?.engine?.playbackState==Player.STATE_ENDED}}
            runBlocking(Dispatchers.IO) {
                room.openHelper.writableDatabase.execSQL("DELETE FROM Lesson WHERE id=?",arrayOf(Sample.id))
            }
            assertNull(lesson())
            step{it.open(Sample.id)}
            await{read{!it.busy} && lesson()!=null}
            val opened=checkNotNull(lesson()).position
            Log.i("OLT-Resume","saved=$opened expected=0 afterEnd=true")
            assertTrue("Finished lesson should restart when there is no history: $opened",opened in 0..500)
            assertTrue("Player should reopen near the beginning",read{
                Playback.running.value!!.engine.currentPosition in 0..1000
            })
            step{Playback.running.value!!.engine.pause()}
        }
    }

}
