package org.openlearntube

import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** Remote media is a real HTTPS fixture. The extractor cannot accidentally contact YouTube. */
class CardActiveResumeTest {
    @Test fun confirmedCardReusesAHealthyActiveSource() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("cardActiveResume")=="1")
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val requests=AtomicInteger()
        val id="card_test01"
        val start=3200L
        val dao=StudyDb.get(ctx).dao()
        val bytes=ctx.assets.open("sample/video.mp4").use{it.readBytes()}
        PartialTlsOrigin(ctx,bytes,0,path="/video.mp4").use { origin ->
            origin.expect(PartialTlsOrigin.Mode.FULL)
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                lateinit var desk:Desk
                lateinit var player:Playback
                lateinit var v:Video
                val saved=runBlocking{dao.save(Card(source=id,title="Remote fixture",start=start,end=5900,
                    sentence="A ticket.",lo=2,hi=8,gloss="Vé.",createdDay=today()))}
                fun await(condition:()->Boolean) {
                    val deadline=SystemClock.elapsedRealtime()+12_000
                    do{if(condition())return;Thread.sleep(25)}while(SystemClock.elapsedRealtime()<deadline)
                    error("Expected state did not arrive")
                }
                fun main(block:()->Boolean):Boolean {
                    var value=false;activity.onActivity{value=block()};return value
                }
                try {
                    await{main{Playback.running.value!=null}}
                    activity.onActivity {
                        desk=Desk(it.application,resolveSource={requests.incrementAndGet();throw IOException("Fixture resolver unavailable")}){_,_->emptyList()}
                        player=checkNotNull(Playback.running.value)
                        v=Sample.read(it.application).copy(id=id,video=origin.url,audio=null)
                        player.open(v,6400)
                    }
                    await{main{player.engine.let{it.isPlaying && it.isCurrentMediaItemSeekable &&
                        it.bufferedPosition>=7500 && it.currentTracks.groups.any{g->g.isSelected && g.type==C.TRACK_TYPE_AUDIO}}}}
                    activity.onActivity{player.engine.pause();desk.open(id,start,consent=false)}
                    await{main{!desk.busy && desk.resumeAsk==(id to start)}}
                    assertEquals(0,requests.get())
                    val getBefore=origin.requests.get()
                    activity.onActivity{desk.confirmResume(id,start)}
                    await{main{!desk.busy && (requests.get()>0 || desk.page=="watch")}}
                    Log.i("OLT-CardResume","consent=true extractCalls=${requests.get()} initialGets=$getBefore afterGets=${origin.requests.get()}")
                    assertEquals("A confirmed cue in the current stream should not resolve metadata again",0,requests.get())
                    await{main{player.engine.isPlaying && player.engine.currentPosition in start..start+900}}
                    val restored=runBlocking{dao.lesson(id)}
                    assertNotNull(restored)
                    assertTrue(restored!!.position in start..start+900)
                    assertTrue(main{player.source===v && player.engine.playerError==null && desk.resumeAsk==null})
                    origin.healthy()
                    val beforeError=origin.requests.get()
                    activity.onActivity {
                        player.engine.stop() // Models an unusable media item without generating another GET.
                        desk.open(id,start,consent=false)
                    }
                    await{main{!desk.busy && desk.resumeAsk==(id to start)}}
                    assertEquals(0,requests.get())
                    activity.onActivity{desk.confirmResume(id,start)}
                    await{main{!desk.busy && requests.get()==1 && desk.message.isNotBlank()}}
                    assertEquals(beforeError,origin.requests.get())
                    assertNotNull(runBlocking{dao.card(saved)})
                    assertNotNull(runBlocking{dao.schedule(saved)})
                    assertTrue(main{player.engine.playbackState==Player.STATE_IDLE})
                    Log.i("OLT-CardResume","unusable=true explicitResolve=1 mediaGetsUnchanged=true cardAndScheduleRetained=true")
                } finally {
                    activity.onActivity { if(Playback.running.value===player)player.engine.stop() }
                }
            }
        }
    }
}
