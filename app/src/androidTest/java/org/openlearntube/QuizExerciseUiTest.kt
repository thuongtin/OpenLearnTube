package org.openlearntube

import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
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
    // Meaning choices appear once the bundled dictionary has vetted the distractors.
    private fun waitFor(label: String) = ui.waitUntil(15000) { showing(label) == 1 }
    // Activates the control the way an accessibility service does. After typing, the keyboard can
    // cover "Kiểm tra" on the 320x640 dp CI emulators, and an injected touch then lands on the keyboard.
    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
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
        waitFor("Chọn nghĩa")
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
        val dictionary = Dictionary(ui.activity.applicationContext)
        assertEquals(setOf(water.gloss, train.gloss, ticket.gloss), runBlocking {
            QuizChoices.choices(ticket, listOf(ticket, train, water)) { word -> dictionary.lookup(word).map { it.gloss } }
        }.toSet())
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
        waitFor("Chọn nghĩa")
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

    @Test fun chosenMeaningKindCarriesOverToTheNextCard() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        val dictionary = Dictionary(ui.activity.applicationContext)
        fun bundled(word: String) = checkNotNull(dictionary.lookup(word).firstOrNull()).gloss
        val water = save("water", bundled("water"), "Please bring water.")
        val train = save("train", bundled("train"), "Take the train.")
        val ticket = save("ticket", bundled("ticket"), "Keep your ticket safe.")
        val schedules = listOf(water, train, ticket).associate { it.id to runBlocking { dao.schedule(it.id) } }

        click("Quiz từ câu đã lưu")
        ui.waitUntil(15000) { showing(ticket.cloze()) == 1 }
        waitFor("Chọn nghĩa")
        click("Chọn nghĩa")
        ui.onNodeWithText("Chọn nghĩa của ticket").assertExists()
        click(ticket.gloss); ui.onNodeWithText("Đúng!").assertExists()

        click("Câu tiếp")
        // Until the next card's choices are vetted, neither the cloze nor its meaning hint may show.
        val clozeWhileLoading = ui.onAllNodes(input).fetchSemanticsNodes().size
        val hintWhileLoading = showing("Nghĩa: ${train.gloss}")
        // What the first frame after the tap showed, so a failure on a slow guest says which state leaked.
        val firstFrame = "trainCloze=${showing(train.cloze())} ticketCloze=${showing(ticket.cloze())} " +
            "kindSwitch=${ui.onAllNodes(hasText("Chọn nghĩa") and hasClickAction()).fetchSemanticsNodes().size} " +
            "trainMeaning=${showing("Chọn nghĩa của train")}"
        waitFor("Chọn nghĩa của train")
        Log.i("OLT-Quiz", "carriedMeaning=true clozeWhileLoading=$clozeWhileLoading hintWhileLoading=$hintWhileLoading $firstFrame")
        assertEquals(firstFrame, 0, clozeWhileLoading)
        assertEquals(firstFrame, 0, hintWhileLoading)
        ui.onNode(input).assertDoesNotExist()
        ui.onNodeWithText("Đúng!").assertDoesNotExist()
        listOf(water, train, ticket).forEach { ui.onNodeWithText(it.gloss).assertExists() }
        click(train.gloss); ui.onNodeWithText("Đúng!").assertExists()

        // Switching back to fill-in also carries over.
        click("Điền từ")
        click("Câu tiếp"); ui.waitUntil(15000) { showing(water.cloze()) == 1 }
        ui.onNode(input).assertExists()
        ui.onNodeWithText("Chọn nghĩa của water").assertDoesNotExist()
        listOf(water, train, ticket).forEach {
            assertEquals(schedules[it.id], runBlocking { dao.schedule(it.id) })
            assertEquals(0, events(it.id))
        }
    }

    @Test fun learnerOwnGlossesOutsideAnyFixedListStillMakeAMeaningQuestion() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        val apple = save("apple", "quả táo", "An apple a day.")
        val train = save("train", "tàu hỏa", "Take the train.")
        val ticket = save("ticket", "vé", "Keep your ticket safe.")
        // Saved last, so the quiz opens on it (cards are listed newest first).
        val pickUp = save("pick up", "đón (ai đó)", "I'll pick up my sister at the station at six.")
        val schedules = listOf(apple, train, ticket, pickUp).associate { it.id to runBlocking { dao.schedule(it.id) } }

        click("Quiz từ câu đã lưu")
        ui.waitUntil(15000) { showing(pickUp.cloze()) == 1 }
        waitFor("Chọn nghĩa")
        click("Chọn nghĩa")
        ui.onNodeWithText("Chọn nghĩa của pick up").assertExists()
        val shown = listOf(apple, train, ticket, pickUp).filter { showing(it.gloss) == 1 }
        Log.i("OLT-QuizExercise", "ownGlosses=true shown=${shown.size}")
        assertEquals(3, shown.size)
        assertTrue(pickUp in shown)
        val wrong = shown.first { it != pickUp }
        click(wrong.gloss); ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
        click(pickUp.gloss); ui.onNodeWithText("Đúng!").assertExists()
        listOf(apple, train, ticket, pickUp).forEach {
            assertEquals(schedules[it.id], runBlocking { dao.schedule(it.id) })
            assertEquals(0, events(it.id))
        }
    }

    @Test fun synonymsInTheNotebookLeaveOnlyFillIn() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        save("water", "nước", "Please bring water.")
        save("automobile", "ô tô", "The automobile is old.")
        val car = save("car", "xe hơi", "Park the car here.")

        click("Quiz từ câu đã lưu")
        ui.waitUntil(15000) { showing(car.cloze()) == 1 }
        ui.onNode(input).assertExists()
        val dictionary = Dictionary(ui.activity.applicationContext)
        val cards = runBlocking { dao.cards().first() }
        assertTrue(runBlocking { QuizChoices.choices(car, cards) { w -> dictionary.lookup(w).map { it.gloss } } }.isEmpty())
        // The check runs off the main thread, so watch for a late tab for a while before asserting it never came.
        val appeared = runCatching { ui.waitUntil(4000) { showing("Chọn nghĩa") > 0 } }.isSuccess
        assertFalse("A synonym must not become a distractor", appeared)
        ui.onNodeWithText("ô tô").assertDoesNotExist()
    }
}
