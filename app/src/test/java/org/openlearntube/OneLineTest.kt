package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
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
    private val breaks=listOf('\n','\r','\u2028','\u2029','\u000B','\u000C','\u0085')
    private val text=Arb.list(Arb.choice(Arb.char('a'..'z'),Arb.element(listOf(' ','\t','’','.',',')+breaks)),0..80).map { it.joinToString("") }
    private val word=Arb.list(Arb.element("abcxyz’.,-".toList()),1..8).map { it.joinToString("") }
    // How caption cues join two words: a plain space, or a break with spaces on either side (YouTube cues end lines in " \n").
    private val gap=Arb.element(listOf(" ","\n"," \n","\n ","\r\n"," \r\n ","\t\n","  \n  ","\u2028","\u0085"," \u000C"))
    private val sentence=Arb.list(Arb.bind(word,gap) { w,g -> w to g },1..12)

    @Test fun wordsJoinedAcrossBreaksAreOneSpaceApart() { runBlocking {
        checkAll(sentence) { parts ->
            val source=parts.mapIndexed { i,(w,g) -> if(i==0) w else g+w }.joinToString("")
            val line=OneLine(source)
            assertEquals(parts.joinToString(" ") { it.first },line.text)
            // Every word's span, as a card stores it in the source, lands on the same word.
            var lo=0
            parts.forEachIndexed { i,(w,g) ->
                if(i>0) lo+=g.length
                assertEquals(w,line.text.substring(line.at(lo),line.at(lo+w.length)))
                lo+=w.length
            }
        }
    } }

    @Test fun noBreakIsLeftAndEveryOtherCharacterStaysInOrder() { runBlocking {
        checkAll(text) { s ->
            val line=OneLine(s)
            assertTrue(line.text.none { it in breaks })
            assertEquals(s.filterNot { it.isWhitespace() || it in breaks },line.text.filterNot { it.isWhitespace() })
            s.indices.forEach { i ->
                assertTrue(line.at(i)<=line.at(i+1))
                if(!s[i].isWhitespace() && s[i] !in breaks) assertEquals(s[i],line.text[line.at(i)])
            }
            assertEquals(line.text.length,line.at(s.length))
        }
    } }

    @Test fun aCardSpanKeepsItsWordAcrossTheBreak() {
        val sentence="and they only communicate\ncurrent conditions,"
        val lo=sentence.indexOf("current");val hi=lo+"current".length
        val line=OneLine(sentence)
        assertEquals("and they only communicate current conditions,",line.text)
        assertEquals("current",line.text.substring(line.at(lo),line.at(hi)))
    }

    // The cue that showed a double space on the Pad: a TED-Ed caption line ends in a space before its break.
    @Test fun aSpaceBeforeTheBreakLeavesOneSpace() {
        val sentence="and they only communicate \ncurrent conditions,"
        val lo=sentence.indexOf("current");val hi=lo+"current".length
        val line=OneLine(sentence)
        assertEquals("and they only communicate current conditions,",line.text)
        assertEquals("current",line.text.substring(line.at(lo),line.at(hi)))
        val c=sentence.indexOf("communicate")
        assertEquals("communicate",line.text.substring(line.at(c),line.at(c+"communicate".length)))
    }

    @Test fun aSentenceWithoutBreaksIsReturnedAsIs() {
        val s="Take  the train."
        assertSame(s,oneLine(s))
    }
}
