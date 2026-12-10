package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

class AudioDownloadTest {
    @get:Rule val folder=TemporaryFolder()

    private fun mp4(declared:Int,payload:Int)=ByteArrayOutputStream().also { b ->
        DataOutputStream(b).run {
            writeInt(8);writeBytes("ftyp")
            writeInt(8+declared);writeBytes("mdat");write(ByteArray(payload) { (it*31+7).toByte() })
        }
    }.toByteArray()

    /** What one request gets: served normally, cut after [cut] bytes, or answered with [code]. */
    private data class Fault(val cut:Int?=null,val code:Int?=null)

    /**
     * Serves [data] like the stream server: 206 with Content-Range for a Range, 200 with the whole
     * file without one. [faults] apply to the requests in order; [star] hides the total size.
     */
    private class Server(val data:ByteArray,val faults:List<Fault> = emptyList(),val star:Boolean=false):RangeFetch {
        val asked=CopyOnWriteArrayList<Pair<Long,Long>>()
        override fun open(url:String,from:Long,last:Long):RangeBody {
            val fault=faults.getOrNull(asked.size)
            asked+=from to last
            fault?.code?.let { return RangeBody(it,null,ByteArrayInputStream(ByteArray(0))) {} }
            if(from>=data.size) return RangeBody(416,"bytes */${data.size}",ByteArrayInputStream(ByteArray(0))) {}
            val end=(if(last<0) data.size-1L else minOf(last,data.size-1L)).toInt()
            val sent=minOf(end-from.toInt()+1,fault?.cut ?: Int.MAX_VALUE)
            val stream=ByteArrayInputStream(data,from.toInt(),sent)
            return if(last<0 && from==0L) RangeBody(200,null,stream) {}
                else RangeBody(206,"bytes $from-$end/${if(star) "*" else data.size}",stream) {}
        }
    }

    private suspend fun fetch(server:RangeFetch,chunk:Long=16,retries:Int=AudioChunks.RETRIES,pauses:MutableList<Int> = ArrayList(),
        deadline:Long=AudioChunks.DEADLINE_MS,seen:MutableList<Float> = ArrayList()):ByteArray {
        val out=folder.newFile()
        downloadAudio(server,"https://example.invalid/a",out,{ true },{ seen+=it },chunk=chunk,retries=retries,deadline=deadline,pause={ pauses+=it })
        return out.readBytes()
    }

    @Test fun everyRequestAsksForABoundedRange() = runBlocking {
        val data=mp4(100,100)
        val server=Server(data)
        val seen=ArrayList<Float>()
        assertArrayEquals(data,fetch(server,chunk=32,seen=seen))
        assertEquals(listOf(0L to 31L,32L to 63L,64L to 95L,96L to 115L),server.asked)
        assertEquals(1f,seen.last())
    }

    @Test fun theRealChunkIsTenMebibytes() {
        assertEquals(10L*1024*1024,AudioChunks.SIZE)
        assertEquals(AudioChunks.SIZE-1,AudioChunks.last(0,null))
        assertEquals(99L,AudioChunks.last(0,100))
        assertEquals(listOf(1_000L,2_000L,4_000L,16_000L,16_000L),listOf(1,2,3,5,9).map(AudioChunks::backoff))
    }

    @Test fun anyMixOfCutsAndServerErrorsWithinTheBudgetEndsWithTheWholeFile() = runBlocking {
        var won=0; var lost=0
        checkAll(200,Arb.int(0..400),Arb.long(1L..64L),
            Arb.list(Arb.choice(Arb.int(-3..0),Arb.int(1..40)),0..30)) { payload,chunk,plan ->
            val data=mp4(payload,payload)
            // -3..-1 are server errors, 0 a connection cut before any byte, above zero a cut after that many bytes.
            val faults=plan.map { when { it<0 -> Fault(code=listOf(500,503,429)[-it-1]); else -> Fault(cut=it) } }
            val server=Server(data,faults)
            val pauses=ArrayList<Int>()
            val result=runCatching { fetch(server,chunk=chunk,retries=3,pauses=pauses) }
            // The run fails only after more than three attempts in a row that added nothing.
            var streak=0; var worst=0; var at=0L
            for((i,_) in server.asked.withIndex()) {
                val f=faults.getOrNull(i)
                val added=if(f?.code!=null) 0L else minOf(minOf(chunk,data.size-at),f?.cut?.toLong() ?: Long.MAX_VALUE)
                at+=added
                streak=if(added>0) 0 else streak+1
                worst=maxOf(worst,streak)
            }
            if(result.isSuccess) {
                assertArrayEquals(data,result.getOrThrow())
                assertTrue(worst<=3)
                won++
            } else {
                val e=result.exceptionOrNull() as AudioFetchFailure
                assertEquals(AudioFetchFailure.Kind.NETWORK,e.kind)
                assertEquals(4,streak)
                lost++
            }
            assertTrue(server.asked.all { (from,last) -> last>=from && last-from+1<=chunk })
            assertTrue(pauses.all { it in 1..3 })
        }
        // Both outcomes must come up, or the property says nothing about one of them.
        assertTrue("won=$won lost=$lost",won>0 && lost>0)
    }

