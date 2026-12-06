package org.openlearntube

import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class QuizSampleUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()

    @Test fun hearsOnlyTheSavedCueAndReturnsToTheSameQuestion() = hearSavedCue(toggleLearning = false)

    @Test fun togglingStudyModeDoesNotTurnTheQuizSampleIntoContinuousPlay() =
        hearSavedCue(toggleLearning = true)

    private fun hearSavedCue(toggleLearning: Boolean) {
        val room = StudyDb.get(ui.activity)
        val dao = room.dao()
        val cueStart = 3000L
        val cueEnd = 6000L
        val sentence = "Keep your ticket safe."
        val card = runBlocking {
            val id = dao.save(Card(source = Sample.id, title = "Local quiz sample", start = cueStart,
                end = cueEnd, sentence = sentence, lo = 10, hi = 16, gloss = "Vé", createdDay = today()))
            checkNotNull(dao.card(id))
        }
        fun events() = room.openHelper.readableDatabase.query(
            "SELECT COUNT(*) FROM ReviewEvent WHERE card=?", arrayOf<Any>(card.id)
        ).use { it.moveToFirst(); it.getInt(0) }
        val schedule = runBlocking { dao.schedule(card.id) }
        val input = hasText("Điền từ hoặc cụm") and hasSetTextAction()
        try {
            click("Quiz từ câu đã lưu")
            ui.waitUntil(15_000) { ui.onAllNodesWithText(card.cloze()).fetchSemanticsNodes().size == 1 }
            ui.onNode(input).performTextReplacement("train")
            click("Kiểm tra")
            ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
            click("Nghe mẫu")
            ui.waitUntil(15_000) { ui.runOnIdle {
                Playback.running.value?.engine?.let { engine ->
                    engine.isPlaying && engine.currentMediaItem?.mediaId == Sample.id &&
                        engine.currentPosition in cueStart until cueEnd &&
                        engine.currentTracks.groups.any { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                } == true
            } }
            if (toggleLearning) {
                click("Bật chế độ Học")
                click("Tắt chế độ Học")
                val positionAtToggle = ui.runOnIdle {
                    requireNotNull(Playback.running.value).engine.currentPosition
                }
                assertTrue("The UI toggle must happen before the saved cue ends",
                    positionAtToggle in cueStart until cueEnd)
                Log.i("OLT-QuizSample", "studyModeOnThenOff=true beforeCueEndMs=$positionAtToggle")
            }
            ui.waitUntil(15_000) { ui.runOnIdle {
                Playback.running.value?.engine?.let { !it.isPlaying && it.currentPosition >= cueEnd } == true
            } }
            val (position, state, wantsPlay) = ui.runOnIdle {
                val engine = requireNotNull(Playback.running.value).engine
                Triple(engine.currentPosition, engine.playbackState, engine.playWhenReady)
            }
            Log.i("OLT-QuizSample", "cue=$cueStart..$cueEnd stoppedMs=$position state=$state playWhenReady=$wantsPlay")
            assertTrue("Sample must stop near its cue end, not at EOF (stopped at $position ms)",
                position in cueEnd..(cueEnd + 500))
            assertEquals(Player.STATE_READY, state)
            assertFalse(wantsPlay)
            ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
            ui.onNode(hasText("train") and input).assertExists()
            ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
            ui.onNode(input).performTextReplacement("ticket")
            click("Kiểm tra")
            ui.onNodeWithText("Đúng!").assertExists()
            assertEquals(schedule, runBlocking { dao.schedule(card.id) })
            assertEquals(0, events())
            Log.i("OLT-QuizSample", "restoredQuestion=true correctionAccepted=true scheduleUnchanged=true events=0")
        } finally {
            ui.runOnIdle {
                if (Playback.running.value?.source?.id == Sample.id)
                    Playback.running.value?.let { it.engine.pause(); it.continuous() }
            }
            runBlocking { dao.delete(card.id) }
        }
    }
}
