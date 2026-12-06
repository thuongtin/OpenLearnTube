package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatedClozeTest {
    private fun card(sentence: String, term: String): Card {
        val start = sentence.lastIndexOf(term).also { check(it >= 0) }
        return Card(source = "s", title = "Prompt fixture", start = 0, end = 1,
            sentence = sentence, lo = start, hi = start + term.length, gloss = "Vé", createdDay = 0)
    }

    @Test fun hidesWholeWordsOnlyWithoutEditingTheAnswer() {
        val c = card("Ticket, ticketing, and ticket.", "ticket")
        assertEquals("[…], ticketing, and […].", c.cloze())
        assertEquals("ticket", c.word())
        assertEquals("Ticket, ticketing, and ticket.", c.sentence)
    }

    @Test fun hidesTheSamePhraseAcrossCaptionTypography() {
        val sentence = "DON’T\nstop now; don't stop later."
        assertEquals("[…] now; […] later.", card(sentence, "don't stop").cloze())
        assertEquals("Pick it up, then […].", card("Pick it up, then pick up.", "pick up").cloze())
    }

    @Test fun handlesCombiningMarksAndOverlappingRepetitions() {
        assertEquals("[…] versus […].", card("CAFE\u0301 versus café.", "café").cloze())
        assertEquals("[…] again.", card("go go go again.", "go go").cloze())
    }
}
