package org.openlearntube

import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class QuizExerciseUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val room get() = StudyDb.get(ui.activity)
    private val dao get() = room.dao()
    private val owned = mutableListOf<Long>()
    private val input = hasText("Điền từ hoặc cụm") and hasSetTextAction()
    private fun showing(label: String) = ui.onAllNodesWithText(label).fetchSemanticsNodes().size
    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    private fun save(word: String, gloss: String, sentence: String): Card = runBlocking {
        val start = sentence.indexOf(word).also { check(it >= 0) }
        val id = dao.save(Card(source = Sample.id, title = "Quiz fixture", start = 3000L,
            end = 6000L, sentence = sentence, lo = start, hi = start + word.length,
            gloss = gloss, createdDay = today()))
        owned.add(id)
        checkNotNull(dao.card(id))
    }
    private fun events(id: Long) = room.openHelper.readableDatabase.query(
        "SELECT COUNT(*) FROM ReviewEvent WHERE card=?", arrayOf<Any>(id)
    ).use { it.moveToFirst(); it.getInt(0) }

    @After fun cleanup() {
        runBlocking { owned.forEach { dao.delete(it) } }
    }

    @Test fun savedBundledGlossesAppearVerbatimInMeaningQuiz() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        val dictionary = Dictionary(ui.activity.applicationContext)
        fun bundled(word: String) = checkNotNull(dictionary.lookup(word).firstOrNull()).gloss
        val water = save("water", bundled("water"), "Please bring water.")
        val train = save("train", bundled("train"), "Take the train.")
        val ticket = save("ticket", bundled("ticket"), "Keep your ticket safe.")
        assertEquals(listOf("Nước.", "Xe lửa.", "Vé."), listOf(water.gloss, train.gloss, ticket.gloss))
        assertTrue(runBlocking { dao.grade(ticket.id, 0, 5) })
        val schedule = runBlocking { checkNotNull(dao.schedule(ticket.id)) }

        click("Quiz từ câu đã lưu")
        ui.waitUntil(15000) { showing(ticket.cloze()) == 1 }
        ui.onNodeWithText("Chọn nghĩa").assertExists()
        click("Chọn nghĩa")
        ui.onNodeWithText("Chọn nghĩa của ticket").assertExists()
        listOf(water, train, ticket).forEach { ui.onNodeWithText(it.gloss).assertExists() }
        click(water.gloss); ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
        click(ticket.gloss); ui.onNodeWithText("Đúng!").assertExists()
        assertEquals(ticket.gloss, runBlocking { dao.card(ticket.id)?.gloss })
        assertEquals(schedule, runBlocking { dao.schedule(ticket.id) })
        assertEquals(1, events(ticket.id))
    }

    @Test fun clozeNeverShowsTheAnswerFromTheMeaningPrompt() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        val water = save("water", "Nước", "Please bring water.")
        val train = save("train", "Tàu hỏa", "Take the train.")
        val ticket = save("ticket", "Vé", "Keep your ticket safe.")
        assertEquals(setOf(water.gloss, train.gloss, ticket.gloss),
            quizChoices(ticket, listOf(ticket, train, water)).toSet())
        assertTrue(runBlocking { dao.grade(ticket.id, 0, 5) })
        val schedule = runBlocking { checkNotNull(dao.schedule(ticket.id)) }

        click("Quiz từ câu đã lưu")
        ui.waitUntil(15000) { showing(ticket.cloze()) == 1 }
        ui.onNode(input).assertExists()
        val prompt = "Chọn nghĩa của ticket"
        val leaked = showing(prompt)
        Log.i("OLT-QuizExercise", "cloze=true meaningPromptNodes=$leaked choicesEligible=true")
        assertEquals("Cloze must not expose the target word in the meaning prompt", 0, leaked)
        listOf("Nước", "Tàu hỏa", "Vé").forEach { ui.onNodeWithText(it).assertDoesNotExist() }
        ui.onNode(input).performTextReplacement("train")
        click("Kiểm tra"); ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
        ui.onNode(input).performTextReplacement("ticket")
        click("Kiểm tra"); ui.onNodeWithText("Đúng!").assertExists()

        click("Chọn nghĩa")
        ui.onNodeWithText(prompt).assertExists()
        ui.onNode(input).assertDoesNotExist()
        // A result from a different exercise is not the current result.
        ui.onNodeWithText("Đúng!").assertDoesNotExist()
        click("Nước"); ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
        click("Vé"); ui.onNodeWithText("Đúng!").assertExists()
        click("Hiện đáp án"); ui.onNodeWithText(ticket.sentence).assertExists()
        click("Điền từ")
        ui.onNodeWithText(prompt).assertDoesNotExist()
        ui.onNodeWithText(ticket.sentence).assertDoesNotExist()
        ui.onNode(input).assertExists()

        assertEquals(schedule, runBlocking { dao.schedule(ticket.id) })
        assertEquals(1, events(ticket.id))
        click("Câu tiếp"); ui.waitUntil(15000) { showing(train.cloze()) == 1 }
        ui.onNode(input).assertExists()
        Log.i("OLT-QuizExercise", "bothExercises=true wrongThenCorrect=true reveal=true scheduleUntouched=true events=1")
    }
}
