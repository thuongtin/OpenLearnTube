package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RepeatedClozeUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private var owned: Long? = null
    private val sentence = "Ticket fees do not change the price of a ticket."
    private val concealed = "[…] fees do not change the price of a […]."
    private val baselineLeak = "Ticket fees do not change the price of a […]."

    private fun seed(): Card = runBlocking {
        check(dao.cards().first().isEmpty())
        val start = sentence.lastIndexOf("ticket")
        val id = dao.save(Card(source = Sample.id, title = "Repeated answer fixture",
            start = 3000, end = 6000, sentence = sentence, lo = start, hi = start + "ticket".length,
            gloss = "Vé", createdDay = today()))
        owned = id
        checkNotNull(dao.card(id))
    }

    @After fun clean() = runBlocking { owned?.let { dao.delete(it) }; Unit }

    // Today offers a review only once Room reports the seeded card as due.
    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    private fun assertConcealed() {
        fun count(s: String) = ui.onAllNodesWithText(s).fetchSemanticsNodes().size
        ui.waitUntil(15_000) { count(concealed) + count(baselineLeak) == 1 }
        assertEquals("Visible study prompt exposed a repeated answer", 0, count(baselineLeak))
        ui.onNodeWithText(concealed).assertIsDisplayed()
        ui.onNodeWithText(sentence).assertDoesNotExist()
    }

    @Test fun reviewConcealsBothOccurrencesThenRevealsTheOriginal() {
        val card = seed()
        val before = runBlocking { dao.schedule(card.id) }
        press("Ôn thẻ đến hạn")
        assertConcealed()
        press("Lật thẻ")
        ui.onNodeWithText(sentence).assertIsDisplayed()
        ui.onNodeWithText("Vé").assertExists()
        assertEquals(before, runBlocking { dao.schedule(card.id) })
        assertEquals("ticket", runBlocking { dao.card(card.id)?.word() })
    }

    @Test fun quizConcealsBothOccurrencesAndDoesNotGradeTheCard() {
        val card = seed()
        val before = runBlocking { dao.schedule(card.id) }
        press("Quiz từ câu đã lưu")
        assertConcealed()
        val answer = ui.onNode(hasText("Điền từ hoặc cụm") and hasSetTextAction())
        answer.performTextReplacement("ticket")
        press("Kiểm tra")
        ui.onNodeWithText("Đúng!").assertExists()
        press("Hiện đáp án")
        ui.onNodeWithText(sentence).assertIsDisplayed()
        assertEquals(before, runBlocking { dao.schedule(card.id) })
        assertEquals(card, runBlocking { dao.card(card.id) })
    }
}
