package org.openlearntube

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.*
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalRestoreTest {
    private fun doc(pack:Int=0, orphan:Boolean=false, duplicate:Boolean=false):ByteArray {
        val b=ByteArrayOutputStream()
        DataOutputStream(b).use { out ->
            fun text(s:String){val x=s.toByteArray();out.writeInt(x.size);out.write(x)}
            out.writeInt(if(duplicate)2 else 1)
            repeat(if(duplicate)2 else 1){text("sample-local");text("Fixture")}
            out.writeInt(0);out.writeInt(0);out.writeInt(if(orphan)1 else 0)
            if(orphan){text("sample-local");text("en");out.writeLong(0);out.writeLong(0);out.writeLong(1000);text("Line")}
            repeat(3){out.writeInt(0)};out.writeInt(pack)
        }
        val body=b.toByteArray()
        return byteArrayOf(79,76,84,82,1,2)+MessageDigest.getInstance("SHA-256").digest(body)+body
    }
    @Test fun converterOutputWithCardsAndReviews() {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
        try {
            val input=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.assets.open("restore-golden.bin")
            val result=input.use { LocalRestore.import(db,it) }
            assertEquals(listOf(1,1,1,1,1,1,1,0),result.counts)
            assertEquals("3528d998bed36a6da15d3c4282b12178cdb364a817cf027529825159725bee33",result.digest)
            assertEquals(result,LocalRestore.inspect(db))
        } finally { db.close() }
    }
    @Test fun rollBackAndRefuseOverwrite(){
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
        try {
            val empty=LocalRestore.inspect(db)
            for(invalid in listOf(doc(pack=1),doc(orphan=true),doc(duplicate=true),doc().apply{this[6]=this[6].inc()},doc().apply{this[5]=3})){
                assertTrue(runCatching { LocalRestore.import(db,invalid.inputStream()) }.isFailure)
                assertEquals(empty,LocalRestore.inspect(db))
            }
            val good=LocalRestore.import(db,doc().inputStream())
            assertEquals(listOf(1,0,0,0,0,0,0,0),good.counts)
            assertEquals(good,LocalRestore.inspect(db))
            assertTrue(runCatching { LocalRestore.import(db,doc().inputStream()) }.exceptionOrNull() is LocalRestore.Occupied)
            assertEquals(good,LocalRestore.inspect(db))
        } finally {db.close()}
    }
    @Test fun inspectWithDownloadedPacksKeepsTheDocumentDigest(){
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
        try {
            val good=LocalRestore.import(db,doc().inputStream())
            db.openHelper.writableDatabase.execSQL("INSERT INTO OfflinePack (source,kind,directory,title) VALUES ('sample-local','audio','d','Fixture')")
            val seen=LocalRestore.inspect(db)
            assertEquals(good.digest,seen.digest)
            assertEquals(good.counts.dropLast(1)+1,seen.counts)
            assertTrue(seen.display().contains("không tính vào SHA-256"))
            assertFalse(good.display().contains("không tính vào SHA-256"))
            assertTrue(runCatching { LocalRestore.import(db,doc().inputStream()) }.exceptionOrNull() is LocalRestore.Occupied)
        } finally {db.close()}
    }
}
