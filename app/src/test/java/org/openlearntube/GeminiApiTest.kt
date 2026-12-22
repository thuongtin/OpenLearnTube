package org.openlearntube

import java.io.IOException
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.*
import okhttp3.Request
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GeminiApiTest {
    /** Serves one canned HTTP response on localhost and keeps what the client sent. */
    private class FakeServer(private val status:String,private val body:String,private val silent:Boolean=false):AutoCloseable {
        private val socket=ServerSocket(0)
        val received=StringBuilder()
        val got=CountDownLatch(1)
        val closedByClient=CountDownLatch(1)
        val url="http://127.0.0.1:${socket.localPort}/v1beta/interactions"
        private val worker=thread {
            runCatching {
                socket.accept().use { client ->
                    val input=client.getInputStream()
                    val head=StringBuilder()
                    while(!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
                    val length=Regex("(?i)content-length: (\\d+)").find(head)!!.groupValues[1].toInt()
                    val sent=ByteArray(length)
                    var read=0
                    while(read<length) read+=input.read(sent,read,length-read)
                    received.append(head).append(String(sent,Charsets.UTF_8))
                    got.countDown()
                    if(silent) {
                        runCatching { input.read() }
                        closedByClient.countDown()
                    } else {
                        val bytes=body.toByteArray()
                        client.getOutputStream().write(("HTTP/1.1 $status\r\nContent-Type: application/json\r\n"+
                            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray()+bytes)
                    }
                }
            }
        }
        override fun close() { socket.close(); worker.join(5000) }
    }

    private fun reply(text:String,status:String="completed")="""{"status":"$status","steps":[
        {"type":"thought","signature":"x"},
        {"type":"model_output","content":[{"type":"text","text":${JSONObject.quote(text)}}]}]}"""

    @Test fun requestIsStatelessAndCarriesHistory() {
        val body=Tutor.Gemini.request(GeminiModels.FAST,"go","I go",listOf(Turn("why?","because")),"and?",cardSchema())
        assertFalse(body.getBoolean("store"))
        val input=body.getJSONArray("input")
        assertEquals(listOf("user_input","model_output","user_input"),List(input.length()) { input.getJSONObject(it).getString("type") })
        assertEquals("because",input.getJSONObject(1).getJSONArray("content").getJSONObject(0).getString("text"))
        assertEquals("application/json",body.getJSONObject("response_format").getString("mime_type"))
        assertFalse(body.has("messages"))
    }
    @Test fun thoughtStepsAreResentUnchangedBeforeTheirReply() {
        val thoughts=interactionThoughts(JSONObject(reply("because")))
        val history=decodeTurns(encodeTurns(listOf(Turn("old","plain"),Turn("why?","because",thoughts))))
        val input=Tutor.Gemini.request(GeminiModels.BETTER,"go","I go",history,"and?").getJSONArray("input")
        assertEquals(listOf("user_input","model_output","user_input","thought","model_output","user_input"),
            List(input.length()) { input.getJSONObject(it).getString("type") })
        assertEquals("x",input.getJSONObject(3).getString("signature"))
        assertFalse(Tutor.OpenAI.request("m","go","I go",history,"and?").toString().contains("signature"))
    }
    @Test fun keyTravelsInAHeaderAndTheAnswerIsRead() {
        FakeServer("200 OK",reply("Xin chào 👋")).use { server ->
            val request=Request.Builder().url(server.url).header("x-goog-api-key","secret-key")
            val answer=runBlocking { interactionText(aiCall(request,interactionRequest("m",listOf("user" to "hi")))) }
            assertEquals("Xin chào 👋",answer)
            assertTrue(server.received.lines().first().let { "secret-key" !in it })
            assertTrue(server.received.contains("x-goog-api-key: secret-key",ignoreCase=true))
        }
    }
    @Test fun httpErrorsKeepTheirCodeAndAreNotRetried() {
        for((status,code) in listOf("400 Bad Request" to 400,"429 Too Many Requests" to 429,"503 Unavailable" to 503)) {
            FakeServer(status,"""{"error":{"message":"secret detail"}}""").use { server ->
                val failure=runCatching { runBlocking { aiCall(Request.Builder().url(server.url),JSONObject()) } }
                    .exceptionOrNull() as AiHttpError
                assertEquals(code,failure.code)
                assertFalse("secret" in aiFailureMessage(failure))
            }
        }
    }
    @Test fun blockedCutOffAndBrokenAnswersAreRefused() {
        for(status in listOf("failed","incomplete","requires_action"))
            assertTrue(runCatching { interactionText(JSONObject(reply("part",status))) }.exceptionOrNull() is AiIncomplete)
        assertTrue(runCatching { interactionText(JSONObject("""{"status":"completed","steps":[]}""")) }.exceptionOrNull() is AiIncomplete)
        FakeServer("200 OK","not json").use { server ->
            val failure=runCatching { runBlocking { aiCall(Request.Builder().url(server.url),JSONObject()) } }.exceptionOrNull()
            assertEquals(aiFailureMessage(org.json.JSONException("x")),aiFailureMessage(failure as Exception))
        }
    }
    @Test fun cancellingStopsTheRequestInFlight() {
        FakeServer("200 OK","",silent=true).use { server ->
            runBlocking {
                val call=launch(Dispatchers.IO) { aiCall(Request.Builder().url(server.url),JSONObject()) }
                assertTrue(server.got.await(5,TimeUnit.SECONDS))
                withTimeout(5000) { call.cancelAndJoin() }
            }
            assertTrue(server.closedByClient.await(5,TimeUnit.SECONDS))
        }
    }
    @Test fun aiQuestionNeedsFourDistinctOptionsAndAValidAnswer() {
        val good="""{"question":"q","options":["a","b","c","d"],"answer":3,"explanation":"e"}"""
        assertEquals(3,parseQuestion(good).answer)
        for(bad in listOf(good.replace("\"answer\":3","\"answer\":4"),good.replace("\"d\"","\"a\""),
            good.replace(",\"d\"",""),"{}"))
            assertTrue(runCatching { parseQuestion(bad) }.isFailure)
    }
}
