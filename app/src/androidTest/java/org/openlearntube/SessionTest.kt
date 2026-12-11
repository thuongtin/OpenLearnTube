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
                s.desk { it.prepareCaptions(it.video!!) }; until { var done=false;s.desk {done=it.video!!.pendingCaptions.isEmpty()};done }
                s.desk {m-> val cue=m.video!!.en!!.lines.first();Playback.running.value!!.listen(cue,true)
                    Log.i("OLT-TEST","source=$id audio+video selected EN=${m.video!!.en!!.lines.size} cue=${cue.start}:${cue.end}") }
            }
        }
    }
    @Test fun deniedMediaIsNeverRetriedOrSwitched() {
        val ds=androidx.media3.datasource.DataSpec(android.net.Uri.parse("https://example.invalid/media"))
        val policy=SourceLoadPolicy()
        for(code in listOf(401,403,429)){
            val err=androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException(code,null,null,emptyMap(),ds,byteArrayOf())
            val info=androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo(
                androidx.media3.exoplayer.source.LoadEventInfo(0,ds,0),androidx.media3.exoplayer.source.MediaLoadData(C.DATA_TYPE_MEDIA),err,1)
            assertEquals(C.TIME_UNSET,policy.getRetryDelayMsFor(info))
            assertNull(policy.getFallbackSelectionFor(androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackOptions(2,0,2,0),info))
        }
    }
    @Test fun playingWithoutCaptionsDoesNotRestartWhenLearningLoadsText() {
        ActivityScenario.launch(MainActivity::class.java).use { s->
            s.desk { it.open(Sample.id,0,fresh=true) };s.ready(Sample.id,true)
            s.desk { m->
                // Lessons open in study mode, which loads captions at once. Plain watching is the
                // caption-free start this test needs before learning asks for the text.
                if(m.learning) m.toggleLearning()
                assertFalse(m.learning)
                val base=m.video!!
                val xml="""<tt><body><div><p begin="0s" end="3s">Test.</p></div></body></tt>"""
                Playback.running.value!!.open(base.copy(id="fixture-lazy",en=null,vi=null,
                    pendingCaptions=listOf(CaptionRef("en",false,false,xml))),1500)
            }
            s.ready("fixture-lazy",true)
            // A nominated initial position is visible while buffering. Observe actual
            // progress from that position before measuring caption-only changes.
            until {
                var started=false
                s.desk { val e=Playback.running.value!!.engine;started=e.isPlaying && e.currentPosition>1750 }
                started
            }
            var before=0L;var transitions=0;var discontinuities=0
            val observer=object:androidx.media3.common.Player.Listener {
                override fun onMediaItemTransition(item:androidx.media3.common.MediaItem?,reason:Int){transitions++}
                override fun onPositionDiscontinuity(old:androidx.media3.common.Player.PositionInfo,new:androidx.media3.common.Player.PositionInfo,reason:Int){discontinuities++}
            }
            s.desk { m->
                val e=Playback.running.value!!.engine
                assertNull(m.video!!.en);assertEquals("fixture-lazy",e.currentMediaItem?.mediaId)
                e.addListener(observer);before=e.currentPosition;m.prepareCaptions(m.video!!)
            }
            try {
                until {
                    var done=false
                    s.desk { m->
                        val e=Playback.running.value!!.engine
                        check(e.playerError==null)
                        done=m.video?.en?.lines?.singleOrNull()?.text=="Test." && e.isPlaying && e.currentPosition>before+200
                    }
                    done
                }
                s.desk {
                    assertEquals("media item replaced",0,transitions);assertEquals("playhead jumped",0,discontinuities)
                }
            } finally {s.desk {Playback.running.value?.engine?.removeListener(observer)}}
        }
    }
    @Test fun lastCueLoopsAndOneShotStaysSelected() {
        ActivityScenario.launch(MainActivity::class.java).use { s->
            s.desk {it.open(Sample.id,0,fresh=true)};s.ready(Sample.id,true)
            s.desk { m->
                val p=Playback.running.value!!;p.engine.setPlaybackSpeed(2f)
                p.listen(m.video!!.en!!.lines.last(),true);p.engine.seekTo(8950)
            }
            until { var looped=false;s.desk {val p=Playback.running.value!!.engine;looped=p.isPlaying && p.currentPosition in 6000L..7200L};looped }
            s.desk {m->val p=Playback.running.value!!;p.listen(m.video!!.en!!.lines.first(),false);p.engine.seekTo(2900)}
            until {var paused=false;s.desk {val p=Playback.running.value!!;paused=!p.engine.playWhenReady && p.studied?.start==0L};paused}
            s.desk {m->val p=Playback.running.value!!;m.pick(p.studied!!,1);m.closeLookup();assertEquals(0L,p.studied?.start)}
            s.desk {m->val p=Playback.running.value!!;p.listen(m.video!!.en!!.lines.last(),true);p.engine.seekTo(4500)}
            until {var clear=false;s.desk {clear=Playback.running.value!!.studied==null};clear}
        }
    }
    @Test fun seedOfflinePacks() {
        assumeTrue(phase()=="seed")
        ActivityScenario.launch(MainActivity::class.java).use {s->
            s.desk {it.open(Sample.id,0,fresh=true)};s.ready(Sample.id,true)
            // Exercise the real HTTPS downloader with media published by this project, never a YouTube redistribution.
            val root="https://raw.githubusercontent.com/thuongtin/OpenLearnTube/90b14b2d4d58ad7d7b7c7fb4917075afe0062a8f/app/src/main/assets/sample/"
            s.desk { m-> Playback.running.value!!.open(m.video!!.copy(video=root+"video.mp4",audio=root+"audio.m4a"),0) }
            until {var changed=false;s.desk {changed=it.video?.video?.startsWith(root)==true};changed}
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
        val uid=android.os.Process.myUid()
        val tx=android.net.TrafficStats.getUidTxBytes(uid)
        val rx=android.net.TrafficStats.getUidRxBytes(uid)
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
            val sent=android.net.TrafficStats.getUidTxBytes(uid)-tx
            val received=android.net.TrafficStats.getUidRxBytes(uid)-rx
            Log.i("OLT-TEST","offline UID delta tx=$sent rx=$received")
            if(tx>=0 && rx>=0){assertEquals(0L,sent);assertEquals(0L,received)}
        }
    }
}
