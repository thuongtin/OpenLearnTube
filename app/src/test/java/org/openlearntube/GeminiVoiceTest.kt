package org.openlearntube

import java.io.File
import java.util.Base64
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GeminiVoiceTest {
    @get:Rule val tmp=TemporaryFolder()
    private val sent=ArrayList<Pair<Request,JSONObject>>()

    private fun server(code:Int,body:String)=OkHttpClient.Builder().addInterceptor { chain ->
        val request=chain.request()
        sent+=request to JSONObject(Buffer().also { requireNotNull(request.body).writeTo(it) }.readUtf8())
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("x")
            .body(body.toResponseBody("application/json".toMediaType())).build()
    }.build()

    private fun answer(part:String,status:String="completed")=
        """{"status":"$status","steps":[{"type":"model_output","content":[$part]}]}"""

    @Test fun sampleSpeechIsReadFromAResponseLargerThanTheTextLimit() { runBlocking {
        val wav="RIFF".toByteArray()+ByteArray(900_000) { 1 }
        val part="""{"type":"audio","mime_type":"audio/wav","data":"${Base64.getEncoder().encodeToString(wav)}"}"""
        assertArrayEquals(wav,sampleSpeech("Hello.","secret-key",server(200,answer(part))))
        val (request,body)=sent.single()
        assertEquals("secret-key",request.header("x-goog-api-key"))
        assertFalse(request.url.toString().contains("secret-key"))
        assertEquals(GeminiModels.SPEECH,body.getString("model"))
        assertFalse(body.getBoolean("store"))
        assertEquals("audio",body.getJSONObject("response_format").getString("type"))
    } }

    @Test fun unfinishedOrNonAudioSpeechIsRejected() {
        val text="""{"type":"text","text":"no"}"""
        for(body in listOf(answer(text),answer(text,"incomplete"))) {
            assertThrows(AiIncomplete::class.java) { runBlocking { sampleSpeech("Hello.","k",server(200,body)) } }
        }
        val quota=assertThrows(AiHttpError::class.java) { runBlocking { sampleSpeech("Hello.","k",server(429,"{}")) } }
        assertEquals(429,quota.code)
        assertEquals(3,sent.size)
    }

    @Test fun feedbackSendsTheRecordingAsWavWithTheSentence() { runBlocking {
        val part="""{"type":"text","text":"Nghe rõ."}"""
        assertEquals("Nghe rõ.",voiceFeedback(shortArrayOf(1,-2),"Café \"now\"","k",server(200,answer(part))))
        val content=sent.single().second.getJSONArray("input").getJSONObject(0).getJSONArray("content")
        assertTrue(content.getJSONObject(0).getString("text").endsWith(JSONObject.quote("Café \"now\"")))
        val audio=content.getJSONObject(1)
        assertEquals("audio/wav",audio.getString("mime_type"))
        val bytes=Base64.getDecoder().decode(audio.getString("data"))
        assertEquals(Pcm.HEADER+4,bytes.size)
        assertArrayEquals(byteArrayOf(1,0,-2,-1),bytes.copyOfRange(Pcm.HEADER,bytes.size))
    } }

    @Test fun cacheKeepsOneFilePerSentenceAndTrimsOldOnes() {
        val cache=SpeechCache(File(tmp.root,"speech"))
        val first=cache.save("One.",byteArrayOf(1))
        assertEquals(first,cache.file("One."))
        assertNotEquals(first,cache.file("Two."))
        first.setLastModified(1)
        repeat(40) { cache.save("Line $it.",byteArrayOf(2)) }
        assertFalse(first.exists())
        assertEquals(40,first.parentFile!!.listFiles()!!.size)
    }
}
