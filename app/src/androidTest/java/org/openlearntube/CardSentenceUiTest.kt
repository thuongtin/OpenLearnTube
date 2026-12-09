package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.Player
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Hearing a saved card's sentence plays that sentence once and stops, also when the learner goes back (V9, V14). */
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

    @Test fun vocabularyListenPlaysOnlyTheCardsSentence() {
        seed()
        ui.openTab("Sổ từ")
        press("Nghe nguồn")
        awaitPlayingTheSentence()
        assertStopsAtTheSentenceEnd()
        back()
        ui.onNode(hasText("Nghe nguồn") and hasClickAction()).assertExists()
    }

    @Test fun reviewReplayPlaysOnlyTheCardsSentenceAndReturnsToTheCard() {
        seed()
        press("Ôn thẻ đến hạn")
        press("Lật thẻ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        assertStopsAtTheSentenceEnd()
        back()
        // The flipped card is still there, ready to grade.
        ui.onNode(hasText("Nghe lại đoạn gốc") and hasClickAction()).assertExists()
    }

    @Test fun goingBackMidSentenceStopsTheAudio() {
        seed()
        press("Ôn thẻ đến hạn")
        press("Lật thẻ")
        press("Nghe lại đoạn gốc")
        awaitPlayingTheSentence()
        back()
        ui.onNode(hasText("Nghe lại đoạn gốc") and hasClickAction()).assertExists()
        ui.runOnIdle {
            assertFalse("audio kept playing behind the review", engine().playWhenReady)
            assertNull(requireNotNull(Playback.running.value).cuePlayback)
        }
    }
}
