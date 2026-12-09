package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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

    private fun seed() = runBlocking {
        check(dao.cards().first().isEmpty())
        owned = dao.save(Card(source = Sample.id, title = "Card sentence fixture", start = cueStart, end = cueEnd,
            sentence = "Keep your ticket safe.", lo = 10, hi = 16, gloss = "Vé", createdDay = today()))
    }

    @After fun clean() {
        ui.runOnIdle {
            if (Playback.running.value?.source?.id == Sample.id)
                Playback.running.value?.let { it.engine.pause(); it.continuous() }
        }
        owned?.let { runBlocking { dao.delete(it) } }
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
        press("Nghe nguồn")
        awaitPlayingTheSentence()
        assertStaysOn("vocab", "Nghe nguồn")
        assertStopsAtTheSentenceEnd()
        assertStaysOn("vocab", "Nghe nguồn")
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
        press("Nghe nguồn")
        awaitPlayingTheSentence()
        assertStopsAtTheSentenceEnd()
        // Wait past several checkpoints: none of them records the sentence as the lesson's place.
        Thread.sleep(2000)
        assertEquals(stop, runBlocking { dao.lesson(Sample.id) })
        ui.runOnIdle { assertTrue(requireNotNull(Playback.running.value).sample) }
        // Today offers the saved stop, and continuing opens the lesson there, not at the sentence end.
        ui.openTab("Hôm nay")
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Dừng ở 0:01").fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodesWithText("Đang mở").assertCountEquals(0)
        press("Tiếp tục: $title")
        ui.waitUntil(15_000) { ui.runOnIdle { desk.page == "watch" && engine().isPlaying } }
        val position = ui.runOnIdle { engine().currentPosition }
        assertTrue("continued at $position ms instead of the saved stop", position in 1200 until cueStart)
        ui.runOnIdle { assertFalse(requireNotNull(Playback.running.value).sample) }
    }
}
