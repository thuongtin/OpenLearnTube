package org.openlearntube

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A same-source reopen uses the live player even without a Room checkpoint. */
class ActiveResumeTest {
    private fun await(timeout:Long=10_000,condition:()->Boolean) {
        val deadline=SystemClock.elapsedRealtime()+timeout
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
            fun assertReopensAt(expected:Long,at:Long?=null) {
                val audit=room.openHelper.writableDatabase
                fun sql(vararg statements:String)=runBlocking(Dispatchers.IO) {
                    statements.forEach{audit.execSQL(it)}
                }
                // The service updates Lesson.position during play. Record only the accepted
                // visit, not the checkpoints that may land before the test thread reads Room.
                sql("CREATE TABLE olt_resume_visit(id TEXT NOT NULL, position INTEGER NOT NULL)",
                    """CREATE TRIGGER olt_resume_visit_insert AFTER INSERT ON Lesson
                        BEGIN INSERT INTO olt_resume_visit VALUES (NEW.id, NEW.position); END""",
                    """CREATE TRIGGER olt_resume_visit_update AFTER UPDATE OF opened ON Lesson
                        BEGIN INSERT INTO olt_resume_visit VALUES (NEW.id, NEW.position); END""")
                var removeListener:()->Unit={}
                var playerStart:Long?=null
                try {
                    step { desk ->
                        val engine=checkNotNull(Playback.running.value).engine
                        val previousItem=checkNotNull(engine.currentMediaItem)
                        val listener=object:Player.Listener {
                            override fun onTimelineChanged(timeline:Timeline,reason:Int) {
                                val item=engine.currentMediaItem
                                if(playerStart==null && reason==Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED &&
                                    item?.mediaId==Sample.id && item!==previousItem)
                                    playerStart=engine.currentPosition
                            }
                        }
                        engine.addListener(listener)
                        removeListener={engine.removeListener(listener)}
                        desk.open(Sample.id,at=at)
                    }
                    await{read{!it.busy && it.page=="watch" && playerStart!=null &&
                        Playback.running.value?.engine?.isPlaying==true}}
                    val visitPositions=runBlocking(Dispatchers.IO) {
                        audit.query("SELECT position FROM olt_resume_visit WHERE id=? ORDER BY rowid",arrayOf(Sample.id))
                            .use { c->buildList { while(c.moveToNext())add(c.getLong(0)) } }
                    }
                    step {
                        Log.i("OLT-Resume","expected=$expected requested=$at visit=$visitPositions start=$playerStart")
                        assertEquals("The new media item must start at the requested or live position",expected,playerStart)
                    }
                    assertEquals("The accepted Room visit must record that position once",listOf(expected),visitPositions)
                } finally {
                    step{removeListener()}
                    sql("DROP TRIGGER olt_resume_visit_insert","DROP TRIGGER olt_resume_visit_update",
                        "DROP TABLE olt_resume_visit")
                }
            }
            assertReopensAt(target)
            assertReopensAt(3200,at=3200)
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

    @Test fun oldCheckpointCannotOverwriteAnExplicitCueDuringReopen() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val room=StudyDb.get(ctx)
        val dao=room.dao()
        val previous=6200L
        val cue=3200L
        fun lesson()=runBlocking{dao.lesson(Sample.id)}
        fun sql(vararg statements:String)=runBlocking(Dispatchers.IO) {
            statements.forEach{room.openHelper.writableDatabase.execSQL(it)}
        }
        ActivityScenario.launch(MainActivity::class.java).use { activity->
            fun step(block:(Desk)->Unit)=activity.onActivity{block(ViewModelProvider(it)[Desk::class.java])}
            fun read(test:(Desk)->Boolean):Boolean {
                var result=false; step{result=test(it)}; return result
            }
            step{it.open(Sample.id,at=0,fresh=true)}
            await{read{!it.busy && Playback.running.value?.engine?.isPlaying==true}}
            step{val player=checkNotNull(Playback.running.value).engine;player.pause();player.seekTo(previous)}
            await{read{Playback.running.value!!.engine.currentPosition==previous}}
            runBlocking(Dispatchers.IO) {
                room.openHelper.writableDatabase.execSQL("DELETE FROM Lesson WHERE id=?",arrayOf(Sample.id))
            }
            assertNull(lesson())
            // Hold the new Lesson insert long enough for at least one real service checkpoint
            // to be attempted. An audit trigger captures a stale write even if the next tick repairs it.
            sql("CREATE TABLE olt_checkpoint_audit(position INTEGER NOT NULL)",
                """CREATE TRIGGER olt_slow_visit BEFORE INSERT ON Lesson WHEN NEW.position=3200 BEGIN
                    SELECT (WITH RECURSIVE series(i) AS (SELECT 0 UNION ALL SELECT i+1 FROM series WHERE i<20000000) SELECT sum(i) FROM series);
                    END""",
                """CREATE TRIGGER olt_audit_stale AFTER UPDATE OF position ON Lesson WHEN OLD.position<5000 AND NEW.position>=6200 BEGIN
                    INSERT INTO olt_checkpoint_audit VALUES (NEW.position);
                    END""")
            try {
                val start=SystemClock.elapsedRealtime()
                step{it.open(Sample.id,at=cue)}
                await(timeout=35_000){read{!it.busy} && lesson()!=null}
                val elapsed=SystemClock.elapsedRealtime()-start
                val stored=checkNotNull(lesson()).position
                step{Playback.running.value!!.engine.pause()}
                assertTrue("Controlled guard must span the 750 ms checkpoint interval: $elapsed",elapsed>=750)
                assertTrue("Player should be near the requested cue",read{Playback.running.value!!.engine.currentPosition in cue..cue+1000})
                val stale=runBlocking(Dispatchers.IO) {
                    room.openHelper.readableDatabase.query("SELECT COUNT(*) FROM olt_checkpoint_audit")
                        .use{it.moveToFirst();it.getInt(0)}
                }
                Log.i("OLT-Resume","guardedOpenMs=$elapsed stored=$stored staleWrites=$stale")
                assertTrue("Old playhead was persisted during reopen: staleWrites=$stale position=$stored",stale==0 && stored in cue..cue+1000)
            } finally {
                sql("DROP TRIGGER olt_slow_visit","DROP TRIGGER olt_audit_stale","DROP TABLE olt_checkpoint_audit")
            }
        }
    }

}
