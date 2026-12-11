package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CueStopTest {
    private fun ttml(vararg cues:String)=
        """<?xml version="1.0" encoding="utf-8" ?><tt xmlns="http://www.w3.org/ns/ttml"><body><div>${cues.joinToString("")}</div></body></tt>"""

    // The first cues of YouTube's automatic captions for W4efXMKy_4Y, as NewPipe fetches them:
    // each cue stays up while the next is said and ends where the one after that starts.
    private val auto=Transcript.parse(ttml(
        """<p begin="00:00:00.719" end="00:00:05.839">English Leap Podcast</p>""",
        """<p begin="00:00:02.480" end="00:00:08.400">&gt;&gt; from Speak English with Claus. [music]</p>""",
        """<p begin="00:00:05.839" end="00:00:11.200">Hey, hey, English learners. Welcome back</p>""",
        """<p begin="00:00:08.400" end="00:00:13.519">to the English Leap Podcast, your cozy</p>""",
        """<p begin="00:00:11.200" end="00:00:15.759">place to learn easy English through real</p>""",
    ))

    // Hand-made TED-Ed captions for hrISPUpa3sc: cues that end exactly where the next one starts.
    private val manual=Transcript.parse(ttml(
        """<p begin="00:00:20.349" end="00:00:24.645">racing to be the fastest<br/>to cover 800 kilometers.</p>""",
        """<p begin="00:00:24.812" end="00:00:25.813">The twist?</p>""",
        """<p begin="00:00:25.813" end="00:00:29.317">They weren’t running,<br/>but walking to the finish line.</p>""",
        """<p begin="00:00:29.734" end="00:00:33.196">This event, known then as pedestrianism,</p>""",
    ))

    @Test fun automaticCaptionsStopBeforeTheNextLineIsSaid() {
        // Before: "English Leap Podcast" played to 5.839 s, through all of the next line.
        assertEquals(2_480L-CueStop.GUARD_MS,CueStop.of(auto,auto[0]))
        assertEquals(5_839L-CueStop.GUARD_MS,CueStop.of(auto,auto[1]))
        assertEquals(2_480L,CueStop.speechEnd(auto,auto[0]))
        // The last cue has nothing after it to cut into.
        assertEquals(auto.last().end,CueStop.of(auto,auto.last()))
    }

    @Test fun abuttingCuesStopShortOfTheNextFirstWord() {
        assertEquals(25_813L-CueStop.GUARD_MS,CueStop.of(manual,manual[1]))
        assertEquals(25_813L,CueStop.speechEnd(manual,manual[1]))
        // A gap before the next cue is silence: the cue keeps its own end.
        assertEquals(24_645L,CueStop.of(manual,manual[0]))
        assertEquals(29_317L,CueStop.of(manual,manual[2]))
    }

    @Test fun aShortCueIsNotCutByTheGuard() {
        val lines=listOf(Line(1_000,1_500,"Yes."),Line(1_300,3_000,"No, not at all."))
        assertEquals(1_300L,CueStop.of(lines,lines[0]))
    }

    @Test fun cuesStartingTogetherStopAtTheNextLaterStart() {
        val lines=listOf(Line(1_000,4_000,"Top line"),Line(1_000,4_000,"Bottom line"),Line(3_000,6_000,"Next"))
        assertEquals(3_000L-CueStop.GUARD_MS,CueStop.of(lines,lines[0]))
        assertEquals(3_000L-CueStop.GUARD_MS,CueStop.of(lines,lines[1]))
    }

    @Test fun aCueFromOtherCaptionsKeepsItsEnd() {
        // A card saved before the lesson's captions changed: its sentence is no cue of the new track.
        val card=Line(2_480,8_400,"from Speak English with Claus.")
        assertEquals(8_400L,CueStop.of(auto,card))
        assertEquals(8_400L,CueStop.of(emptyList(),card))
    }

    @Test fun everyStopEndsInsideItsCueAndBeforeTheNextStart() {
        val random=Random(7)
        repeat(500) {
            var t=random.nextLong(0,5_000)
            val lines=List(random.nextInt(1,30)) {
                val start=t
                t+=random.nextLong(0,3_000)
                // Ends before, at, or well past the next start, as hand-made and automatic captions do.
                Line(start,start+random.nextLong(1,6_000),"cue $it")
            }.sortedBy { it.start }
            for((i,line) in lines.withIndex()) {
                val stop=CueStop.of(lines,line)
                val next=lines.drop(i+1).firstOrNull { it.start>line.start }
                assertTrue(stop>line.start && stop<=line.end)
                assertTrue(stop<=CueStop.speechEnd(lines,line))
                if(next!=null) {
                    assertTrue(stop<=next.start)
                    if(next.start-CueStop.GUARD_MS-line.start>=CueStop.MIN_HEARD_MS) assertTrue(stop<=next.start-CueStop.GUARD_MS)
                    else assertTrue(stop>=minOf(line.end,next.start))
                } else assertEquals(line.end,stop)
            }
        }
    }
}
