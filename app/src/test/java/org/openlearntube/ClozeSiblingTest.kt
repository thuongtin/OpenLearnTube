package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ClozeSiblingTest {
    private val clip="and they only communicate current conditions"
    private fun card(id:Long,sentence:String,word:String,from:Int=0):Card {
        val lo=sentence.indexOf(word,from)
        return Card(id=id,source="v",title="t",start=0,end=1000,sentence=sentence,lo=lo,hi=lo+word.length,gloss="g",createdDay=0)
    }

    @Test fun twoCardsFromOneSentenceNeverGiveEachOtherAway() {
        val communicate=card(1,clip,"communicate")
        val current=card(2,clip,"current")
        val cards=listOf(communicate,current)
        assertEquals("and they only […] … conditions",communicate.cloze(cards))
        assertEquals("and they only … […] conditions",current.cloze(cards))
        // On its own, a card keeps the prompt it always had.
        assertEquals("and they only communicate […] conditions",current.cloze())
        assertEquals(current.cloze(),current.cloze(listOf(current)))
    }

    @Test fun otherSentencesAndTheSameSpanAreLeftAlone() {
        val current=card(2,clip,"current")
        val elsewhere=card(3,"we communicate daily","communicate")
        // A second card for the very same span (another meaning) is the answer itself.
        val twin=current.copy(id=4,gloss="other")
        assertEquals(current.cloze(),current.cloze(listOf(current,elsewhere,twin)))
    }

    @Test fun phrasesAroundOrBesideTheAnswerAreCoveredWhereVisible() {
        val s="can you pick up my ticket"
        val pick=card(1,s,"pick")
        val pickUp=card(2,s,"pick up")
        val upMy=card(3,s,"up my")
        // The phrase around the answer still hides the word the blank leaves.
        assertEquals("can you […] … my ticket",pick.cloze(listOf(pick,pickUp)))
        assertEquals("can you […] my ticket",pickUp.cloze(listOf(pick,pickUp)))
        // Overlapping covers merge into one mark.
        assertEquals("can you … […]",card(4,s,"ticket").cloze(listOf(pickUp,upMy)))
        // A cover that no longer fits the sentence is ignored rather than crashing the prompt.
        assertEquals(pick.cloze(),clozePrompt(s,pick.lo,pick.hi,listOf(40 until 50,-3 until 2)))
    }

    @Test fun repeatsOfACoveredWordAreCoveredToo() {
        val s="current news and current events"
        val news=card(1,s,"news")
        val current=card(2,s,"current")
        assertEquals("… […] and … events",news.cloze(listOf(news,current)))
    }

    private val vocab=listOf("the","rules","we","current","communicate","pick","up","only","they","news")

    /** Any saved single word stays hidden in every other card's prompt; unsaved words all stay. */
    @Test fun noSavedWordShowsInAnotherCardsPrompt() { runBlocking {
        val sentences=arbitrary {
            val words=Arb.list(Arb.element(vocab),2..9).bind()
            val saved=Arb.list(Arb.int(0 until words.size),1..4).bind().distinct()
            words to saved
        }
        checkAll(1000,PropTestConfig(seed=20261209),sentences) { (words,saved) ->
            val sentence=words.joinToString(" ")
            val starts=words.runningFold(0) { at,w -> at+w.length+1 }
            val cards=saved.mapIndexed { n,i -> Card(id=n+1L,source="v",title="t",start=0,end=1,sentence=sentence,
                lo=starts[i],hi=starts[i]+words[i].length,gloss="g",createdDay=0) }
            val hiddenWords=saved.map { words[it] }.toSet()
            for(c in cards) {
                val prompt=c.cloze(cards)
                val shown=tokens.findAll(prompt).map { it.value }.toList()
                assertTrue("$sentence -> $prompt",shown.none { it in hiddenWords })
                assertEquals("$sentence -> $prompt",words.filterNot { it in hiddenWords },shown)
                assertTrue(prompt.contains(CLOZE_BLANK))
            }
        }
    } }
}
