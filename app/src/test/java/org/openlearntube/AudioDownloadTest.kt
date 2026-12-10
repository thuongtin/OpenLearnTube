package org.openlearntube

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException

class AudioDownloadTest {
    @get:Rule val folder=TemporaryFolder()

    private fun mp4(declared:Int,payload:Int)=ByteArrayOutputStream().also { b ->
        DataOutputStream(b).run {
            writeInt(8);writeBytes("ftyp")
            writeInt(8+declared);writeBytes("mdat");write(ByteArray(payload) { 7 })
        }
    }.toByteArray()

    private fun serve(data:ByteArray,code:Int=200)=RangeFetch { _,_ -> RangeBody(code,null,ByteArrayInputStream(data)) {} }

    @Test fun aCompleteStreamIsKept() = runBlocking {
        val data=mp4(100,100)
        val out=folder.newFile()
        val seen=ArrayList<Float>()
        downloadAudio(serve(data),"https://example.invalid/a",out,{ true }) { seen+=it }
        assertArrayEquals(data,out.readBytes())
        assertEquals(1f,seen.last())
    }

    @Test fun aStreamThatEndsCleanlyButEarlyIsRejected() {
        val out=folder.newFile()
        val e=assertThrows(IOException::class.java) {
            runBlocking { downloadAudio(serve(mp4(100,40)),"https://example.invalid/a",out,{ true }) {} }
        }
        assertEquals("Audio download ended early",e.message)
    }

    @Test fun anythingButAFullResponseIsRejected() {
        val out=folder.newFile()
        assertThrows(IOException::class.java) {
            runBlocking { downloadAudio(serve(mp4(10,10),206),"https://example.invalid/a",out,{ true }) {} }
        }
    }
}