    @Test fun aStreamThatEndsCleanlyButEarlyIsRejected() {
        val e=assertThrows(AudioFetchFailure::class.java) { runBlocking { fetch(Server(mp4(100,40))) } }
        assertEquals(AudioFetchFailure.Kind.INCOMPLETE,e.kind)
        assertEquals("Audio download ended early",e.message)
    }

    @Test fun aRefusedLinkIsNotAskedAgain() {
        for(code in listOf(403,404,410)) {
            val server=Server(mp4(10,10),listOf(Fault(code=code)))
            val e=assertThrows(AudioFetchFailure::class.java) { runBlocking { fetch(server) } }
            assertEquals(AudioFetchFailure.Kind.EXPIRED,e.kind)
            assertEquals(1,server.asked.size)
        }
    }

    @Test fun aConnectionThatNeverDeliversGivesUpAfterTheRetriesWithGrowingPauses() {
        val server=Server(mp4(10,10),List(10) { Fault(cut=0) })
        val pauses=ArrayList<Int>()
        val e=assertThrows(AudioFetchFailure::class.java) { runBlocking { fetch(server,retries=3,pauses=pauses) } }
        assertEquals(AudioFetchFailure.Kind.NETWORK,e.kind)
        assertEquals(4,server.asked.size)
        assertEquals(listOf(1,2,3),pauses)
    }

    @Test fun aThrownReadIsRetriedFromTheByteOnDisk() = runBlocking {
        val data=mp4(50,50)
        var calls=0
        val server=RangeFetch { _,from,last ->
            calls++
            val end=minOf(last,data.size-1L).toInt()
            val stream=object:InputStream() {
                var at=from.toInt()
                override fun read()=throw UnsupportedOperationException()
                override fun read(b:ByteArray,off:Int,len:Int):Int {
                    if(calls==1 && at>=5) throw IOException("connection reset")
                    if(at>end) return -1
                    b[off]=data[at++];return 1
                }
            }
            RangeBody(206,"bytes $from-$end/${data.size}",stream) {}
        }
        assertArrayEquals(data,fetch(server,chunk=1_000))
        assertEquals(2,calls)
    }

    @Test fun aServerWithoutRangesIsReadWholeOnlyFromTheStart() = runBlocking {
        val data=mp4(30,30)
        val whole=RangeFetch { _,_,_ -> RangeBody(200,null,ByteArrayInputStream(data)) {} }
        assertArrayEquals(data,fetch(whole,chunk=8))
        // The same answer after a cut would restart the file inside it.
        var first=true
        val late=RangeFetch { _,from,last ->
            if(first) { first=false; RangeBody(206,"bytes $from-$last/${data.size}",ByteArrayInputStream(data,0,(last+1).toInt())) {} }
            else RangeBody(200,null,ByteArrayInputStream(data)) {}
        }
        val e=assertThrows(AudioFetchFailure::class.java) { runBlocking { fetch(late,chunk=8) } }
        assertEquals(AudioFetchFailure.Kind.REFUSED,e.kind)
    }

    @Test fun aStreamOfUnknownSizeEndsAtTheShortRangeOrTheFirstUnsatisfiableOne() = runBlocking {
        val short=mp4(12,12) // 28 bytes: the second range comes back short
        val a=Server(short,star=true)
        assertArrayEquals(short,fetch(a,chunk=16))
        assertEquals(2,a.asked.size)
        val exact=mp4(16,16) // 32 bytes: two full ranges, then 416
        val b=Server(exact,star=true)
        assertArrayEquals(exact,fetch(b,chunk=16))
        assertEquals(3,b.asked.size)
    }

    @Test fun aRangeThatDoesNotStartWhereAskedIsRefused() {
        val data=mp4(40,40)
        val wrong=RangeFetch { _,_,last -> RangeBody(206,"bytes 0-$last/${data.size}",ByteArrayInputStream(data)) {} }
        val e=assertThrows(AudioFetchFailure::class.java) { runBlocking { fetch(wrong,chunk=16) } }
        assertEquals(AudioFetchFailure.Kind.REFUSED,e.kind)
    }

