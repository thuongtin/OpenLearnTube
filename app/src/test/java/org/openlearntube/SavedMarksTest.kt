package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SavedMarksTest {
    private fun card(sentence:String,word:String,from:Int=0):Card {
        val lo=sentence.indexOf(word,from)
        return Card(source="v",title="t",start=0,end=1000,sentence=sentence,lo=lo,hi=lo+word.length,gloss="g",createdDay=0)
    }

    @Test fun theSavedWordIsMarkedInItsOwnLine() {
        val line="Can you pick up my ticket?"
        assertEquals(setOf(5),savedWordIndices(line,listOf(card(line,"ticket"))))
        assertEquals(setOf(2,3),savedWordIndices(line,listOf(card(line,"pick up"))))
        assertEquals(emptySet<Int>(),savedWordIndices(line,emptyList()))
    }

    @Test fun aSavedWordIsMarkedWhereverItIsSpelledTheSame() {
        val saved=card("Can you pick up my ticket?","ticket")
        val phrase=card("Please pick up the phone.","pick up")
        assertEquals(setOf(1,3),savedWordIndices("A Ticket? No ticket.",listOf(saved)))
        // Case, apostrophe style and a subtitle line break do not change the word.
        val dont=card("I don't know.","don't")
        assertEquals(setOf(1,2,3),savedWordIndices("We don’t\nPICK up here.",listOf(dont,phrase)))
        // A phrase is marked only where all its words are, and a word inside another word is not.
        assertEquals(emptySet<Int>(),savedWordIndices("Pick it up; tickets please.",listOf(saved,phrase)))
    }

    @Test fun anOldSpanThatIsNotAWordStillMarksTheWordsItTouches() {
        val line="Well, the tickets are here."
        // Saved before spans snapped to words: "ckets ar".
        val partial=card(line,"ckets ar")
        assertEquals(setOf(2,3),savedWordIndices(line,listOf(partial)))
        // The same saved text in another line is not a word there, so nothing is marked.
        assertEquals(emptySet<Int>(),savedWordIndices("The tickets are gone.",listOf(partial)))
        // A broken span from an older import marks nothing and does not crash.
        val broken=Card(source="v",title="t",start=0,end=1,sentence=line,lo=40,hi=45,gloss="g",createdDay=0)
        assertEquals(emptySet<Int>(),savedWordIndices(line,listOf(broken)))
    }

    @Test fun marksAreExactlyTheSavedWordsInAnyLine() = runBlocking<Unit> {
        val vocabulary=listOf("ticket","Ticket","train","time","on","the","don't","don’t")
        checkAll(300,Arb.list(Arb.element(vocabulary),1..10),Arb.list(Arb.int(0..9),0..3)) { words,picks ->
            val line=words.joinToString(" ")+"."
            val starts=words.runningFold(0) { at,w -> at+w.length+1 }
            val cards=picks.filter { it<words.size }.map { i ->
                Card(source="v",title="t",start=0,end=1,sentence=line,lo=starts[i],hi=starts[i]+words[i].length,gloss="g",createdDay=0)
            }
            val spelled=cards.map { normalizeStudyText(it.word()) }.toSet()
            val expected=words.indices.filter { normalizeStudyText(words[it]) in spelled }.toSet()
            assertEquals(expected,savedWordIndices(line,cards))
            // Every index is a word of the line.
            assertTrue(savedWordIndices(line,cards).all { it in words.indices })
        }
    }
}
