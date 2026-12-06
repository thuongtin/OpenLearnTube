package org.openlearntube

import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WarmHistoryRaceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun desk()=ViewModelProvider(ui.activity)[Desk::class.java]

    @Test fun completedMediaWinsOverAnOlderHistoryCheckpoint() {
        ui.onNode(hasText("Học thử bài mẫu cục bộ") and hasClickAction()).performClick()
        ui.waitUntil(10_000) { ui.runOnIdle { Playback.running.value?.engine?.isPlaying==true } }
        val service=checkNotNull(Playback.running.value)
        val p=service.engine
        val duration=ui.runOnIdle {
            p.pause()
            p.duration.also { p.seekTo(it-500) }
        }
        val stale=duration-500
        val room=ui.runOnIdle { desk().dao }
        fun saved()=runBlocking { room.lesson(Sample.id)?.position }
        ui.waitUntil(10_000) { saved()==stale }
        val hold=CoroutineScope(Dispatchers.Main.immediate+SupervisorJob())
        val ended=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        val opened=CompletableDeferred<Long>()
        var original:androidx.media3.common.MediaItem?=null
        val listener=object:Player.Listener {
            override fun onMediaItemTransition(mediaItem:androidx.media3.common.MediaItem?,reason:Int) {
                if (mediaItem!=null && mediaItem!==original) opened.complete(p.currentPosition)
            }
        }
        try {
            // Prevent the periodic write, not Media3 progression or the real open action.
            hold.launch {
                service.withCheckpointBarrier {
                    p.play()
                    while (p.playbackState!=Player.STATE_ENDED) delay(10)
                    ended.complete(Unit)
                    release.await()
                }
            }
            runBlocking { withTimeout(10_000) { ended.await() } }
            assertEquals(stale,saved())
            ui.runOnIdle {
                original=p.currentMediaItem
                p.addListener(listener)
            }
            ui.onNode(hasText("Hôm nay") and hasClickAction()).performClick()
            ui.onNode(hasText("Tiếp tục:",substring=true) and hasClickAction()).performClick()
            ui.waitUntil(10_000) { ui.runOnIdle { desk().busy } }
            // Give the open coroutine time to queue behind the checkpoint lock.
            runBlocking { delay(350) }
            assertEquals(stale,saved())
            assertTrue(ui.runOnIdle { p.currentMediaItem===original && p.playbackState==Player.STATE_ENDED })
            release.complete(Unit)
            val first=runBlocking { withTimeout(10_000) { opened.await() } }
            Log.i("OLT-WarmEnd","durationMs=$duration staleMs=$stale newItemInitialPositionMs=$first")
            assertEquals("An already completed video must replay from the start",0L,first)
            ui.waitUntil(10_000) { ui.runOnIdle { p.isPlaying && p.currentPosition in 0..1500 } }
        } finally {
            release.complete(Unit)
            hold.cancel()
            ui.runOnIdle { p.removeListener(listener); p.pause() }
        }
    }
}
