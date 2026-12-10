package org.openlearntube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Upload images come from the source once, then from disk, and never in a flood. */
class ThumbnailStoreTest {
    private val dir=Files.createTempDirectory("thumbs").toFile()
    private val calls=ConcurrentHashMap<String,AtomicInteger>()
    private val running=AtomicInteger()
    private val peak=AtomicInteger()
    private var online=true
    private fun image(id:String)=id.toByteArray()+ByteArray(100) { it.toByte() }
    private fun store(parallel:Int=3,keep:Int=300,answer:(String)->ByteArray?={ image(it) })=
        ThumbnailStore(dir,{ id ->
            calls.getOrPut(id) { AtomicInteger() }.incrementAndGet()
            peak.accumulateAndGet(running.incrementAndGet(),::maxOf)
            try { Thread.sleep(20); answer(id) } finally { running.decrementAndGet() }
        },{ online },parallel,keep,Dispatchers.IO)
    private fun id(n:Int)="vid%08d".format(n)
    private fun fetched(id:String)=calls[id]?.get() ?: 0

    @After fun clean() { dir.deleteRecursively() }

    @Test fun anImageIsFetchedOnceThenReadFromDisk() = runBlocking {
        val first=store()
        assertArrayEquals(image(id(1)),first.bytes(id(1)))
        assertArrayEquals(image(id(1)),first.bytes(id(1)))
        // A new process finds it on disk.
        assertArrayEquals(image(id(1)),store().bytes(id(1)))
        assertEquals(1,fetched(id(1)))
    }

    @Test fun rowsAskingAtOnceShareOneFetch() = runBlocking {
        val s=store()
        val got=(1..8).map { async(Dispatchers.IO) { s.bytes(id(1)) } }.awaitAll()
        assertTrue(got.all { it.contentEquals(image(id(1))) })
        assertEquals(1,fetched(id(1)))
    }

    @Test fun onlyAFewFetchesRunAtOnce() = runBlocking {
        val s=store(parallel=3)
        (1..20).map { async(Dispatchers.IO) { s.bytes(id(it)) } }.awaitAll()
        assertTrue("peak ${peak.get()}",peak.get() in 1..3)
        assertEquals(20,calls.size)
    }

    @Test fun nothingIsFetchedOfflineOrForAnInvalidId() = runBlocking {
        online=false
        val s=store()
        assertNull(s.bytes(id(1)))
        assertNull(s.bytes("../../etc/x"))
        assertTrue(calls.isEmpty())
        // Back online, the image is fetched: being offline is no failure of the source.
        online=true
        assertArrayEquals(image(id(1)),s.bytes(id(1)))
    }

    @Test fun aMissingOrOversizedImageIsNotAskedForAgain() = runBlocking {
        val s=store { if(it==id(1)) null else ByteArray(ThumbnailStore.MAX_BYTES+1) }
        assertNull(s.bytes(id(1))); assertNull(s.bytes(id(1)))
        assertNull(s.bytes(id(2))); assertNull(s.bytes(id(2)))
        assertEquals(1,fetched(id(1))); assertEquals(1,fetched(id(2)))
        assertTrue(dir.listFiles().orEmpty().none { it.name.endsWith(".jpg") })
    }

    @Test fun theDiskKeepsTheMostRecentImages() = runBlocking {
        val s=store(keep=5)
        for(n in 1..9) { s.bytes(id(n)); Thread.sleep(15) }
        val kept=dir.listFiles().orEmpty().filter { it.name.endsWith(".jpg") }.map { it.name.removeSuffix(".jpg") }.toSet()
        assertEquals((5..9).map(::id).toSet(),kept)
    }
}
