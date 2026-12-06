package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptionSelectionTest {
    @Test fun selectionAndClozePreserveCanonicalWordsAndOriginalOffsets() {
        val decomposed = "re\u0301sume\u0301"
        val prefix = "🎬 A "
        val sentence = "${prefix}${decomposed}, then résumé."
        val selection = Selection(Line(3000, 6000, sentence), 1, 1, 3200, false)

        assertEquals(decomposed, selection.term)
        assertEquals(prefix.length, selection.lo)
        assertEquals(prefix.length + decomposed.length, selection.hi)
        assertEquals("résumé", normalizeStudyText(selection.term))
        assertEquals(clozePrompt("A résumé, then résumé.", 2, 8),
            clozePrompt(sentence, selection.lo, selection.hi).removePrefix("🎬 "))
    }

    @Test fun phraseKeepsPunctuationAndLeadingMarkDoesNotStartAWord() {
        val firstWord = "cafe\u0301’s"
        val secondWord = "re-run"
        val sentence = "\u0301 ${firstWord} ${secondWord}"
        val selection = Selection(Line(0, 3000, sentence), 0, 1, 240, false)

        assertEquals(listOf(firstWord, secondWord), selection.spans.map { it.value })
        assertEquals(2, selection.lo)
        assertEquals(sentence.length, selection.hi)
        assertEquals("${firstWord} ${secondWord}", selection.term)
    }
}
