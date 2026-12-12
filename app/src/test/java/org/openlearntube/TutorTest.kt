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
    @Test fun mapping() {
        val random=Random(409)
        for(provider in Tutor.entries) repeat(200) {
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
