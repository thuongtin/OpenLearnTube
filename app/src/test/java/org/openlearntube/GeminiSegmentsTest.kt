package org.openlearntube

import java.io.File
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*

class GeminiSegmentsTest {
    private fun word(text:String,from:Int,start:String,end:String)=JSONObject().put("type","word_info")
        .put("text",text).put("start_index",from).put("start_offset",start).put("end_offset",end)

    private fun response(text:String,vararg words:JSONObject,status:String="completed")=JSONObject().put("status",status)
        .put("steps",JSONArray().put(JSONObject().put("type","model_output").put("content",JSONArray().put(
            JSONObject().put("type","text").put("text",text).put("annotations",JSONArray(words.toList()))))))

    private fun at(text:String,part:String)=text.substring(0,text.indexOf(part)).toByteArray(Charsets.UTF_8).size

    @Test fun byteOffsetsKeepPunctuationWithNonAsciiText() {
        val text="Café “Zoë” – naïve, isn’t it?"
        val words=listOf("Café","Zoë","naïve","isn’t","it").mapIndexed { i,w ->
            // The opening quote belongs to the word it precedes.
            word(w,at(text,if(w=="Zoë") "“Zoë" else w),"${i}.100s","${i}.400s")
        }
        val heard=transcriptionWords(response(text,*words.toTypedArray()),60_000,10_000)
        assertEquals(listOf("Café","“Zoë” –","naïve,","isn’t","it?"),heard.map { it.text })
        assertEquals(HeardWord("Café",60_100,60_400),heard.first())
    }

    @Test fun missingByteOffsetsFallBackToTheWordText() {
        val plain=JSONObject().put("type","word_info").put("text","Hello").put("start_offset","0s").put("end_offset","1.25s")
        assertEquals(listOf(HeardWord("Hello",0,1250)),transcriptionWords(response("Hello.",plain),0,2000))
    }

    @Test fun silenceGivesNoWordsAndBadAnswersFail() {
        assertTrue(transcriptionWords(response(""),0,2000).isEmpty())
        assertTrue(transcriptionWords(JSONObject().put("status","completed").put("steps",JSONArray()),0,2000).isEmpty())
        fun fails(body:JSONObject)=assertTrue(runCatching { transcriptionWords(body,0,2000) }.isFailure)
        fails(response("Hi",word("Hi",0,"0s","1s"),status="incomplete"))
        fails(response("Speech without timing"))
        for((start,end) in listOf("-1s" to "1s","1s" to "0.5s","0s" to "9s","0s" to "1","x" to "1s"))
            fails(response("Hi",word("Hi",0,start,end)))
    }

    @Test fun requestAsksForVerbatimWordTimingWithoutRetention() {
        val body=transcriptionRequest(byteArrayOf(1,2,3))
        assertEquals(GeminiModels.TRANSCRIBE,body.getString("model"))
        assertFalse(body.getBoolean("store"))
        val audio=body.getJSONArray("input").getJSONObject(0)
        assertEquals("audio/wav",audio.getString("mime_type"))
        assertEquals("AQID",audio.getString("data"))
        val mode=body.getJSONObject("generation_config").getJSONObject("transcription_config").getJSONObject("mode")
        assertEquals("verbatim",mode.getString("type"))
        assertEquals("word",mode.getJSONArray("timestamp_granularities").getString(0))
    }

    /** Answers without a network and keeps the request that would have been sent. */
    private fun fake(code:Int,body:String,sent:MutableList<Request>)=OkHttpClient.Builder().addInterceptor { chain ->
        sent+=chain.request()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("fake")
            .body(body.toResponseBody()).build()
    }.build()

    private fun clip(seconds:Int)=File.createTempFile("clip",".wav").apply {
        deleteOnExit(); writeBytes(ByteArray(Pcm.HEADER+seconds*2*Pcm.RATE))
    }

    @Test fun windowIsSentOnceWithTheKeyInAHeader() {
        val sent=mutableListOf<Request>()
        val answer=response("Hi.",word("Hi",0,"0.5s","1s")).toString()
        val heard=runBlocking { transcribeWindow(clip(2),30_000,"secret-key",fake(200,answer,sent)) }
        assertEquals(listOf(HeardWord("Hi.",30_500,31_000)),heard)
        val request=sent.single()
        assertEquals("secret-key",request.header("x-goog-api-key"))
        assertEquals(GEMINI_API_REVISION,request.header("Api-Revision"))
        assertFalse("secret-key" in request.url.toString())
    }

    @Test fun quotaErrorsKeepTheirCodeAndAreNotRetried() {
        val sent=mutableListOf<Request>()
        val failure=runCatching { runBlocking { transcribeWindow(clip(1),0,"k",fake(429,"{}",sent)) } }
        assertEquals(429,(failure.exceptionOrNull() as AiHttpError).code)
        assertEquals(1,sent.size)
    }

    @Test fun clipsLongerThanOneWindowAreNeverSent() {
        val sent=mutableListOf<Request>()
        assertTrue(runCatching { runBlocking { transcribeWindow(clip(31),0,"k",fake(200,"{}",sent)) } }.isFailure)
        assertTrue(sent.isEmpty())
    }
}
