package org.openlearntube

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

/** Which word timing a video shows: what is stored on this device wins over an offline pack's copy. */
@RunWith(AndroidJUnit4::class) class HeardTimingTest {
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
    @After fun close()=db.close()

    private val cue=Line(0,1_000,"Hello there")
    private fun video(en:Track)=Video("v1","Lesson",null,"file:///audio.m4a",false,en,null)

    @Test fun aRegeneratedDeviceTrackReplacesThePackCopy() { runBlocking {
        val packed=Track("en",true,listOf(cue.copy(words=listOf(WordTime(0,400),WordTime(400,1_000)))),"old@model")
        val fresh=listOf(Line(0,1_500,"Hello there friend",listOf(WordTime(0,300),WordTime(300,700),WordTime(700,1_500))))
        db.dao().timing(WordTiming("v1","en",CaptionPipeline.ORIGIN_DEVICE,"new@model",1,"",TimedLines.encode(fresh)))
        val shown=db.dao().withHeard(video(packed)).en!!
        assertEquals("new@model",shown.model)
        assertEquals(fresh,shown.lines)
    } }

    @Test fun regeneratedTimingForTheSourceCaptionsReplacesThePackCopy() { runBlocking {
        val packed=Track("en",false,listOf(cue.copy(words=listOf(WordTime(0,400),WordTime(400,1_000)))))
        val timed=listOf(cue.copy(words=listOf(WordTime(100,500),WordTime(500,1_000))))
        db.dao().timing(WordTiming("v1","en",CaptionPipeline.ORIGIN_SOURCE,"m",1,TimedLines.fingerprint(listOf(cue)),TimedLines.encode(timed)))
        assertEquals(timed,db.dao().withHeard(video(packed)).en!!.lines)
    } }

    @Test fun thePackCopyStaysWhenNothingMatchingIsStored() { runBlocking {
        val packed=video(Track("en",false,listOf(cue.copy(words=listOf(WordTime(0,400),WordTime(400,1_000))))))
        assertSame(packed,db.dao().withHeard(packed))
        // Timing stored for other cue text does not apply to these captions.
        val other=listOf(Line(0,1_000,"Goodbye now",listOf(WordTime(0,500),WordTime(500,1_000))))
        db.dao().timing(WordTiming("v1","en",CaptionPipeline.ORIGIN_SOURCE,"m",1,TimedLines.fingerprint(other),TimedLines.encode(other)))
        assertSame(packed,db.dao().withHeard(packed))
    } }
}
