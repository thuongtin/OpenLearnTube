package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.byteArray
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch

class ModelStoreTest {
    private val dirs=ArrayList<File>()
    @After fun clean() { dirs.forEach { it.deleteRecursively() } }
    private fun tempDir()=Files.createTempDirectory("models").toFile().also { dirs+=it }

    private fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun model(data:ByteArray,name:String="m.gguf")=AsrModel(name,data.size.toLong(),sha(data),"r1")

    /** Serves [data]; [cut] ends the body early, [ignoreRange] answers every request with the whole file. */
    private class Source(val data:ByteArray,var cut:Int?=null,var ignoreRange:Boolean=false,var range:((Long)->String)?=null):RangeFetch {
        val asked=ArrayList<Long>()
        override fun open(url:String,from:Long,last:Long):RangeBody {
            asked+=from
            val start=if(ignoreRange) 0 else from.toInt()
            val end=minOf(data.size,cut?.let { start+it } ?: data.size)
            val stream=ByteArrayInputStream(data,start,end-start)
            return if(from>0 && !ignoreRange)
                RangeBody(206,range?.invoke(from) ?: ModelStore.contentRange(from,data.size.toLong()),stream) {}
            else RangeBody(200,null,stream) {}
        }
    }

    @Test fun aFreshDownloadIsVerifiedAndInstalled() = runBlocking<Unit> {
        val data=ByteArray(300_000) { (it*31).toByte() }
        val m=model(data)
        val store=ModelStore(tempDir(),Source(data))
        store.download(m)
        assertTrue(store.ready(m))
        assertArrayEquals(data,store.file(m).readBytes())
        assertEquals(0L,store.partial(m))
    }

    @Test fun anInterruptedDownloadResumesFromWhereItStopped() = runBlocking<Unit> {
        checkAll(20,Arb.byteArray(Arb.int(1..120_000),Arb.byte()),
            Arb.list(Arb.int(1..60_000),0..5)) { data,cuts ->
            val m=model(data)
            val source=Source(data)
            val store=ModelStore(tempDir(),source)
            var attempts=0
            for(cut in cuts+listOf(Int.MAX_VALUE)) {
                source.cut=cut.takeIf { it!=Int.MAX_VALUE }
                val before=store.partial(m)
                attempts++
                try { store.download(m);break }
                catch(e:ModelFailure) {
                    assertFalse(store.ready(m))
                    assertTrue(store.partial(m)>before || store.partial(m)==data.size.toLong())
                }
            }
            assertTrue(store.ready(m))
            assertArrayEquals(data,store.file(m).readBytes())
            // Every retry asked for exactly the bytes it did not have yet.
            assertEquals(attempts,source.asked.size)
            assertTrue(source.asked.zipWithNext().all { (a,b) -> b>a })
        }
    }

    @Test fun aServerThatIgnoresRangeRestartsTheFile() = runBlocking<Unit> {
        val data=ByteArray(50_000) { it.toByte() }
        val m=model(data)
        val source=Source(data,cut=20_000)
        val store=ModelStore(tempDir(),source)
        runCatching { store.download(m) }
        assertEquals(20_000L,store.partial(m))
        source.cut=null; source.ignoreRange=true
        store.download(m)
        assertArrayEquals(data,store.file(m).readBytes())
    }

    @Test fun aRangeForOtherBytesIsRejectedAndThePartKept() = runBlocking<Unit> {
        val data=ByteArray(50_000) { it.toByte() }
        val m=model(data)
        val source=Source(data,cut=10_000)
        val store=ModelStore(tempDir(),source)
        runCatching { store.download(m) }
        source.cut=null; source.range={ "bytes 0-49999/50000" }
        try { store.download(m);fail() } catch(e:ModelFailure) {}
        assertEquals(10_000L,store.partial(m))
        assertFalse(store.ready(m))
    }

    @Test fun aChecksumMismatchDiscardsTheDownload() = runBlocking<Unit> {
        val data=ByteArray(40_000) { it.toByte() }
        val m=model(data).copy(sha256="0".repeat(64))
        val store=ModelStore(tempDir(),Source(data))
        try { store.download(m);fail() } catch(e:ModelFailure) {}
        assertFalse(store.ready(m))
        assertEquals(0L,store.partial(m))
        assertNull(store.installed())
    }

    @Test fun aDiskWithoutRoomFailsBeforeAnyRequest() = runBlocking<Unit> {
        val data=ByteArray(1_000)
        val source=Source(data)
        val store=ModelStore(tempDir(),source) { ModelStore.SPACE_MARGIN }
        try { store.download(model(data));fail() } catch(e:ModelFailure) {}
        assertTrue(source.asked.isEmpty())
    }

