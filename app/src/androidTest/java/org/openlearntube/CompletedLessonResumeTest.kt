package org.openlearntube

import android.os.Process
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CompletedLessonResumeTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ctx get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val phase get()=InstrumentationRegistry.getArguments().getString("completedResume") ?: "warm"
    private fun lesson()=runBlocking { StudyDb.get(ctx).dao().lesson(Sample.id) }
    private fun desk()=ViewModelProvider(ui.activity)[Desk::class.java]
    private fun player()=Playback.running.value?.engine
    private fun home()=ui.onNode(hasText("Hôm nay") and hasClickAction()).performClick()

    private fun finishLesson():Long {
        ui.onNode(hasText("Học thử bài mẫu cục bộ") and hasClickAction()).performClick()
        ui.waitUntil(10_000){ui.runOnIdle { player()?.let { it.isPlaying && it.duration>0 }==true }}
        val duration=ui.runOnIdle { checkNotNull(player()).let { p ->
            p.duration.also { p.seekTo(it-150) }
        } }
        ui.waitUntil(10_000){ui.runOnIdle { player()?.playbackState==Player.STATE_ENDED }}
        ui.waitUntil(10_000){ (lesson()?.position ?: -1L)>=duration }
        Log.i("OLT-EndResume","phase=$phase pid=${Process.myPid()} completedMs=$duration savedMs=${lesson()?.position}")
        return duration
    }

    private fun saveMidLesson() {
        ui.onNode(hasText("Học thử bài mẫu cục bộ") and hasClickAction()).performClick()
        ui.waitUntil(10_000){ui.runOnIdle { player()?.isPlaying==true }}
        ui.runOnIdle { checkNotNull(player()).run { pause(); seekTo(3200) } }
        ui.waitUntil(10_000){ lesson()?.position==3200L }
        Log.i("OLT-EndResume","phase=seedMid pid=${Process.myPid()} savedMs=3200")
    }

    @Test fun completedHistoryReplaysButExplicitSeekDoesNot() {
        when(phase) {
            "seed" -> { finishLesson(); return }
            "warm" -> { finishLesson(); home() }
            "seedMid" -> { saveMidLesson(); return }
            "cold","coldMid" -> assertNull("Expected a cold opening without an active source",Playback.activeSource.value)
            else -> error("Unknown completedResume phase")
        }
        val saved=checkNotNull(lesson())
        if(phase=="coldMid") assertEquals(3200L,saved.position) else assertTrue(saved.position>8000)
        val previous=ui.runOnIdle { player()?.currentMediaItem }
        ui.onNode(hasText("Tiếp tục:",substring=true) and hasClickAction()).performClick()
        ui.waitUntil(10_000){ui.runOnIdle {
            val p=player()
            !desk().busy && p?.currentMediaItem!=null && p.currentMediaItem!==previous &&
                (p.isPlaying || p.playbackState==Player.STATE_ENDED)
        }}
        val observed=ui.runOnIdle { checkNotNull(player()).let { p ->
            Triple(p.isPlaying,p.currentPosition,p.duration).also { p.pause() }
        }}
        Log.i("OLT-EndResume","phase=$phase pid=${Process.myPid()} savedMs=${saved.position} playing=${observed.first} positionMs=${observed.second} durationMs=${observed.third}")
        if(phase=="coldMid") {
            assertTrue("Continuing an unfinished lesson must keep its saved position: $observed",
                observed.first && observed.second in 3200L..4200L)
            return
        }
        assertTrue("Continuing a completed lesson should actually replay, not stop at its end: $observed",
            observed.first && observed.second in 0L..1500L)
        ui.waitUntil(10_000){ (lesson()?.position ?: Long.MAX_VALUE)<1500 }

        // An explicit position belongs to the caller, not the history fallback.
        ui.runOnIdle { desk().open(Sample.id,at=saved.position,fresh=true) }
        ui.waitUntil(10_000){ui.runOnIdle {
            val p=player()
            !desk().busy && p?.playbackState==Player.STATE_ENDED && p.currentPosition>=observed.third-100
        }}
        val explicitPosition=ui.runOnIdle { checkNotNull(player()).currentPosition }
        Log.i("OLT-EndResume","phase=$phase explicitEndPreserved=true positionMs=$explicitPosition")
    }
}