    @Test fun aStalledRangeIsClosedAtTheDeadlineAndContinued() = runBlocking {
        val data=mp4(60,60)
        val stalls=CopyOnWriteArrayList<Long>()
        val server=RangeFetch { _,from,last ->
            val end=minOf(last,data.size-1L).toInt()
            val closed=CountDownLatch(1)
            val stall=stalls.isEmpty()
            val stream=object:InputStream() {
                var at=from.toInt()
                override fun read()=throw UnsupportedOperationException()
                override fun read(b:ByteArray,off:Int,len:Int):Int {
                    if(stall && at>=10) { stalls+=from; closed.await(); throw IOException("closed") }
                    if(at>end) return -1
                    b[off]=data[at++];return 1
                }
            }
            RangeBody(206,"bytes $from-$end/${data.size}",stream) { closed.countDown() }
        }
        assertArrayEquals(data,fetch(server,chunk=1_000,deadline=200))
        assertEquals(listOf(0L),stalls)
    }

    @Test fun noRoomStopsTheDownloadWithoutRetrying() {
        val server=Server(mp4(10,10))
        val e=assertThrows(IOException::class.java) {
            runBlocking { downloadAudio(server,"https://example.invalid/a",folder.newFile(),{ false },{}) }
        }
        assertTrue(e.message!!.contains("space"))
        assertTrue(server.asked.isEmpty())
    }

    @Test fun contentRangeParsing() {
        assertEquals(ByteSpan(0,9,10),AudioChunks.parse("bytes 0-9/10"))
        assertEquals(ByteSpan(5,9,null),AudioChunks.parse("bytes 5-9/*"))
        for(bad in listOf(null,"","bytes 9-0/10","bytes 0-10/10","bytes */10","items 0-1/2","bytes 0-1/x"))
            assertNull(bad,AudioChunks.parse(bad))
        runBlocking {
            checkAll(Arb.long(0L..(1L shl 40)),Arb.long(0L..(1L shl 30)),Arb.long(1L..(1L shl 30))) { first,len,extra ->
                val span=ByteSpan(first,first+len,first+len+extra)
                assertEquals(span,AudioChunks.parse("bytes ${span.first}-${span.last}/${span.total}"))
            }
        }
    }

    @Test fun rangeHeaders() {
        assertNull(rangeHeader(0,RangeFetch.OPEN_END))
        assertEquals("bytes=7-",rangeHeader(7,RangeFetch.OPEN_END))
        assertEquals("bytes=0-9",rangeHeader(0,9))
        assertEquals("bytes=10-19",rangeHeader(10,19))
    }

    /** Through OkHttp against a local server: every request carries a bounded Range header. */
    @Test fun theHttpFetchSendsBoundedRangeHeaders() = runBlocking {
        val data=mp4(5_000,5_000)
        val headers=CopyOnWriteArrayList<String?>()
        ServerSocket(0).use { socket ->
            val server=thread(isDaemon=true) {
                while(!socket.isClosed) {
                    val client=try { socket.accept() } catch(e:IOException) { break }
                    client.use { c ->
                        val reader=c.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                        reader.readLine()
                        var range:String?=null
                        while(true) {
                            val line=reader.readLine() ?: break
                            if(line.isEmpty()) break
                            if(line.startsWith("Range:",true)) range=line.substringAfter(':').trim()
                        }
                        headers+=range
                        val m=Regex("bytes=(\\d+)-(\\d+)").matchEntire(range.orEmpty())
                        val o=c.getOutputStream()
                        if(m==null) {
                            o.write("HTTP/1.1 200 OK\r\nContent-Length: ${data.size}\r\nConnection: close\r\n\r\n".toByteArray()); o.write(data)
                        } else {
                            val from=m.groupValues[1].toInt(); val last=minOf(m.groupValues[2].toInt(),data.size-1)
                            o.write(("HTTP/1.1 206 Partial Content\r\nContent-Range: bytes $from-$last/${data.size}\r\n" +
                                "Content-Length: ${last-from+1}\r\nConnection: close\r\n\r\n").toByteArray())
                            o.write(data,from,last-from+1)
                        }
                        o.flush()
                    }
                }
            }
            val out=folder.newFile()
            downloadAudio(HttpRangeFetch,"http://127.0.0.1:${socket.localPort}/videoplayback",out,{ true },{},chunk=2_048)
            assertArrayEquals(data,out.readBytes())
            socket.close(); server.join(5_000)
        }
        assertEquals(listOf("bytes=0-2047","bytes=2048-4095","bytes=4096-5015"),headers)
    }
}