    @Test fun cancellingEndsABlockedReadAndKeepsThePart() = runBlocking<Unit> {
        val data=ByteArray(80_000) { it.toByte() }
        val m=model(data)
        val reading=CountDownLatch(1)
        val closed=CountDownLatch(1)
        val fetch=RangeFetch { _,_,_ ->
            val stream=object:InputStream() {
                var sent=0
                override fun read():Int=throw UnsupportedOperationException()
                override fun read(b:ByteArray,off:Int,len:Int):Int {
                    if(sent==0) { sent=minOf(len,1_000);return sent }
                    reading.countDown()
                    closed.await()
                    throw IOException("socket closed")
                }
            }
            RangeBody(200,null,stream) { closed.countDown() }
        }
        val store=ModelStore(tempDir(),fetch)
        val job=async(Dispatchers.IO) { store.download(m) }
        reading.await()
        job.cancel()
        withTimeout(5_000) {
            try { job.await();fail() } catch(e:CancellationException) {}
        }
        assertTrue(store.partial(m)>0)
        assertFalse(store.ready(m))
    }

    @Test fun cancellingStopsAFetchThatHasNotAnsweredYet() = runBlocking<Unit> {
        val data=ByteArray(1_000)
        val m=model(data)
        val waiting=CountDownLatch(1)
        val fetch=RangeFetch { _,_,_ -> waiting.countDown();CountDownLatch(1).await();error("never answers") }
        val store=ModelStore(tempDir(),fetch)
        val job=async(Dispatchers.IO) { store.download(m) }
        waiting.await()
        job.cancel()
        withTimeout(5_000) {
            try { job.await();fail() } catch(e:CancellationException) {}
        }
        assertFalse(store.ready(m))
    }

    @Test fun cancellingAnHttpRequestWaitingForHeadersClosesItsConnection() = runBlocking<Unit> {
        ServerSocket(0,1,InetAddress.getLoopbackAddress()).use { server ->
            val accepted=async(Dispatchers.IO) { server.accept() }
            val job=async(Dispatchers.IO) { HttpRangeFetch.request("http://127.0.0.1:${server.localPort}/m.gguf",0) }
            // The server reads the request and never answers it, well inside the 30 s read timeout.
            val peer=withTimeout(5_000) { accepted.await() }
            peer.use {
                it.soTimeout=5_000
                val head=it.getInputStream().bufferedReader()
                @Suppress("ControlFlowWithEmptyBody")
                while(head.readLine().orEmpty().isNotEmpty()) {}
                job.cancel()
                withTimeout(5_000) {
                    try { job.await();fail() } catch(e:CancellationException) {}
                }
                // The client closed its end: the next read sees the end of the stream.
                assertEquals(-1,it.getInputStream().read())
            }
        }
    }

    @Test fun installingOneModelRemovesTheOther() = runBlocking<Unit> {
        val a=ByteArray(2_000) { 1 }
        val b=ByteArray(3_000) { 2 }
        val dir=tempDir()
        // The store only knows the pinned models, so stand them in with the same file names.
        val first=model(a,AsrModel.Q8.file)
        val second=model(b,AsrModel.Q4K.file)
        ModelStore(dir,Source(a)).download(first)
        val store=ModelStore(dir,Source(b))
        store.download(second)
        assertTrue(store.ready(second))
        assertFalse(store.file(first).exists())
        assertEquals(3_000L+second.sha256.length,store.bytesOnDisk())
        store.delete()
        assertEquals(0L,store.bytesOnDisk())
        assertFalse(store.ready(second))
    }

    @Test fun smallPhonesGetTheSmallerModel() {
        val gib=1024L*1024*1024
        assertEquals(AsrModel.Q4K,AsrModel.forDevice(3_700_000_000))
        assertEquals(AsrModel.Q8,AsrModel.forDevice(5_400_000_000))
        assertEquals(AsrModel.Q8,AsrModel.forDevice(12*gib))
        assertEquals(AsrModel.Q8,AsrModel.forDevice(0))
        assertTrue(AsrModel.Q8.url.endsWith("/resolve/${AsrModel.REVISION}/cohere-transcribe-2-nano-q8_0.gguf"))
        assertEquals(504_498_240L,AsrModel.Q8.bytes)
        assertEquals(283_641_920L,AsrModel.Q4K.bytes)
    }
}
