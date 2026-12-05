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
}
