package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizProgressTest {
    @Test fun countsFromOneAndWrapsAfterTheLastSentence() {
        assertEquals("Câu 1 / 3", quizProgress(0, 3))
        assertEquals("Câu 3 / 3", quizProgress(2, 3))
        assertEquals("Câu 1 / 3", quizProgress(3, 3))
        assertEquals("Câu 1 / 1", quizProgress(7, 1))
    }

    @Test fun positionAlwaysLiesWithinTheSavedSentences(): Unit = runBlocking {
        checkAll(PropTestConfig(seed = 20261209), Arb.int(0..100_000), Arb.int(1..500)) { index, total ->
            val (x, y) = Regex("""Câu (\d+) / (\d+)""").matchEntire(quizProgress(index, total))!!.destructured
            assertEquals(total, y.toInt())
            assertTrue(x.toInt() in 1..total)
            assertEquals(index % total + 1, x.toInt())
        }
    }
}
