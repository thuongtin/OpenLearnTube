package org.openlearntube
import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
@RunWith(AndroidJUnit4::class) class StorageTest {
    private val ctx get()=ApplicationProvider.getApplicationContext<Context>()
    @Test fun durableContextAndReview()=runBlocking {
        val name="test-${UUID.randomUUID()}"
        fun connect()=Room.databaseBuilder(ctx,StudyDb::class.java,name).build()
        val db=connect();val d=db.dao()
        val c=Card(source="sample",title="T",start=0,end=2,sentence="I learn",lo=2,hi=7,gloss="học",createdDay=10)
        val a=d.save(c);assertEquals(a,d.save(c.copy(gloss="tìm hiểu")))
        d.save(c.copy(start=3,end=5));d.save(c.copy(sentence="pick up",lo=0,hi=7,gloss=""))
        assertTrue(d.grade(a,0,5,10));assertFalse(d.grade(a,0,5,10));assertEquals(1,d.reviewed(10).first())
        assertFalse(d.grade(a,1,5,10));assertTrue(d.grade(a,1,5,11))
        db.close()
        val reopened=connect();val r=reopened.dao()
        assertEquals(3,r.cards().first().size);assertEquals("tìm hiểu",r.card(a)?.gloss);assertEquals(17L,r.schedule(a)?.due)
        assertTrue(r.grade(a,2,2,17)); assertEquals(0,r.schedule(a)?.streak)
        reopened.close();ctx.deleteDatabase(name);Unit
    }
    @Test fun preparedDictionaryRetriesFailedUnpackAndKeepsVerifiedEntries() {
        val backing = File(ctx.cacheDir, "dictionary-${UUID.randomUUID()}")
        assertTrue(backing.mkdir())
        val isolated = object : ContextWrapper(ctx) {
            override fun getNoBackupFilesDir() = backing
        }
        val finalDb = File(backing, "en-vi-72c1f2a1.sqlite")
        val blocked = File(backing, "${finalDb.name}.part")
        val sentinel = File(blocked, "blocker")
        try {
            assertTrue(blocked.mkdir())
            sentinel.writeText("fixture")
            val dictionary = Dictionary(isolated)
            assertTrue(runCatching { dictionary.prepare() }.exceptionOrNull() is java.io.IOException)
            assertFalse(finalDb.exists())
            assertEquals("fixture", sentinel.readText())
            assertTrue(sentinel.delete())
            assertTrue(blocked.delete())
            dictionary.prepare()
            assertTrue(finalDb.isFile)
            assertFalse(blocked.exists())
            val manifest = ctx.assets.open("dictionary/manifest.json").bufferedReader().use { it.readText() }
            val reference = org.json.JSONObject(manifest).getJSONArray("dictionaries").getJSONObject(0)
            assertEquals(reference.getLong("databaseBytes"), finalDb.length())
            assertTrue(dictionary.lookup("ticket").any { it.gloss == "Vé." })
            assertTrue(dictionary.lookup("learn").isNotEmpty())
        } finally {
            backing.deleteRecursively()
        }
    }
    @Test fun dictionaryMatchesSubtitleTypographyWithoutChangingTheSavedTerm(){
        val d=Dictionary(ctx)
        val contraction=d.lookup("don't")
        val phrase=d.lookup("ice cream")
        assertTrue(contraction.isNotEmpty())
        assertTrue(phrase.isNotEmpty())
        val curved=d.lookup("don’t")
        val wrapped=d.lookup("ice\ncream")
        val spaced=d.lookup("ice\u00a0cream")
        android.util.Log.i("OLT-TEST","typography contraction=${curved==contraction} wrapped=${wrapped==phrase} nbsp=${spaced==phrase}")
        assertEquals(listOf(contraction,phrase,phrase),listOf(curved,wrapped,spaced))
        assertEquals(emptyList<Entry>(),d.lookup("i c e cream"))
    }
    @Test fun dictionaryPreservesCurlyOnlyArchiveEntries(){
        val d=Dictionary(ctx)
        val literal=d.lookup("dog’s dinner")
        assertTrue(literal.any { it.gloss=="Rối như tơ vò." })
        val wrapped=d.lookup("dog’s\ndinner")
        val straight=d.lookup("dog's dinner")
        val straightWrapped=d.lookup("dog's\u00a0dinner")
        android.util.Log.i("OLT-TEST","archiveCurly wrapped=${wrapped==literal} straight=${straight==literal} nbsp=${straightWrapped==literal}")
        assertEquals(listOf(literal,literal,literal),listOf(wrapped,straight,straightWrapped))
    }
    @Test fun thirtyRealLookups(){
        val d=Dictionary(ctx);assertTrue(d.lookup("learn").isNotEmpty())
        val words="apple water money hand head ear eye house car green red blue black book school word learn dog cat bird fish friend father mother sister brother morning time train ticket".split(" ")
        val samples=words.map { val start=System.nanoTime();assertTrue(it,d.lookup(it).isNotEmpty());(System.nanoTime()-start)/1000000.0 }.sorted()
        val p95=samples[28];android.util.Log.i("OLT-TEST","lookup n=30 p95Ms=$p95");assertTrue("p95=$p95",p95<=300)
    }
    @Test fun packsValidatedAndIndependent()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ctx,StudyDb::class.java).build();val d=db.dao();val repo=DownloadRepository(ctx,d);val v=Sample.read(ctx)
        val card=d.save(Card(source=v.id,title=v.title,start=0,end=3,sentence="I learn",lo=2,hi=7,gloss="học",createdDay=1))
        for(kind in listOf("audio","video")) {
            val old=repo.download(v,kind,true){}
            val p=repo.download(v,kind,true){}
            repo.remove(old);assertTrue(d.forId(v.id).contains(p))
            assertNotNull(repo.open(p).vi)
            val file=File(ctx.noBackupFilesDir,"packs/${p.directory}/$kind")
            assertTrue(file.delete());assertTrue(runCatching {repo.open(p)}.isFailure)
            repo.remove(p)
        }
        assertNotNull(d.card(card))
        assertTrue(runCatching {repo.download(v,"video",true){throw java.io.IOException("interrupted fixture stream")}}.isFailure)
        assertTrue(runCatching {repo.download(v.copy(en=null),"audio",true){}}.isFailure)
        assertTrue(runCatching {DownloadRepository(ctx,d){0L}.download(v,"audio",true){}}.isFailure)
        assertTrue(runCatching {repo.download(v,"video",true){ throw CancellationException("cancel") }}.isFailure)
        assertTrue(d.packs().first().isEmpty())
        assertFalse(File(ctx.noBackupFilesDir,"packs").listFiles().orEmpty().any {it.name.endsWith(".part")})
        db.close()
    }
}
