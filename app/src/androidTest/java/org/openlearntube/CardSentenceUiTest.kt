package org.openlearntube

import android.media.session.MediaController
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/**
 * Hearing a saved card's sentence plays that sentence once, in place on the card's page, and stops,
 * also when the learner leaves the page (V9, V14). It leaves the lesson's saved place alone.
 */
class CardSentenceUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private val cueStart = 3000L
    private val cueEnd = 6000L
    private var owned: Long? = null

    private var history = false

    private fun seed(start: Long = cueStart, end: Long = cueEnd, sentence: String = "Keep your ticket safe.") = runBlocking {
        check(dao.cards().first().isEmpty())
        owned = dao.save(Card(source = Sample.id, title = "Card sentence fixture", start = start, end = end,
            sentence = sentence, lo = 10, hi = 16, gloss = "Vé", createdDay = today()))
    }

    /** Starts from no viewing history, as after the history clear that keeps cards, and clears it again after. */
    private fun clearHistory() { history = true; runBlocking { dao.clearHistory() } }

    /** The platform session the notification and the system media controls drive. */
    private fun systemControls() =
        MediaController(ui.activity, ui.runOnIdle { requireNotNull(Playback.running.value).platformToken }).transportControls

    private fun sample() = ui.runOnIdle { requireNotNull(Playback.running.value).sample }

    /**
     * Starts with no lesson in the player: one left paused by an earlier test (CaptionSelectionUiTest leaves
     * the sample at 3.3 s) keeps saving its place, which would overwrite the stop a test writes.
     */
    @Before fun noLessonLoaded() {
        ui.runOnIdle {
            Playback.running.value?.let { it.engine.pause(); it.continuous(); it.engine.clearMediaItems() }
            Playback.activeSource.value = null
        }
        // A checkpoint already reading the old place finishes before the test writes its own.
        runBlocking { Playback.running.value?.withCheckpointBarrier {} }
    }

    @After fun clean() {
        ui.runOnIdle {
            if (Playback.running.value?.source?.id == Sample.id)
                Playback.running.value?.let { it.engine.pause(); it.continuous() }
        }
        owned?.let { runBlocking { dao.delete(it) } }
        if (history) runBlocking { dao.clearHistory() }
    }

    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    private fun engine() = requireNotNull(Playback.running.value).engine

    private fun awaitPlayingTheSentence() = ui.waitUntil(15_000) { ui.runOnIdle {
        Playback.running.value?.engine?.let {
            it.isPlaying && it.currentMediaItem?.mediaId == Sample.id && it.currentPosition in cueStart until cueEnd
        } == true
    } }

    private fun assertStopsAtTheSentenceEnd() {
        ui.waitUntil(15_000) { ui.runOnIdle { engine().let { !it.isPlaying && it.currentPosition >= cueEnd } } }
        val (position, state, wantsPlay) = ui.runOnIdle { engine().let { Triple(it.currentPosition, it.playbackState, it.playWhenReady) } }
        assertTrue("stopped at $position ms instead of the sentence end", position in cueEnd..(cueEnd + 500))
        assertEquals(Player.STATE_READY, state)
        assertFalse(wantsPlay)
    }

    private fun back() = ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }

    /** Read on the main thread only, inside [runOnIdle]. */
    private val desk get() = ViewModelProvider(ui.activity)[Desk::class.java]

    /** The sentence plays on the card's own page, without opening the player. */
    private fun assertStaysOn(page: String, label: String) {
        ui.runOnIdle { assertEquals(page, desk.page) }
        ui.onNode(hasText(label) and hasClickAction()).assertExists()
    }

    @Test fun vocabularyListenPlaysOnlyTheCardsSentence() {
        seed()
        ui.openTab("Sổ từ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        assertStaysOn("vocab", "Nghe lại đoạn gốc")
        assertStopsAtTheSentenceEnd()
        assertStaysOn("vocab", "Nghe lại đoạn gốc")
    }

    @Test fun reviewReplayPlaysOnlyTheCardsSentenceOnTheCard() {
        seed()
        press("Ôn thẻ đến hạn")
        press("Lật thẻ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        // The flipped card stays, ready to grade, while its sentence plays.
        assertStaysOn("review", "Nghe lại đoạn gốc")
        assertStopsAtTheSentenceEnd()
        assertStaysOn("review", "Nghe lại đoạn gốc")
    }

    @Test fun reviewSampleOnTheFrontPlaysOnTheCard() {
        seed()
        press("Ôn thẻ đến hạn")
        press("Nghe mẫu")
        awaitPlayingTheSentence()
        assertStaysOn("review", "Lật thẻ")
        assertStopsAtTheSentenceEnd()
    }

    @Test fun leavingTheCardMidSentenceStopsTheAudio() {
        seed()
        press("Ôn thẻ đến hạn")
        press("Lật thẻ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        back()
        ui.runOnIdle {
            assertEquals("home", desk.page)
            assertFalse("audio kept playing behind the next page", engine().playWhenReady)
            assertNull(requireNotNull(Playback.running.value).cuePlayback)
        }
    }

    @Test fun aCardSentenceLeavesTheLessonsSavedPlace() {
        // The lesson stopped at 1.2 s; the card's sentence runs from 3 s to 6 s.
        val title = Sample.read(ui.activity).title
        val stop = Lesson(Sample.id, title, 1200, System.currentTimeMillis())
        runBlocking { dao.visit(stop) }
        seed()
        ui.openTab("Sổ từ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        assertStopsAtTheSentenceEnd()
        // Wait past several checkpoints: none of them records the sentence as the lesson's place.
        Thread.sleep(2000)
        assertEquals(stop, runBlocking { dao.lesson(Sample.id) })
        ui.runOnIdle { assertTrue(requireNotNull(Playback.running.value).sample) }
        // Today offers the saved stop, and continuing opens the lesson there, not at the sentence end.
        ui.openTab("Hôm nay")
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Dừng ở 0:01").fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodes(hasText("Về trình phát") and hasClickAction()).assertCountEquals(0)
        press("Tiếp tục: $title")
        ui.waitUntil(15_000) { ui.runOnIdle { desk.page == "watch" && engine().isPlaying } }
        val position = ui.runOnIdle { engine().currentPosition }
        assertTrue("continued at $position ms instead of the saved stop", position in 1200 until cueStart)
        ui.runOnIdle { assertFalse(requireNotNull(Playback.running.value).sample) }
    }

    @Test fun aCardSentenceHeardToTheEndKeepsTheSavedStop() {
        // The sample lesson ends with this sentence at 9 s; the lesson stopped at 4 s.
        clearHistory()
        val title = Sample.read(ui.activity).title
        runBlocking { dao.visit(Lesson(Sample.id, title, 4000, System.currentTimeMillis())) }
        seed(6000, 9000, "The train is on time.")
        ui.openTab("Sổ từ")
        press("Nghe lại đoạn gốc")
        ui.waitUntil(15_000) { ui.runOnIdle { engine().let { it.playbackState == Player.STATE_ENDED || (!it.isPlaying && it.currentPosition >= 8800) } } }
        ui.runOnIdle { assertTrue(requireNotNull(Playback.running.value).sample) }
        ui.openTab("Hôm nay")
        press("Tiếp tục: $title")
        ui.waitUntil(15_000) { ui.runOnIdle { desk.page == "watch" && engine().isPlaying } }
        val position = ui.runOnIdle { engine().currentPosition }
        assertTrue("continued at $position ms instead of the 4 s stop", position in 4000 until 6000)
    }

    @Test fun systemPlayAfterTheSentenceMakesItALessonVisit() {
        clearHistory()
        seed()
        ui.openTab("Sổ từ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        assertStopsAtTheSentenceEnd()
        assertNull(runBlocking { dao.lesson(Sample.id) })
        // Play from the notification or the system controls goes on with the lesson from the sentence end.
        systemControls().play()
        ui.waitUntil(10_000) { ui.runOnIdle { engine().isPlaying } && runBlocking { dao.lesson(Sample.id) } != null }
        assertFalse(sample())
        val visit = requireNotNull(runBlocking { dao.lesson(Sample.id) })
        assertTrue("visit recorded at ${visit.position} ms", visit.position >= cueEnd)
    }

    @Test fun aSystemSeekOutOfThePlayingSentenceMakesItALessonVisit() {
        clearHistory()
        seed()
        ui.openTab("Sổ từ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        systemControls().seekTo(1000)
        ui.waitUntil(10_000) { !sample() && runBlocking { dao.lesson(Sample.id) } != null }
        ui.runOnIdle { assertNull(requireNotNull(Playback.running.value).cuePlayback) }
        // The lesson's own checkpoints now record where it plays.
        ui.waitUntil(10_000) { ui.runOnIdle { engine().isPlaying && engine().currentPosition > 2000 } }
        ui.waitUntil(5_000) { (runBlocking { dao.lesson(Sample.id) }?.position ?: 0) > 1500 }
    }

    @Test fun aSharedChannelLinkStopsTheSentence() {
        seed()
        ui.openTab("Sổ từ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        ui.runOnIdle { desk.receiveSharedText("https://www.youtube.com/@fixtureenglish") }
        ui.runOnIdle {
            assertEquals("channels", desk.page)
            assertFalse("the sentence kept playing behind the shared channel", engine().playWhenReady)
            assertNull(requireNotNull(Playback.running.value).cuePlayback)
        }
    }
}
