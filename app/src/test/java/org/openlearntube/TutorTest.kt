package org.openlearntube

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class TutorTest {
    @Test fun providerModelId() {
        val id="ft:gpt-4o-mini:org::suffix"
        assertTrue(validModelId(id))
        assertEquals(id,Tutor.OpenAI.request(id,"term","a term").getString("model"))
        for(invalid in listOf("","bad id","bad\n","a".repeat(513))) assertFalse(validModelId(invalid))
    }
    @Test fun conversation() {
        val turns=(1..8).map { Turn("q$it","a$it") }
        val recent=decodeTurns(encodeTurns(turns))
        assertEquals(turns.takeLast(5),recent)
        for(provider in Tutor.entries-Tutor.Gemini) {
            val messages=provider.request("model","go","I go",recent,"why?").getJSONArray("messages")
            assertEquals(11,messages.length())
            assertEquals("assistant",messages.getJSONObject(9).getString("role"))
            assertEquals("a8",messages.getJSONObject(9).getString("content"))
            assertTrue(messages.getJSONObject(10).getString("content").endsWith("why?"))
        }
    }
    @Test fun suggestions() {
        val draft=offlineDraft(Entry("đi","ɡəʊ","dictionary","verb"),"I go")
        assertTrue(draft.details().contains("I go"))
        assertTrue(draft.details().contains("verb"))
        assertEquals("đi",draft.sense?.gloss)
        assertTrue(runCatching { parseDraft("{}") }.isFailure)
        assertEquals("đi",parseDraft("""{"meaning":"đi","example":"Go now","note":"verb"}""").meaning)
    }
    @Test fun mapping() {
        val random=Random(409)
        for(provider in Tutor.entries-Tutor.Gemini) repeat(200) {
            val word="term"+random.nextInt()
            val line="He said \"$word\".\nXin chào!"
            val req=provider.request("model",word,line)
            val prompt=req.getJSONArray("messages").getJSONObject(0).getString("content")
            val data=JSONObject(prompt.substring(prompt.indexOf('{')))
            assertEquals(line,data.getString("sentence"))
            assertEquals(word,data.getString("term"))
            val quoted=JSONObject.quote(line)
            val response=if(provider==Tutor.OpenAI) """{"choices":[{"message":{"content":$quoted}}]}"""
                else """{"content":[{"type":"text","text":$quoted}]}"""
            assertEquals(line,provider.answer(JSONObject(response)))
            assertTrue(runCatching { provider.answer(JSONObject(response.replace(quoted,"null"))) }.isFailure)
        }
        assertFalse(aiClient.followRedirects)
        assertFalse(aiClient.retryOnConnectionFailure)
        assertNull(aiClient.cache)
        assertEquals(60000,aiClient.readTimeoutMillis)
        assertEquals(60000,aiClient.callTimeoutMillis)
    }
}
