package org.openlearntube

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Remote media is a real HTTPS fixture. The extractor cannot accidentally contact YouTube. */
class CardActiveResumeTest {
    private class MediaOrigin(ctx:Context):Closeable {
        private val server=fixtureTlsServer(ctx)
        private val bytes=ctx.assets.open("sample/video.mp4").use{it.readBytes()}
        val url="https://localhost:${server.localPort}/video.mp4"
        val requests=AtomicInteger()
        @Volatile private var closed=false
        @Volatile private var failure:Throwable?=null
        private val worker=thread(isDaemon=true,name="card-resume-origin") {
            try {
                while(!closed) server.accept().use { socket ->
                    socket.soTimeout=12000
                    val input=socket.getInputStream().bufferedReader(Charsets.US_ASCII)
                    check(input.readLine()=="GET /video.mp4 HTTP/1.1")
                    var offset=0
                    var header=input.readLine()
                    while(!header.isNullOrEmpty()) {
                        if(header.startsWith("Range: bytes=",true))
                            offset=header.substringAfter('=').substringBefore('-').toInt()
                        header=input.readLine()
                    }
                    check(offset in bytes.indices)
                    requests.incrementAndGet()
                    val code=if(offset>0)206 else 200
                    val range=if(offset>0)"Content-Range: bytes $offset-${bytes.lastIndex}/${bytes.size}\r\n" else ""
                    val out=socket.getOutputStream()
                    out.write(("HTTP/1.1 $code Fixture\r\nContent-Type: video/mp4\r\n"+
                        "Accept-Ranges: bytes\r\nContent-Length: ${bytes.size-offset}\r\n"+
                        "${range}Connection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
                    out.write(bytes,offset,bytes.size-offset);out.flush()
                }
            } catch(e:Exception){if(!closed)failure=e}
        }
        fun healthy(){failure?.let{throw AssertionError("origin failed",it)}}
        override fun close(){closed=true;server.close();worker.join(1500)}
    }

    @Test fun confirmedCardReusesAHealthyActiveSource() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("cardActiveResume")=="1")
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val requests=AtomicInteger()
        val id="card_test01"
        val start=3200L
        val dao=StudyDb.get(ctx).dao()
        MediaOrigin(ctx).use { origin ->
            ActivityScenario.launch(MainActivity::class.java).use { activity ->
                lateinit var desk:Desk
                lateinit var player:Playback
                lateinit var v:Video
                val endDuringVisit=AtomicBoolean(false)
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
                        desk=Desk(it.application,
                            resolveSource={requests.incrementAndGet();throw IOException("Fixture resolver unavailable")},
                            persistRetainedVisit={ target,lesson ->
                                target.visit(lesson)
                                if(endDuringVisit.get()) withContext(Dispatchers.Main.immediate) {
                                    val e=player.engine
                                    check(e.duration>0)
                                    e.seekTo(e.duration);e.play()
                                    withTimeout(8000) { while(e.playbackState!=Player.STATE_ENDED) delay(25) }
                                }
                            }
                        ){_,_->emptyList()}
                        player=checkNotNull(Playback.running.value)
                        v=Sample.read(it.application).copy(id=id,video=origin.url,audio=null)
                        player.open(v,0)
                    }
                    await{main{player.engine.let{it.isPlaying && it.isCurrentMediaItemSeekable &&
                        it.bufferedPosition>=4500 && listOf(C.TRACK_TYPE_AUDIO,C.TRACK_TYPE_VIDEO).all{t->
                            it.currentTracks.groups.any{g->g.isSelected && g.type==t}
                        }}}}
                    activity.onActivity{player.engine.pause();desk.open(id,start,consent=false)}
                    await{main{!desk.busy && desk.resumeAsk==ResumeRequest(id,start)}}
                    assertEquals(0,requests.get())
                    val getBefore=origin.requests.get()
                    activity.onActivity{desk.confirmResume(checkNotNull(desk.resumeAsk))}
                    await{main{!desk.busy && (requests.get()>0 || desk.page=="watch")}}
                    Log.i("OLT-CardResume","consent=true extractCalls=${requests.get()} initialGets=$getBefore afterGets=${origin.requests.get()}")
                    assertEquals("A confirmed cue in the current stream should not resolve metadata again",0,requests.get())
                    await{main{player.engine.isPlaying && player.engine.currentPosition in start..start+900}}
                    val restored=runBlocking{dao.lesson(id)}
                    assertNotNull(restored)
                    assertTrue(restored!!.position in start..start+900)
                    assertTrue(main{player.source===v && player.engine.playerError==null && desk.resumeAsk==null})
                    // The quiz keeps its saved end time through consent for an active HTTPS stream.
                    val card=checkNotNull(runBlocking{dao.card(saved)})
                    val sample=Line(card.start,card.end,card.sentence)
                    activity.onActivity {
                        player.engine.pause()
                        desk.page="quiz"
                        desk.playCardSentence(card)
                    }
                    await{main{!desk.busy && desk.resumeAsk==ResumeRequest(id,start,CuePlayback(sample,CueMode.CARD))}}
                    assertEquals(0,requests.get())
                    assertTrue(main{!player.engine.playWhenReady})
                    activity.onActivity{desk.confirmResume(checkNotNull(desk.resumeAsk))}
                    await{main{player.engine.isPlaying && player.segment==sample}}
                    await{main{!player.engine.playWhenReady && player.segment==null}}
                    val hasStoppedAtCue=main{
                        player.engine.currentPosition in sample.end..(sample.end+500) && player.source===v
                    }
                    Log.i("OLT-CardResume","quizConsent=true sameSource=true stoppedAtCue=$hasStoppedAtCue")
                    assertTrue(hasStoppedAtCue)
                    assertEquals(0,requests.get())
                    origin.healthy()
                    val sentinel=restored.copy(opened=1L)
                    activity.onActivity {
                        player.engine.pause()
                        desk.page="library"
                        desk.open(id,start,consent=false)
                    }
                    await{main{!desk.busy && desk.resumeAsk==ResumeRequest(id,start)}}
                    runBlocking{dao.visit(sentinel)}
                    endDuringVisit.set(true)
                    activity.onActivity{desk.confirmResume(checkNotNull(desk.resumeAsk))}
                    await{main{!desk.busy && player.engine.playbackState==Player.STATE_ENDED && desk.message.isNotBlank()}}
                    val opened=runBlocking{dao.lesson(id)}?.opened
                    Log.i("OLT-CardResume","endedBeforeSeek=true rejected=true historyUntouched=${opened==sentinel.opened}")
                    assertEquals("Rejected retained seek must not record a new visit",sentinel.opened,opened)
                    assertTrue(main{desk.page=="library" && player.source===v})
                    assertEquals(0,requests.get())
                    endDuringVisit.set(false)
                    val beforeError=origin.requests.get()
                    activity.onActivity {
                        player.engine.stop() // Models an unusable media item without generating another GET.
                        desk.open(id,start,consent=false)
                    }
                    await{main{!desk.busy && desk.resumeAsk==ResumeRequest(id,start)}}
                    assertEquals(0,requests.get())
                    activity.onActivity{desk.confirmResume(checkNotNull(desk.resumeAsk))}
                    await{main{!desk.busy && requests.get()==1 && desk.message.isNotBlank()}}
                    assertEquals(beforeError,origin.requests.get())
                    assertNotNull(runBlocking{dao.card(saved)})
                    assertNotNull(runBlocking{dao.schedule(saved)})
                    assertTrue(main{player.engine.playbackState==Player.STATE_IDLE})
                    Log.i("OLT-CardResume","unusable=true explicitResolve=1 mediaGetsUnchanged=true cardAndScheduleRetained=true")
                } finally {
                    activity.onActivity { Playback.running.value?.engine?.stop() }
                }
            }
        }
    }
}
