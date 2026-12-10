package org.openlearntube

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

/**
 * Runs the whole caption pipeline on this device with the real runner and model: decoding an
 * AAC file, cutting it into windows, transcribing them in one batch and saving word timing.
 *
 * The model is too large to ship with the tests, so this only runs when the pinned Q8_0 model
 * and a speech recording were pushed beside the app first; it is skipped otherwise:
 *
 *     adb push cohere-transcribe-2-nano-q8_0.gguf speech.m4a \
 *         /sdcard/Android/data/org.openlearntube.android/files/asr-test/
 *
 * The recording is the [SCRIPT] read aloud with short pauses between sentences (about 47 s).
 */
@RunWith(AndroidJUnit4::class) class CaptionPipelineDeviceTest {
    private val ctx get()=ApplicationProvider.getApplicationContext<Context>()
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
    private val dir get()=InstrumentationRegistry.getArguments().getString("oltAsrDir")?.let(::File) ?: File(ctx.getExternalFilesDir(null),"asr-test")
    private val audio get()=File(dir,"speech.m4a")
    private val work get()=File(ctx.cacheDir,"asr-pipeline-test")

    @Before fun needsModelAndRecording() {
        val model=File(dir,AsrModel.Q8.file)
        assumeTrue("push the pinned model and speech.m4a to $dir",model.length()==AsrModel.Q8.bytes && audio.isFile)
        val marker=File(dir,AsrModel.Q8.file+".verified")
        if(runCatching { marker.readText() }.getOrNull()!=AsrModel.Q8.sha256) {
            assertEquals("the pushed model is not the pinned one",AsrModel.Q8.sha256,sha256(model))
            marker.writeText(AsrModel.Q8.sha256)
        }
    }

    @After fun close() {
        db.close()
        work.deleteRecursively()
    }

    private fun pipeline()=CaptionPipeline(work,ModelStore(dir),CrispAsr(File(ctx.applicationInfo.nativeLibraryDir)),db.dao(),now={ 1234L })

    private fun video(en:Track?)=Video("fixture","Fixture",null,Uri.fromFile(audio).toString(),false,en,null)

    @Test fun videoWithoutEnglishCaptionsGetsCaptionsFromTheModel() { runBlocking {
        val stages=ArrayList<CaptionProgress.Stage>()
        val outcome=pipeline().run(CaptionRequest("fixture","Fixture",Uri.fromFile(audio).toString(),null)) { stages+=it.stage }
        assertTrue(outcome.message,outcome.ok)
        assertEquals(CaptionProgress.Stage.entries.toList(),stages.distinct())
        assertTrue("the work directory is removed",!work.exists())

        val row=checkNotNull(db.dao().timing("fixture","en",CaptionPipeline.ORIGIN_DEVICE))
        assertEquals(AsrModel.Q8.id,row.model)
        val lines=checkNotNull(TimedLines.decode(row.body))
        lines.forEach { Log.i(TAG,"${it.start}-${it.end} ${it.text} ${it.words.size}") }
        val text=lines.joinToString(" ") { it.text }.lowercase()
        for(word in listOf("weather","tea","park","bakery","grandmother","childhood")) assertTrue("$word in $text",word in text)
        assertTrue("several sentences: $lines",lines.size>=6)
        lines.zipWithNext().forEach { (a,b) -> assertTrue("$a before $b",a.end<=b.start) }
        // Words from the later windows are placed on the recording's clock, not the window's.
        assertTrue(lines.last().toString(),lines.last().start>=30_000 && lines.last().end<=48_000)
        assertTrue("most cues have word timing",lines.count { it.words.isNotEmpty() }*4>=lines.size*3)

        val shown=db.dao().withHeard(video(null)).en
        assertEquals(AsrModel.Q8.id,shown?.model)
        assertEquals(lines,shown?.lines)
    } }

    @Test fun sourceCaptionsGetWordTimingAlignedToTheRecording() { runBlocking {
        val (first,second)=SCRIPT
        val own=listOf(Line(0,26_500,first),Line(26_500,47_000,second))
        val outcome=pipeline().run(CaptionRequest("fixture","Fixture",Uri.fromFile(audio).toString(),own)) { }
        assertTrue(outcome.message,outcome.ok)
        assertEquals(2,outcome.timed)

        val row=checkNotNull(db.dao().timing("fixture","en",CaptionPipeline.ORIGIN_SOURCE))
        assertEquals(TimedLines.fingerprint(own),row.cues)
        val shown=checkNotNull(db.dao().withHeard(video(Track("en",false,own))).en).lines
        shown.forEach { line -> Log.i(TAG,line.text.split(' ').zip(line.words).joinToString(" ") { (w,t) -> "$w@${t.start}" }) }
        assertEquals(own.map { it.copy(words=emptyList()) },shown.map { it.copy(words=emptyList()) })
        for(line in shown) {
            assertTrue(line.toString(),TimedLines.valid(line,line.words))
            line.words.zipWithNext().forEach { (a,b) -> assertTrue("$a before $b",a.start<=b.start) }
        }
        // "bakery" is said about four seconds into the second paragraph, well after it starts.
        val words=shown[1].text.split(' ')
        val bakery=shown[1].words[words.indexOfFirst { it.startsWith("bakery") }]
        assertTrue(bakery.toString(),bakery.start in 28_000..34_000)
    } }

    private fun sha256(file:File):String {
        val md=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer=ByteArray(1 shl 20)
            while(true) { val n=input.read(buffer); if(n<0) break; md.update(buffer,0,n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG="CaptionPipelineTest"
        val SCRIPT=listOf(
            "The weather today is cold and windy in the north. Many people stayed at home and drank hot tea by the window. " +
                "In the afternoon the rain stopped and the sun came out over the hills. Children ran outside to play in the park, " +
                "and their parents walked slowly behind them. Tomorrow will be warmer, so it is a good day for a long walk by the river.",
            "My brother works at a small bakery near the station. He starts at five in the morning and makes bread for the whole town. " +
                "On Sundays he closes the shop and visits our grandmother in the village. She always cooks a big lunch and tells stories about her childhood.",
        )
    }
}
