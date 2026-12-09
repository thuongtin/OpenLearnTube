package org.openlearntube

import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The review prompt names the meaning and plays only the saved sentence, without flipping or grading the card. */
class ReviewFrontUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private var card: Card? = null

    @After fun clean() = runBlocking {
        ui.runOnIdle {
            if (Playback.running.value?.source?.id == Sample.id)
                Playback.running.value?.let { it.engine.pause(); it.continuous() }
        }
        card?.let { dao.delete(it.id) }; Unit
    }

    private fun shown(text: String): Boolean {
        ui.mainClock.advanceTimeByFrame()
        return ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
    private fun waitFor(text: String) = ui.waitUntil(15_000) { shown(text) }
    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.mainClock.advanceTimeByFrame(); ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    @Test fun frontShowsTheMeaningAndPlaysOnlyTheSavedSentence() {
        val cueStart = 3000L
        val cueEnd = 6000L
        val saved = runBlocking {
            check(dao.cards().first().isEmpty())
            val id = dao.save(Card(source = Sample.id, title = "Review front fixture", start = cueStart, end = cueEnd,
                sentence = "Keep your ticket safe.", lo = 10, hi = 16, gloss = "Vé", createdDay = today()))
            checkNotNull(dao.card(id))
        }
        card = saved
        val schedule = runBlocking { dao.schedule(saved.id) }

        press("Ôn thẻ đến hạn")
        waitFor(saved.cloze())
        ui.onNodeWithText("Nghĩa: Vé").assertExists()
        ui.onNodeWithText("Đáp án").assertDoesNotExist()
        ui.onNode(hasText("Nghe mẫu") and hasClickAction()).assertExists()

        press("Nghe mẫu")
        ui.waitUntil(15_000) { ui.runOnIdle {
            Playback.running.value?.engine?.let { e ->
                e.isPlaying && e.currentMediaItem?.mediaId == Sample.id && e.currentPosition in cueStart until cueEnd
            } == true
        } }
        ui.waitUntil(15_000) { ui.runOnIdle {
            Playback.running.value?.engine?.let { !it.isPlaying && it.currentPosition >= cueEnd } == true
        } }
        val stopped = ui.runOnIdle { requireNotNull(Playback.running.value).engine.currentPosition }
        Log.i("OLT-ReviewFront", "cue=$cueStart..$cueEnd stoppedMs=$stopped")
        assertTrue("The sample must stop at its sentence end, not run on (stopped at $stopped ms)",
            stopped in cueEnd..(cueEnd + 500))

        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor(saved.cloze())
        // Hearing the sentence neither flips nor grades the card.
        ui.onNodeWithText("Đáp án").assertDoesNotExist()
        assertEquals(schedule, runBlocking { dao.schedule(saved.id) })
        press("Lật thẻ")
        waitFor("Đáp án")
        waitFor("Bạn nhớ thẻ này thế nào?")
        // The taller prompt must not leave the answer below a small screen: the flip brings it up.
        ui.waitUntil(5_000) { runCatching { ui.onNodeWithText("Keep your ticket safe.").assertIsDisplayed() }.isSuccess }
    }
}
