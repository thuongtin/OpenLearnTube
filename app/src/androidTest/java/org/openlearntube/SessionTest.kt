package org.openlearntube

import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.C
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in phases are run by an external harness across a real process boundary. */
@RunWith(AndroidJUnit4::class) class SessionTest {
    private fun phase()=InstrumentationRegistry.getArguments().getString("oltPhase").orEmpty()
    private fun until(timeout:Long=15000,check:()->Boolean) {
        val end=android.os.SystemClock.elapsedRealtime()+timeout
        while(android.os.SystemClock.elapsedRealtime()<end) {if(check())return;Thread.sleep(80)}
        throw AssertionError("Condition timed out")
    }
    private fun ActivityScenario<MainActivity>.desk(action:(Desk)->Unit) { onActivity {action(ViewModelProvider(it)[Desk::class.java])} }
    private fun ActivityScenario<MainActivity>.ready(id:String,video:Boolean) {
        until(85000) { var ready=false;desk { m->
            val p=Playback.running.value?.engine
            check(m.message.isEmpty() || m.video!=null) { m.message }
            check(p?.playerError==null) { p?.playerError?.errorCodeName.orEmpty() }
            ready=!m.busy && m.video?.id==id && p!=null && p.currentPosition>100 &&
                p.currentTracks.groups.any {it.type==C.TRACK_TYPE_AUDIO && it.isSelected} &&
                (video == p.currentTracks.groups.any {it.type==C.TRACK_TYPE_VIDEO && it.isSelected})
        };ready }
    }
    @Test fun selectedDeviceLive() {
        assumeTrue(phase()=="youtube")
        ActivityScenario.launch(MainActivity::class.java).use { s->
            s.desk {it.query="TED education";it.search()};until(85000){var done=false;s.desk { check(it.message.isEmpty()){it.message};done=it.hits.isNotEmpty() };done}
            for(id in listOf("jNQXAC9IVRw","eIho2S0ZahI","UF8uR6Z6KLc")){
                s.desk {it.open(id,0)};s.ready(id,true)
                s.desk {m-> val cue=m.video!!.en!!.lines.first();Playback.running.value!!.listen(cue,true)
                    Log.i("OLT-TEST","source=$id audio+video selected EN=${m.video!!.en!!.lines.size} cue=${cue.start}:${cue.end}") }
            }
        }
    }
    @Test fun seedOfflinePacks() {
        assumeTrue(phase()=="seed")
        ActivityScenario.launch(MainActivity::class.java).use {s->
            s.desk {it.open(Sample.id,0)};s.ready(Sample.id,true)
            s.desk {it.download("audio")}
            until {var done=false;s.desk { done=it.transfer==null && it.message.contains("đủ thành phần") };done}
            s.desk {it.download("video")}
            until {var done=false;s.desk { done=it.transfer==null && it.message.contains("đủ thành phần") };done}
        }
    }
    @Test fun reopenOfflinePacks()=runBlocking {
        assumeTrue(phase()=="offline")
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(1,android.provider.Settings.Global.getInt(ctx.contentResolver,"airplane_mode_on",0))
        val dao=StudyDb.get(ctx).dao()
        val packs=dao.forId(Sample.id);assertEquals(setOf("audio","video"),packs.map{it.kind}.toSet())
        ActivityScenario.launch(MainActivity::class.java).use {s->
            for(p in packs) {
                s.desk {it.open(p.source,0,p)};s.ready(p.source,p.kind=="video")
                var selected:Selection?=null
                s.desk {m->
                    val v=m.video!!;assertTrue((v.video ?: v.audio)!!.startsWith("file:"))
                    val en=v.en!!.lines.first();val svc=Playback.running.value!!
                    svc.listen(en,true);m.pick(en,1);selected=m.selection
                }
                until {var found=false;s.desk {found=it.entries.isNotEmpty() && it.gloss.isNotBlank()};found}
                s.recreate()
                s.desk {assertEquals(selected,it.selection);it.save()}
                until {var saved=false;s.desk {saved=it.selection==null};saved}
            }
            val c=dao.cards().first().single{it.source==Sample.id && it.word()=="learn"}
            val now=today();val rev=dao.schedule(c.id)!!
            if(rev.due<=now)assertTrue(dao.grade(c.id,rev.revision,5,now))
            assertTrue(dao.schedule(c.id)!!.due>now)
        }
    }
}
