package org.openlearntube

import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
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

    @Test fun mixedShareOpensLocalPackForFirstSupportedVideoLink() {
        val id = "OLTFixture1"
        assertSharePlaysLocalPack(id,"Article: https://example.invalid/story\nVideo: https://youtu.be/$id")
    }

    @Test fun wrappedShareOpensLocalPack() {
        val id = "OLTFixture2"
        assertSharePlaysLocalPack(id,"Article: https://example.invalid/story\nVideo: (https://youtu.be/$id).")
    }

    @Test fun singleQuotedShareOpensLocalPack() {
        val id = "OLTFixture3"
        assertSharePlaysLocalPack(id,"Watch: 'https://youtu.be/$id'.")
    }

    private fun assertSharePlaysLocalPack(id:String,shared:String) {
        assumeTrue(Build.HARDWARE in setOf("ranchu","goldfish"))
        val desk = ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        val context = ui.activity.applicationContext
        val sample = Sample.read(context).copy(id=id)
        val db = StudyDb.get(context)
        val pack = runBlocking(Dispatchers.IO) {
            check(db.dao().lesson(id)==null && db.dao().forId(id).isEmpty())
            desk.downloads.download(sample,"audio",false) {}
        }
        try {
            deliverShare(shared)
            ui.waitUntil(15_000) {
                ui.runOnIdle {
                    val player = Playback.running.value
                    desk.query==shared && (desk.message.isNotEmpty() ||
                        (player?.source?.id==id &&
                            player.source?.audio?.startsWith("file:")==true && player.engine.isPlaying))
                }
            }
            ui.runOnIdle {
                assertEquals("Unexpected source message for a local pack", "", desk.message)
                assertEquals("watch",desk.page)
            }
        } finally {
            ui.runOnIdle {
                Playback.running.value?.takeIf { it.source?.id==id }?.engine?.pause()
            }
            runBlocking(Dispatchers.IO) {
                desk.downloads.remove(pack)
                db.runInTransaction {
                    val sql = db.openHelper.writableDatabase
                    sql.execSQL("DELETE FROM Cue WHERE source=?", arrayOf(id))
                    sql.execSQL("DELETE FROM CaptionTrack WHERE source=?", arrayOf(id))
                    sql.execSQL("DELETE FROM Lesson WHERE id=?", arrayOf(id))
                }
            }
        }
    }

    private fun deliverShare(text:String) {
        ui.runOnIdle {
            val activity=ui.activity
            activity.startActivity(Intent(Intent.ACTION_SEND).setClass(activity,MainActivity::class.java)
                .setType("text/plain").putExtra(Intent.EXTRA_TEXT,text))
        }
    }
}
