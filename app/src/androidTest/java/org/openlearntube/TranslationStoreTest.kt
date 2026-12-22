package org.openlearntube

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** A translation is stored by the caption job and shown only on the English cues it was made from. */
@RunWith(AndroidJUnit4::class) class TranslationStoreTest {
    private val ctx get()=ApplicationProvider.getApplicationContext<Context>()
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
    private val work get()=File(ctx.cacheDir,"translate-test")
    private val en=listOf(Line(0,900,"Hello."),Line(1000,1900,"Goodbye."))

    @After fun close() { db.close(); work.deleteRecursively() }

    private fun video(lines:List<Line>,vi:Track?=null)=Video("fixture","Fixture",null,null,false,Track("en",false,lines),vi)

    @Test fun translationIsStoredAndShownForTheSameCuesOnly() { runBlocking {
        val pipeline=CaptionPipeline(work,ModelStore(work),CrispAsr(File(ctx.applicationInfo.nativeLibraryDir)),db.dao(),
            googleKey={ "key" },now={ 1L },translate={ lines,_,_ -> lines.map { Line(it.start,it.end,"VI ${it.text}") } })
        val stages=ArrayList<CaptionProgress>()
        val outcome=pipeline.run(CaptionRequest("fixture","Fixture","",null,gemini=true,translate=en)) { stages+=it }
        assertTrue(outcome.ok)
        assertTrue(stages.all { it.translating })

        val shown=db.dao().withHeard(video(en)).vi!!
        assertEquals(listOf("VI Hello.","VI Goodbye."),shown.lines.map { it.text })
        assertEquals(GeminiModels.FAST,shown.model)
        assertNull(db.dao().withHeard(video(listOf(Line(0,900,"Changed.")))).vi)
        val source=Track("vi",false,listOf(Line(0,900,"Nguồn")))
        assertEquals(source,db.dao().withHeard(video(en,source)).vi)
        // The English cues changed under an attached translation, so it is dropped.
        assertNull(db.dao().withHeard(video(listOf(Line(0,900,"Changed.")),shown)).vi)
        // A pack's translation with nothing stored stays only on matching cue times.
        val packed=Video("pack","Pack",null,null,false,Track("en",false,en),shown)
        assertEquals(shown,db.dao().withHeard(packed).vi)
        assertNull(db.dao().withHeard(packed.copy(en=Track("en",false,listOf(Line(50,950,"Hello."))))).vi)
    } }
}
