package org.openlearntube

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class TranscriptPlayerThreadTest {
    @Test fun offMainSamplingReadsTheCueOnThePlayersLooper() = runBlocking {
        val main = Looper.getMainLooper()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val lines = listOf(Line(0, 3_000, "first"), Line(3_000, 6_000, "second"))
        val player = withContext(Dispatchers.Main.immediate) {
            ExoPlayer.Builder(context).setLooper(main).build().apply {
                setMediaItem(MediaItem.fromUri("asset:///sample/audio.m4a"), 3_100)
            }
        }
        try {
            withContext(Dispatchers.Default) {
                assertNotSame(main.thread, Thread.currentThread())
                assertEquals(lines[1], player.activeTranscriptLine(lines))
            }
        } finally {
            withContext(Dispatchers.Main.immediate) { player.release() }
        }
    }
}
