package org.openlearntube

import org.junit.Test
import org.junit.Assert.*

class GeminiSegmentsTest {
    @Test fun responsePartsAndIncompleteAnswers() {
        fun parse(reason:String)=readGeminiResponse(org.json.JSONObject("""
            {"candidates":[{"finishReason":"$reason","content":{"parts":[
              {"text":"ignored","thought":true},{"text":"["},{"text":"]"}
            ]}}]}
        """),100,2000)
        assertTrue(parse("STOP").isEmpty())
        assertTrue(runCatching { parse("MAX_TOKENS") }.isFailure)
        for(time in listOf("-1","0.5","null","true","5001")) {
            val raw="""[{"startMs":$time,"endMs":5000,"text":"Test"}]"""
            assertTrue(runCatching { parseSegments(raw,0,5000) }.isFailure)
        }
    }
    @Test fun boundsAndOffsets() {
        for(i in 1..30000 step 37) {
            val json="""[{"startMs":0,"endMs":$i,"text":"Hello"}]"""
            assertEquals(Line(50000,50000L+i,"Hello"),parseSegments(json,50000,i.toLong()).single())
            assertTrue(runCatching { parseSegments(json,0,i-1L) }.isFailure)
            assertTrue(runCatching { parseSegments(json.dropLast(1)+","+json.drop(1),0,30000) }.isFailure)
        }
    }
}
