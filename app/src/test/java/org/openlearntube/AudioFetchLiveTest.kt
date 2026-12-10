package org.openlearntube

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Against the real stream server (OLT_LIVE=1): the audio of a one-minute and a four-minute video
 * arrives whole and far faster than playback. A whole-file GET took 30 s and 127 s for these two.
 * Prints sizes and times only; the signed stream URL is never printed.
 */
class AudioFetchLiveTest {
    @get:Rule val folder=TemporaryFolder()

    @Test fun captionAudioArrivesWholeAndFast() = runBlocking {
        assumeTrue(System.getenv("OLT_LIVE")=="1")
        for(id in listOf("9jN_ew1_5OI","DWHIH81ySaE")) {
            val v=YoutubeSource.resolve(id)
            val url=checkNotNull(v.audio) { "$id has no audio stream" }
            val out=folder.newFile()
            val started=System.nanoTime()
            downloadAudio(HttpRangeFetch,url,out,{ true },{})
            val ms=(System.nanoTime()-started)/1_000_000
            println("LIVE $id: ${out.length()} bytes in $ms ms")
            v.audioBytes?.let { assertEquals(it,out.length()) }
            assertTrue("$id took $ms ms",ms<20_000)
        }
    }
}
