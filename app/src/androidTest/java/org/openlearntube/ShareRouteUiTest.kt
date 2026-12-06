package org.openlearntube

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ShareRouteUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun invalidShareDoesNotKeepPreviousOnlinePrompt() {
        val original="UF8uR6Z6KLc"
        val invalid="https://example.invalid/watch"
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        val previous=ui.runOnIdle { Playback.running.value?.source }
        // The source-foundation operation used by a card's open-source button. The
        // explicit-consent path shows the real dialog without calling the resolver.
        ui.runOnIdle { desk.open(original,at=3200,consent=false) }
        ui.waitUntil(10_000) { ui.runOnIdle { !desk.busy && desk.resumeAsk==ResumeRequest(original,3200L) } }
        ui.onNodeWithText("Mở nguồn trực tuyến?").assertIsDisplayed()
        deliverShare(invalid)
        ui.waitUntil(10_000) {
            ui.runOnIdle { desk.query==invalid && desk.message=="Liên kết chia sẻ không phải video YouTube." }
        }
        ui.onNodeWithText("Mở nguồn trực tuyến?").assertDoesNotExist()
        ui.onNodeWithText("Liên kết chia sẻ không phải video YouTube.").assertIsDisplayed()
        ui.runOnIdle {
            assertNull(desk.resumeAsk)
            assertNull(desk.retry)
            assertSame(previous,Playback.running.value?.source)
            assertFalse(desk.busy)
        }
    }

    @Test fun invalidShareClosesLookupAndKeepsThePlaybackSession() {
        val invalid="https://example.invalid/watch"
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        ui.onNodeWithText("Học thử bài mẫu cục bộ").performScrollTo().performClick()
        ui.waitUntil(15_000) { ui.runOnIdle {
            val playback=Playback.running.value
            playback?.source?.id==Sample.id && playback.engine.isPlaying
        } }
        val playback=ui.runOnIdle { requireNotNull(Playback.running.value) }
        val sample=ui.runOnIdle { requireNotNull(playback.source) }
        try {
            ui.runOnIdle {
                desk.pick(requireNotNull(sample.en).lines.first(),0)
                assertNotNull(desk.selection)
                assertFalse(playback.engine.playWhenReady)
            }
            ui.onNodeWithText("Đóng bảng tra").assertExists()
            deliverShare(invalid)
            ui.waitUntil(10_000) { ui.runOnIdle { desk.query==invalid && desk.selection==null } }
            ui.onNodeWithText("Đóng bảng tra").assertDoesNotExist()
            ui.runOnIdle {
                assertSame(sample,playback.source)
                assertTrue(playback.engine.playWhenReady)
            }
        } finally {
            ui.runOnIdle { if(Playback.running.value===playback)playback.engine.pause() }
        }
    }

    private fun deliverShare(invalid:String) {
        ui.runOnIdle {
            val activity=ui.activity
            activity.startActivity(Intent(Intent.ACTION_SEND).setClass(activity,MainActivity::class.java)
                .setType("text/plain").putExtra(Intent.EXTRA_TEXT,invalid))
        }
    }
}
