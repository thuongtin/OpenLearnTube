package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.char
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** U12: a saved sentence shows on one line, and a card's span still points at the same word. */
class OneLineTest {
    private val breaks=listOf('\n','\r',' ',' ','\u000B','\u000C','\u0085')
    private val text=Arb.list(Arb.choice(Arb.char('a'..'z'),Arb.element(listOf(' ','’','.',',')+breaks)),0..80).map { it.joinToString("") }

    @Test fun everyBreakBecomesOneSpaceAndNothingElseMoves() { runBlocking {
        checkAll(text) { s ->
            val line=oneLine(s)
            assertEquals(s.length,line.length)
            assertTrue(line.none { it in breaks })
            s.indices.forEach { i -> assertEquals(if(s[i] in breaks) ' ' else s[i],line[i]) }
        }
    } }

    @Test fun aCardSpanKeepsItsWordAcrossTheBreak() {
        val sentence="and they only communicate\ncurrent conditions,"
        val lo=sentence.indexOf("current");val hi=lo+"current".length
        val line=oneLine(sentence)
        assertEquals("and they only communicate current conditions,",line)
        assertEquals("current",line.substring(lo,hi))
    }

    @Test fun aSentenceWithoutBreaksIsReturnedAsIs() {
        val s="Take the train."
        assertSame(s,oneLine(s))
    }
}
