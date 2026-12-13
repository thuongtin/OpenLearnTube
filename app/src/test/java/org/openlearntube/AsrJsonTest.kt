package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AsrJsonTest {
    /** Shape written by crispasr -ojf at the pinned commit (trimmed from a run on the Pad). */
    private val sample="""
        {
          "crispasr": {"backend": "cohere_v2", "model": "model.gguf", "language": "en"},
          "transcription": [
            {
              "timestamps": {"from": "00:00:07,690", "to": "00:00:09,740"},
              "offsets": {"from": 7690, "to": 9740},
              "text": "In 1772, English",
              "words": [
                {"text": "In", "t0": 769, "t1": 782, "offsets": {"from": 7690, "to": 7820}},
                {"text": "1772,", "t0": 782, "t1": 916, "offsets": {"from": 7820, "to": 9160}},
                {"text": " English", "t0": 929, "t1": 974, "offsets": {"from": 9290, "to": 9740}}
              ]
            }
          ]
        }
    """.trimIndent()

    @Test fun readsWordsWithMillisecondTimes() {
        assertEquals(
            listOf(HeardWord("In",7690,7820),HeardWord("1772,",7820,9160),HeardWord("English",9290,9740)),
            AsrJson.words(sample),
        )
    }

    @Test fun shiftsAWindowToItsPlaceInTheSource() {
        val words=AsrJson.words(sample,offset=180_000)
        assertEquals(187_690L,words.first().start)
        assertEquals(189_740L,words.last().end)
    }

    @Test fun dropsWordsWithoutTextOrTimes() {
        val json=JSONObject().put("transcription",JSONArray().put(JSONObject().put("words",JSONArray()
            .put(JSONObject().put("text","  ").put("offsets",JSONObject().put("from",0).put("to",10)))
            .put(JSONObject().put("text","late").put("offsets",JSONObject().put("from",50).put("to",40)))
            .put(JSONObject().put("text","bare"))
            .put(JSONObject().put("text","kept").put("offsets",JSONObject().put("from",60).put("to",90))))))
        assertEquals(listOf(HeardWord("kept",60,90)),AsrJson.words(json.toString()))
    }

    @Test fun anOutputWithoutTranscriptionIsAFailure() {
        assertThrows(AsrFailure::class.java) { AsrJson.words("""{"crispasr":{}}""") }
    }

    @Test fun anEmptyTranscriptionHasNoWords() {
        assertEquals(emptyList<HeardWord>(),AsrJson.words("""{"transcription":[{"text":"","words":[]}]}"""))
    }

    @Test fun wordsAreAlwaysSortedAndWellFormed() { runBlocking {
        val word=Arb.list(Arb.long(-50L..5_000L),2..2)
        checkAll(Arb.list(Arb.list(word,0..20),0..4),Arb.long(0L..10_000_000L),Arb.string(0..6)) { segments,offset,text ->
            val json=JSONObject().put("transcription",JSONArray().apply {
                segments.forEach { words ->
                    put(JSONObject().put("words",JSONArray().apply {
                        words.forEach { (a,b) -> put(JSONObject().put("text","w$text").put("offsets",JSONObject().put("from",a).put("to",b))) }
                    }))
                }
            })
            val heard=AsrJson.words(json.toString(),offset)
            assertEquals(segments.flatten().count { (a,b) -> a>=0 && b>=a },heard.size)
            heard.zipWithNext().forEach { (a,b) -> assertTrue(a.start<=b.start) }
            heard.forEach { assertTrue(it.start>=offset && it.end>=it.start && it.text.isNotBlank()) }
        }
    } }

    @Test fun runnerAlwaysPassesNoGpuAndTheThreadCount() {
        val asr=CrispAsr(File("/lib"),threads=4)
        val command=asr.command(File("/m.gguf"),File("/a.wav"),File("/w/asr"))
        assertEquals(File("/lib","libcrispasr_cli.so").path,command.first())
        assertTrue("-ng" in command)
        assertEquals("4",command[command.indexOf("-t")+1])
        assertEquals("en",command[command.indexOf("-l")+1])
        assertEquals(File("/w/asr").path,command[command.indexOf("-of")+1])
        assertTrue("-ojf" in command)
    }

    @Test fun logTailKeepsOnlyTheLastBytes() { runBlocking {
        checkAll(Arb.list(Arb.string(0..3_000),0..12),Arb.int(1..64)) { chunks,small ->
            for(limit in listOf(small,4096)) {
                val tail=Tail(limit)
                chunks.forEach { tail.append(it.toByteArray(Charsets.US_ASCII)) }
                assertEquals(chunks.joinToString("").takeLast(limit),tail.text())
            }
        }
    } }

    @Test fun logTailDrainsAStreamToItsEnd() {
        val tail=Tail(4096)
        tail.drain(("x".repeat(20_000)+"END").byteInputStream())
        val text=tail.text()
        assertEquals(4096,text.length)
        assertTrue(text.endsWith("END"))
    }
}
