package org.openlearntube

import android.net.ConnectivityManager
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Offline AVD with the real Media3 player, Room, optional-track pipeline and Compose UI. */
class SavedCaptionUiTest {
    companion object {
        @JvmStatic @org.junit.BeforeClass fun isolatedLabOnly() {
            assumeTrue(InstrumentationRegistry.getArguments().getString("savedCaptions") == "1")
            check(android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        }
    }
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val ctx get() = ui.activity.applicationContext
    private val dao get() = StudyDb.get(ctx).dao()
    private fun present(text: String) = ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun tap(text: String, scroll: Boolean = false, touch: Boolean = false) {
        val match = hasText(text) and hasClickAction()
        ui.waitUntil(15_000) { ui.onAllNodes(match).fetchSemanticsNodes().size == 1 }
        val button = ui.onNode(match)
        if (scroll) button.performScrollTo()
        button.assertIsDisplayed().assertIsEnabled()
        if (touch) button.performTouchInput { click() } else button.performClick()
    }

    @Test fun readsOnlyMatchingSavedTracksWhenCaptionRequestIsRateLimited() {
        assertEquals(1, Settings.Global.getInt(ctx.contentResolver, "airplane_mode_on"))
        assertNull(ctx.getSystemService(ConnectivityManager::class.java).activeNetwork)
        val savedId = "capt_saved1"
        val missId = "capt_miss01"
        val plainId = "capt_fail01"
        val source = Sample.read(ctx)
        val en = checkNotNull(source.en)
        val vi = checkNotNull(source.vi)
        runBlocking {
            assertTrue(dao.cards().first().isEmpty())
            dao.transcript(savedId, en)
            dao.transcript(savedId, vi)
            // Exact-ID EN exists for the miss case but does not match advertised origin.
            dao.transcript(missId, en.copy(auto = true))
            dao.transcript(plainId, en)
        }
        val calls = CopyOnWriteArrayList<String>()
        lateinit var desk: Desk
        ui.runOnUiThread {
            desk = Desk(ui.activity.application, loadCaptions = { video ->
                loadOptionalCaptions(video) { ref ->
                    calls.add("${video.id}:${ref.language}")
                    if (video.id == plainId) throw IOException("Fixture: missing optional track")
                    throw SourceDenied(429)
                }
            }) { dict, term -> withContext(Dispatchers.IO) { dict.lookup(term) } }
            ui.activity.setContent { App(desk) }
        }
        lateinit var oldItem: MediaItem
        fun load(id: String) {
            ui.waitUntil(15_000) { ui.runOnIdle { Playback.running.value != null } }
            ui.runOnIdle {
                val player = checkNotNull(Playback.running.value)
                val refs = listOf(CaptionRef("en", en.auto, true, ""), CaptionRef("vi", vi.auto, true, ""))
                player.open(source.copy(id = id, en = null, vi = null, pendingCaptions = refs), 3300)
                player.engine.pause()
                oldItem = checkNotNull(player.engine.currentMediaItem)
                desk.watch()
            }
            ui.waitUntil(15_000) { ui.runOnIdle {
                val player = checkNotNull(Playback.running.value)
                desk.video?.id == id &&
                    player.engine.playbackState == Player.STATE_READY
            } }
            if (present("Bật chế độ Học")) tap("Bật chế độ Học")
            ui.waitUntil(15_000) { ui.runOnIdle {
                val player = checkNotNull(Playback.running.value)
                desk.video?.id == id && desk.video?.pendingCaptions?.isEmpty() == true &&
                    player.engine.currentMediaItem === oldItem && player.engine.currentPosition == 3300L &&
                    !player.engine.playWhenReady
            } }
        }
        try {
            load(savedId)
            val used = ui.runOnIdle { desk.video?.en == en && desk.video?.vi == vi }
            Log.i("OLT-SavedCaption", "sameSourceSaved=$used optionalReads=${calls.size} sameMedia=true position=3300 paused=true")
            assertTrue("Existing EN and VI from the same ID and origin should be reused after 429", used)
            ui.onNodeWithText("Lời EN đã lưu trên máy (nguồn giới hạn HTTP 429).").assertExists()
            ui.onNodeWithText("Lời VI đã lưu trên máy (nguồn giới hạn HTTP 429).").assertExists()
            waitForNode("ticket")
            ui.onNodeWithText("Tải video có tiếng", substring = true).assertDoesNotExist()
            try {
                tap("ticket", scroll = true, touch = true)
                ui.waitUntil(15_000) { ui.runOnIdle { desk.selection?.cue?.start == 3000L } }
                ui.waitUntil(15_000) { ui.runOnIdle { !desk.lookupBusy && desk.gloss.isNotBlank() } }
            } finally {
                val observed = ui.runOnIdle {
                    "selectedCue=${desk.selection?.cue?.start} lookupBusy=${desk.lookupBusy} meaningReady=${desk.gloss.isNotBlank()}"
                }
                Log.i("OLT-SavedCaption", "cachedLookup $observed dialog=${present("Đóng bảng tra")}")
            }
            ui.onNode(hasText("Lưu từ và câu") and hasClickAction()).assertIsDisplayed().performClick()
            ui.waitUntil(15_000) { runBlocking { dao.cards().first().size == 1 } }
            val card = runBlocking { dao.cards().first().single() }
            assertEquals(savedId, card.source)
            assertEquals("ticket", card.word())
            assertEquals(3000L, card.start)

            load(missId)
            assertTrue(ui.runOnIdle { desk.video?.en == null && desk.video?.vi == null })
            ui.onNodeWithText("Nguồn đang giới hạn tải lời EN (HTTP 429). Bạn vẫn có thể xem và đánh dấu bài.").assertExists()
            ui.onNodeWithText("ticket").assertDoesNotExist()

            load(plainId)
            assertTrue(ui.runOnIdle { desk.video?.en == null && desk.video?.vi == null })
            ui.onNodeWithText("Chưa tải được lời EN. Bạn vẫn có thể xem và đánh dấu bài.").assertExists()
            assertEquals(listOf("$savedId:en", "$missId:en", "$plainId:en", "$plainId:vi"), calls.toList())
            assertNull(ctx.getSystemService(ConnectivityManager::class.java).activeNetwork)
            Log.i("OLT-SavedCaption", "uiSaved=true cardCue=3000 mismatchedOriginRejected=true wrongIdRejected=true ordinaryMissingNoCache=true reads429=1/job offline=true")
        } finally {
            ui.runOnIdle { desk.viewModelScope.cancel() }
        }
    }

    private fun waitForNode(text: String) = ui.waitUntil(15_000) { present(text) }
}
