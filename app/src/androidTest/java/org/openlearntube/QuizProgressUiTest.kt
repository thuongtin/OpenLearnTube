package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The quiz says which saved sentence it is on, and the count restarts when it wraps around. */
class QuizProgressUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private val owned = mutableListOf<Card>()

    @After fun clean() = runBlocking { owned.forEach { dao.delete(it.id) } }

    private fun waitFor(text: String) = ui.waitUntil(15_000) {
        ui.mainClock.advanceTimeByFrame()
        ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.mainClock.advanceTimeByFrame(); ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    @Test fun progressCountsSavedSentencesAndWraps() {
        runBlocking {
            check(dao.cards().first().isEmpty())
            for ((i, word) in listOf("harbour", "lantern").withIndex()) {
                val lead = "Progress fixture $i keeps the "
                val id = dao.save(Card(source = Sample.id, title = "Quiz progress fixture", start = 3000L + i, end = 6000,
                    sentence = "$lead$word close.", lo = lead.length, hi = lead.length + word.length, gloss = "nghĩa $word",
                    createdDay = today()))
                owned += checkNotNull(dao.card(id))
            }
        }
        press("Quiz từ câu đã lưu")
        waitFor("Câu 1 / 2")
        press("Câu tiếp")
        waitFor("Câu 2 / 2")
        press("Câu tiếp")
        waitFor("Câu 1 / 2")
        ui.onNodeWithText("Câu 2 / 2").assertDoesNotExist()
    }
}
