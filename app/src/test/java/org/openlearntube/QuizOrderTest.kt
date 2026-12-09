package org.openlearntube

import android.text.InputType
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizOrderTest {
    private val answer = "vé"
    private val choices = listOf("tàu hỏa", "quả táo", answer)
    private val day = 20_431L

    private fun place(card: Long, day: Long, question: Int) = QuizOrder.arrange(choices, card, day, question).indexOf(answer)

    @Test fun theSameQuestionKeepsItsOrder() { runBlocking {
        checkAll(PropTestConfig(iterations = 500), Arb.long(1L..1_000_000L), Arb.long(0L..40_000L), Arb.int(0..10_000)) { card, d, q ->
            val got = QuizOrder.arrange(choices, card, d, q)
            assertEquals(got, QuizOrder.arrange(choices.reversed(), card, d, q))
            assertEquals(choices.sorted(), got.sorted())
        }
    } }

    @Test fun theAnswerIsSpreadOverEveryPlace() {
        val counts = IntArray(3)
        for (card in 1L..300L) for (q in 0 until 20) counts[place(card, day, q)]++
        val total = counts.sum().toDouble()
        counts.forEach { assertTrue(counts.joinToString(), it / total in 0.31..0.36) }
    }

    @Test fun aFewNewCardsDoNotShareOnePlace() {
        // The field report saw three of four cards put the answer first, every round. For a fair draw, four cards
        // share one place in 3 / 81 of the sittings, about one day in 27, and the next day moves them.
        var shared = 0
        val days = 0L until 2_700L
        for (d in days) if ((1L..4L).map { place(it, d, it.toInt() - 1) }.toSet().size == 1) shared++
        assertTrue("$shared", shared / days.count().toDouble() in 0.025..0.05)
    }

    @Test fun theAnswerMovesBetweenRounds() {
        // Four saved cards: the same card comes back every fourth question.
        var same = 0; var pairs = 0
        for (card in 1L..500L) {
            val places = (0 until 12).map { round -> place(card, day, round * 4) }
            assertTrue("card $card: $places", places.toSet().size > 1)
            places.zipWithNext().forEach { (a, b) -> pairs++; if (a == b) same++ }
        }
        assertTrue("$same / $pairs", same / pairs.toDouble() in 0.29..0.38)
    }

    @Test fun anotherDayReordersTheFirstRound() {
        val moved = (1L..500L).count { place(it, day, 0) != place(it, day + 1, 0) }
        assertTrue("$moved", moved in 290..380)
    }

    @Test fun textFieldsLoseSuggestionsOnly() {
        val text = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        val got = withoutSuggestions(text)
        assertTrue(got and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        assertFalse(got and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT != 0)
        assertEquals(InputType.TYPE_CLASS_TEXT, got and InputType.TYPE_MASK_CLASS)
        assertEquals(InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, got and InputType.TYPE_MASK_VARIATION)
        assertTrue(got and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES != 0)
        val hidden = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        assertEquals(hidden, withoutSuggestions(hidden))
        val number = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        assertEquals(number, withoutSuggestions(number))
    }
}
