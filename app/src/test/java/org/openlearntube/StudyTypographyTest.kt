package org.openlearntube

import org.junit.Assert.*
import org.junit.Test

class StudyTypographyTest {
    @Test fun acceptsLayoutAndApostropheVariants() {
        assertTrue(clozeAnswerMatches("  DON'T stop  ","don’t\nstop"))
        assertTrue(clozeAnswerMatches("ice cream","ice\u00a0\tcream"))
        assertTrue(clozeAnswerMatches("CAFÉ","cafe\u0301"))
    }

    @Test fun stillRequiresTheSameSpellingAndWords() {
        assertFalse(clozeAnswerMatches("dont stop","don’t\nstop"))
        assertFalse(clozeAnswerMatches("don't run","don’t\nstop"))
        assertFalse(clozeAnswerMatches("coop","co-op"))
        assertFalse(clozeAnswerMatches("icecream","ice cream"))
        assertFalse(clozeAnswerMatches("cafe","café"))
    }
}
