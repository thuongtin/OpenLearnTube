package org.openlearntube

import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.encodeUtf8
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GeminiLiveTest {
    /** Answers the setup with [script]; binary frames, as the real server sends them. */
    private class Server(val script:(WebSocket,WebSocketListener)->Unit):WebSocket.Factory {
        val sent=CopyOnWriteArrayList<String>()
        lateinit var request:Request
        var closed=false
        @Volatile var aborted=false
        override fun newWebSocket(request:Request,listener:WebSocketListener):WebSocket {
            this.request=request
            val socket=object:WebSocket {
                override fun request()=request
                override fun queueSize()=0L
                override fun send(text:String):Boolean {
                    sent+=text
                    if(JSONObject(text).has("setup")) script(this,listener)
                    return true
                }
                override fun send(bytes:ByteString)=true
                override fun close(code:Int,reason:String?):Boolean { closed=true; return true }
                override fun cancel() { closed=true; aborted=true }
            }
            listener.onOpen(socket,Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(101).message("x").build())
            return socket
        }
    }

    private class Audio(val played:CountDownLatch=CountDownLatch(1)):LiveAudio {
        val out=CopyOnWriteArrayList<ByteArray>()
        var closed=false
        override fun read(buffer:ByteArray):Int { Thread.sleep(5); buffer.fill(1); return buffer.size }
        override fun play(pcm:ByteArray) { out+=pcm; played.countDown() }
        override fun flush() {}
        override fun close() { closed=true }
    }

    private fun WebSocketListener.say(socket:WebSocket,json:String)=onMessage(socket,json.encodeUtf8())

    @Test fun sessionSendsSetupAndMicrophoneAndPlaysTheReply() { runBlocking {
        val reply=Base64.getEncoder().encodeToString(ByteArray(48_000) { 2 })
        val audio=Audio()
        val server=Server { socket,listener ->
            listener.say(socket,"""{"setupComplete":{}}""")
            Thread {
                listener.say(socket,"""{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"data":"$reply"}}]},"outputTranscription":{"text":"Hel"}}}""")
                listener.say(socket,"""{"serverContent":{"outputTranscription":{"text":"lo."}}}""")
                audio.played.await(5,TimeUnit.SECONDS)
                Thread.sleep(150)
                listener.say(socket,"""{"goAway":{}}""")
            }.start()
        }
        var lines=emptyList<LiveLine>()
        var ready=false
        liveTalk("secret-key","It's \"late\".",server,{ audio },{ ready=true },{ lines=appendLine(lines,it) })
        assertTrue(ready)
        assertEquals(listOf(LiveLine(false,"Hello.")),lines)
        assertEquals("secret-key",server.request.header("x-goog-api-key"))
        assertFalse(server.request.url.toString().contains("secret-key"))
        val setup=JSONObject(server.sent.first()).getJSONObject("setup")
        assertEquals("models/${GeminiModels.LIVE}",setup.getString("model"))
        assertTrue(setup.toString().contains("late"))
        // The microphone is replaced by silence while the one-second reply is playing.
        val frames=server.sent.mapNotNull { JSONObject(it).optJSONObject("realtimeInput")?.optJSONObject("audio") }
        assertEquals("audio/pcm;rate=16000",frames.first().getString("mimeType"))
        assertTrue(Base64.getDecoder().decode(frames.last().getString("data")).all { it==0.toByte() })
        assertEquals(48_000,audio.out.single().size)
        assertTrue(audio.closed && server.closed)
    } }

    @Test fun aCloseBeforeSetupIsReportedAsRefusedWithoutOpeningTheMicrophone() {
        var opened=false
        val server=Server { socket,listener -> listener.onClosing(socket,1007,"API key not valid") }
        assertThrows(LiveRefused::class.java) {
            runBlocking { liveTalk("k","Hi.",server,{ opened=true; Audio() },{},{}) }
        }
        assertFalse(opened)
        assertTrue(server.closed)
        assertEquals(1,server.sent.size)
    }

    @Test fun aServerThatNeverAnswersTheSetupIsGivenUpOn() {
        val server=Server { _,_ -> }
        assertThrows(LiveRefused::class.java) {
            runBlocking { liveTalk("k","Hi.",server,{ Audio() },{},{},setupLimit=100) }
        }
        assertTrue(server.closed)
    }

    @Test fun aRejectedUpgradeKeepsItsStatus() {
        val server=Server { socket,listener ->
            listener.onFailure(socket,java.io.IOException("upgrade"),
                Response.Builder().request(socket.request()).protocol(Protocol.HTTP_1_1).code(429).message("x").build())
        }
        val error=assertThrows(AiHttpError::class.java) {
            runBlocking { liveTalk("k","Hi.",server,{ Audio() },{},{}) }
        }
        assertEquals(429,error.code)
    }

    @Test fun cancellingDropsQueuedFramesAndUnblocksTheMicrophoneFirst() { runBlocking {
        // A microphone that stalls until it is closed.
        val reading=CountDownLatch(1)
        val released=CountDownLatch(1)
        val audio=object:LiveAudio {
            override fun read(buffer:ByteArray):Int { reading.countDown(); released.await(); return -3 }
            override fun play(pcm:ByteArray) {}
            override fun flush() {}
            override fun close() { released.countDown() }
        }
        val server=Server { socket,listener -> listener.say(socket,"""{"setupComplete":{}}""") }
        val talk=launch(Dispatchers.Default) { liveTalk("k","Hi.",server,{ audio },{},{}) }
        assertTrue(reading.await(5,TimeUnit.SECONDS))
        withTimeout(5_000) { talk.cancelAndJoin() }
        assertTrue(server.aborted)
    } }

    @Test fun theTimeLimitEndsTheSessionAndReleasesTheMicrophone() { runBlocking {
        val audio=Audio()
        val server=Server { socket,listener -> listener.say(socket,"""{"setupComplete":{}}""") }
        liveTalk("k","Hi.",server,{ audio },{},{},limit=200)
        assertTrue(audio.closed && server.closed)
    } }
}
