package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Two cards saved from one sentence: neither prompt may show the other card's answer. */
class SiblingClozeUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private val owned = mutableListOf<Long>()
    private val sentence = "and they only communicate current conditions"
    private val prompts = setOf("and they only […] … conditions", "and they only … […] conditions")
    private val leaks = setOf("and they only […] current conditions", "and they only communicate […] conditions")

    private fun seed() = runBlocking {
        check(dao.cards().first().isEmpty())
        for ((i, word) in listOf("communicate", "current").withIndex()) {
            val lo = sentence.indexOf(word)
            owned += dao.save(Card(source = Sample.id, title = "Sibling answer fixture", start = 3000L + i, end = 6000,
                sentence = sentence, lo = lo, hi = lo + word.length, gloss = "g$i", createdDay = today()))
        }
    }

    @After fun clean() = runBlocking { owned.forEach { dao.delete(it) } }

    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    private fun count(texts: Set<String>) = texts.sumOf { ui.onAllNodesWithText(it).fetchSemanticsNodes().size }

    private fun assertCovered() {
        ui.waitUntil(15_000) { count(prompts) + count(leaks) == 1 }
        assertEquals("A study prompt showed another card's answer", 0, count(leaks))
        ui.onNodeWithText(sentence).assertDoesNotExist()
    }

    @Test fun reviewCoversTheOtherCardsAnswer() {
        seed()
        press("Ôn thẻ đến hạn")
        assertCovered()
        press("Lật thẻ")
        // The source sentence after the flip is the original, both words included.
        ui.onNodeWithText(sentence).assertExists()
    }

    @Test fun quizCoversTheOtherCardsAnswerOnEveryCard() {
        seed()
        press("Quiz từ câu đã lưu")
        assertCovered()
        press("Câu tiếp")
        assertCovered()
    }
}
