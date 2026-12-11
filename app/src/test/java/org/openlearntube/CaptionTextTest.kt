package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionTextTest {
    private fun heard(vararg words:String,start:Long=0,step:Long=400)=
        words.mapIndexed { i,w -> HeardWord(w,start+i*step,start+i*step+step-50) }

    private fun tokenCount(text:String)=tokens.findAll(text).count()

    @Test fun matchedWordsTakeTheHeardTimes() {
        val line=Line(0,2_000,"We went to the market")
        val out=WordAlign.align(listOf(line),heard("We","went","to","the","market."))
        assertEquals(listOf(0L,400L,800L,1_200L,1_600L),out.single().words.map { it.start })
    }

    @Test fun aMissingWordIsSpreadBetweenItsNeighbours() {
        val line=Line(0,2_000,"We went to the big market")
        val out=WordAlign.align(listOf(line),heard("We","went","to","the","market"))
        val w=out.single().words
        assertEquals(6,w.size)
        assertEquals(1_200L,w[3].start)
        assertTrue(w[4].start in 1_200L..1_600L)
        assertEquals(1_600L,w[5].start)
    }

    @Test fun rollingAutomaticCuesKeepTheirWordsBeforeTheNextCue() {
        // YouTube's automatic cues stay up while the next one is said, ending where the one after starts.
        val lines=listOf(Line(0,4_000,"we went to the market"),Line(2_000,6_000,"and bought bread"),Line(4_000,6_500,"then home"))
        // The recognizer missed "market".
        val said=heard("we","went","to","the",step=400)+heard("and","bought","bread",start=2_000)+heard("then","home",start=4_000)
        val out=WordAlign.align(lines,said)
        val first=out[0].words
        assertEquals(5,first.size)
        assertTrue("market spread before the next cue: ${first[4]}",first[4].start in 1_550L until 2_000L)
        assertTrue(first.all { it.end<=2_000L })
        assertEquals(listOf(2_000L,2_400L,2_800L),out[1].words.map { it.start })
        assertTrue(out[1].words.last().end<=4_000L)
        // The last cue has no next one and keeps its own end.
        assertEquals(6_500L,out[2].words.last().end)
    }

    @Test fun storedTimingPastTheNextCueIsSpreadBeforeIt() {
        val lines=listOf(Line(0,4_000,"we went to the market"),Line(2_000,6_000,"and bought bread"),Line(4_000,6_500,"then home"))
        // An earlier alignment spread the missed "market" up to the caption's end, past the next cue's start.
        val old=listOf(lines[0].copy(words=listOf(WordTime(0,400),WordTime(400,800),WordTime(800,1_200),WordTime(1_200,1_550),WordTime(1_550,4_000))),
            lines[1].copy(words=listOf(WordTime(2_000,2_400),WordTime(2_400,2_800),WordTime(2_800,3_150))),lines[2])
        val out=WordAlign.withinSpeech(old)
        assertEquals(old[0].words.take(4).map { it.start },out[0].words.take(4).map { it.start })
        assertTrue(out[0].words.all { it.end<=2_000L })
        assertTrue(out[0].words[4].start in 1_550L until 2_000L)
        // Timing already inside each cue's speech is left alone.
        assertEquals(old.drop(1),out.drop(1))
        val said=heard("we","went","to","the",step=400)+heard("and","bought","bread",start=2_000)+heard("then","home",start=4_000)
        val aligned=WordAlign.align(lines,said)
        assertEquals(aligned,WordAlign.withinSpeech(aligned))
    }

    @Test fun theWordRunningOverTheNextCueSharesTheRestOfTheSpeech() {
        val lines=listOf(Line(0,4_000,"we went to town"),Line(1_600,5_000,"next"))
        val old=listOf(lines[0].copy(words=listOf(WordTime(0,400),WordTime(400,800),WordTime(800,1_866),WordTime(1_866,4_000))),lines[1])
        val words=WordAlign.withinSpeech(old)[0].words
        assertEquals(listOf(0L,400L,800L),words.take(3).map { it.start })
        // Both "to" and "town" get a turn before the next cue starts at 1600.
        assertTrue(words.zipWithNext().all { (a,b) -> a.start<b.start })
        assertTrue(words.last().start<1_600L && words.all { it.end<=1_600L })
    }

    @Test fun aCrossingFirstWordKeepsItsLeadIn() {
        val lines=listOf(Line(0,2_800,"Well"),Line(1_200,4_000,"then"))
        val old=listOf(lines[0].copy(words=listOf(WordTime(350,2_800))),lines[1])
        assertEquals(listOf(WordTime(350,1_200)),WordAlign.withinSpeech(old)[0].words)
    }

    @Test fun storedWordsAllPastTheNextCueAreSpreadOverItsSpeech() {
        val lines=listOf(Line(0,4_000,"one two"),Line(1_000,5_000,"three"))
        val old=listOf(lines[0].copy(words=listOf(WordTime(2_000,3_000),WordTime(3_000,4_000))),lines[1])
        val words=WordAlign.withinSpeech(old)[0].words
        assertEquals(0L,words[0].start)
        assertTrue(words.all { it.start>=0L && it.end<=1_000L })
        assertTrue(words[0].start<=words[1].start)
    }

    @Test fun spellingVariantsStillMatch() {
        val line=Line(0,1_600,"The colour of the centre")
        val out=WordAlign.align(listOf(line),heard("The","color","of","the","center"))
        assertEquals(listOf(0L,400L,800L,1_200L,1_600L).take(5),out.single().words.map { it.start })
    }

    @Test fun aCueNobodySaidGetsNoTiming() {
        val line=Line(0,2_000,"Completely different words here")
        val out=WordAlign.align(listOf(line),heard("We","went","to","the","market"))
        assertTrue(out.single().words.isEmpty())
    }

    @Test fun captionTimesThatAreSlightlyOffStillAlign() {
        val lines=listOf(Line(0,1_000,"Hello there"),Line(1_000,2_400,"general Kenobi"))
        // Speech runs 600 ms later than the captions say.
        val out=WordAlign.align(lines,heard("Hello","there","general","Kenobi",start=600))
        assertEquals(2,out[0].words.size)
        assertEquals(600L,out[0].words[0].start)
        assertEquals(1_400L,out[1].words[0].start)
        assertEquals(1_800L,out[1].words[1].start)
    }

    @Test fun aRepeatedPhraseGoesToTheSayingNearestEachCue() {
        val lines=listOf(Line(0,1_000,"Hello there"),Line(1_000,2_000,"Hello there"))
        val out=WordAlign.align(lines,heard("Hello","there","Hello","there",step=500))
        assertEquals(listOf(0L,500L),out[0].words.map { it.start })
        assertEquals(listOf(1_000L,1_500L),out[1].words.map { it.start })
    }

    @Test fun alignedTimesStayInsideTheCueAndInOrder() { runBlocking {
        val vocab=listOf("the","a","cat","sat","on","mat","dog","ran","far","away","and","then")
        checkAll(200,Arb.list(Arb.element(vocab),1..12),Arb.list(Arb.element(vocab),0..20),Arb.long(0L..5_000L),Arb.int(-1_500..1_500)) { said,captioned,start,shift ->
            val words=said.mapIndexed { i,w -> HeardWord(w,start+shift+i*300L,start+shift+i*300L+250) }.filter { it.start>=0 }
            val line=Line(start,start+captioned.size*300L+300,captioned.joinToString(" "))
            val out=WordAlign.align(listOf(line),words).single()
            if(out.words.isNotEmpty()) {
                assertEquals(tokenCount(line.text),out.words.size)
                var last=line.start
                for(w in out.words) {
                    assertTrue(w.start>=last && w.end>=w.start && w.end<=line.end)
                    last=w.start
                }
            }
        }
    } }

    @Test fun sentencesBecomeCues() {
        val lines=CaptionSentences.build(heard("Hello","world.","How","are","you?","Fine."))
        assertEquals(listOf("Hello world.","How are you?","Fine."),lines.map { it.text })
        assertEquals(listOf(2,3,1),lines.map { it.words.size })
        assertEquals(800L,lines[1].start)
    }

    @Test fun abbreviationsDoNotEndASentence() {
        val lines=CaptionSentences.build(heard("Mr.","Smith","lives","in","the","U.S.","now."))
        assertEquals(listOf("Mr. Smith lives in the U.S. now."),lines.map { it.text })
        assertEquals(tokenCount(lines.single().text),lines.single().words.size)
    }

    @Test fun aLongPauseEndsACue() {
        val words=heard("so","we","waited")+heard("and","nothing","happened.",start=4_000)
        assertEquals(listOf("so we waited","and nothing happened."),CaptionSentences.build(words).map { it.text })
    }

    @Test fun longSentencesSplitAtACommaAndStayShort() {
        val text="This is a very long sentence that keeps going, and then it goes on and on for much longer than anyone would like to read at once.".split(" ")
        val lines=CaptionSentences.build(heard(*text.toTypedArray(),step=600))
        assertTrue(lines.size>=2)
        assertTrue(lines.first().text.endsWith("going,"))
        assertTrue(lines.all { it.end-it.start<=CaptionSentences.MAX })
        assertEquals(text.joinToString(" "),lines.joinToString(" ") { it.text })
    }

    @Test fun aWindowCutInRunningSpeechIsRepaired() {
        val words=heard("we","went","to","the","store.","The","store","was","closed.","So","we","left.")
        // The recognizer put a full stop on "went" and capitalised "To" at a window edge at 800 ms.
        val broken=words.toMutableList().also {
            it[1]=it[1].copy(text="went.")
            it[2]=it[2].copy(text="To")
        }
        val fixed=CaptionSentences.repairCuts(broken+heard("to","go.",start=5_000),listOf(800L))
        assertEquals("went",fixed[1].text)
        assertEquals("to",fixed[2].text)
    }

    @Test fun repairsKeepNamesAndRealSentenceEnds() {
        val names=heard("I","met","Anna.","Anna","is","kind.","She","said","Anna","twice.")
        assertEquals(names,CaptionSentences.repairCuts(names,listOf(1_200L)))
        // A real pause at the cut is a real sentence end.
        val paused=heard("it","rained.")+heard("The","end.",start=1_500)+heard("the","last",start=3_000)
        assertEquals(paused,CaptionSentences.repairCuts(paused,listOf(1_500L)))
    }

    @Test fun builtCuesAreOrderedWithOneTimePerToken() { runBlocking {
        val vocab=listOf("the","cat.","sat,","on","mat?","Dr.","U.S.","well-known","don't","3.5","now!")
        checkAll(200,Arb.list(Arb.element(vocab),0..60),Arb.list(Arb.long(50L..2_500L),60..60)) { said,gaps ->
            var t=0L
            val words=said.mapIndexed { i,w -> val s=t+gaps[i]; t=s+200; HeardWord(w,s,s+180) }
            val lines=CaptionSentences.build(words)
            var last=0L
            for(l in lines) {
                assertTrue(l.start>=last && l.end>l.start)
                assertEquals(tokenCount(l.text),l.words.size)
                assertTrue(l.words.all { it.start>=l.start && it.end<=l.end })
                last=l.end
            }
            assertEquals(said.joinToString(" "),lines.joinToString(" ") { it.text })
        }
    } }

    @Test fun theSpokenWordFollowsTheClockWithinItsCue() {
        val line=Line(1_000,3_000,"so we waited",listOf(WordTime(1_000,1_400),WordTime(1_400,2_000),WordTime(2_200,2_900)))
        assertEquals(-1,spokenWord(line,999))
        assertEquals(0,spokenWord(line,1_000))
        assertEquals(1,spokenWord(line,1_400))
        // A short gap between words keeps the last word lit instead of blinking off.
        assertEquals(1,spokenWord(line,2_100))
        assertEquals(2,spokenWord(line,2_200))
        assertEquals(2,spokenWord(line,2_899))
        assertEquals(2,spokenWord(line,2_950))
        assertEquals(-1,spokenWord(line,3_000))
        assertEquals(-1,spokenWord(line.copy(words=emptyList()),1_500))
        assertEquals(-1,spokenWord(null,1_500))
    }

    @Test fun aLongPauseDarkensTheLastWord() {
        val line=Line(0,5_000,"wait now",listOf(WordTime(0,500),WordTime(2_000,2_400)))
        assertEquals(0,spokenWord(line,500+SPOKEN_HOLD_MS-1))
        assertEquals(-1,spokenWord(line,500+SPOKEN_HOLD_MS))
        assertEquals(-1,spokenWord(line,1_999))
        assertEquals(1,spokenWord(line,2_000))
        assertEquals(-1,spokenWord(line,2_400+SPOKEN_HOLD_MS))
    }

    @Test fun aPauseInsideABuiltCaptionDarkensTheWordBeforeIt() {
        // Shorter than a sentence break, so both words stay in one caption.
        val line=CaptionSentences.build(listOf(HeardWord("wait",0,500),HeardWord("now.",1_500,1_800))).single()
        assertEquals("wait now.",line.text)
        assertEquals(0,spokenWord(line,500+SPOKEN_HOLD_MS-1))
        assertEquals(-1,spokenWord(line,1_200))
        assertEquals(1,spokenWord(line,1_500))
    }

    @Test fun theSpokenWordIsTheLastStartedOneAtEveryTime() {
        val r=kotlin.random.Random(11)
        repeat(300) {
            var t=r.nextLong(0,2_000); val start=t
            val words=List(r.nextInt(1,12)) {
                val s=t+r.nextLong(0,600); val e=s+r.nextLong(0,700); t=e; WordTime(s,e)
            }
            val line=Line(start,t+r.nextLong(1,1_000),"w ".repeat(words.size).trim(),words)
            var time=start-50
            while(time<line.end+50) {
                val got=spokenWord(line,time)
                val last=words.indexOfLast { it.start<=time }
                val want=if(time<line.start || time>=line.end || last<0 || time>=words[last].end+SPOKEN_HOLD_MS) -1 else last
                assertEquals("t=$time",want,got)
                time+=7
            }
        }
    }

    @Test fun cuesMatchWhateverTheirWordTiming() {
        val plain=listOf(Line(0,1_000,"a b"),Line(1_000,2_000,"c"))
        val timed=listOf(plain[0].copy(words=listOf(WordTime(0,500),WordTime(500,1_000))),plain[1])
        assertTrue(sameCues(plain,timed))
        assertEquals(timed[0],timed.sameCue(plain[0]))
        assertEquals(null,timed.sameCue(Line(0,1_000,"a c")))
        assertTrue(!sameCues(plain,timed.take(1)))
    }
}
