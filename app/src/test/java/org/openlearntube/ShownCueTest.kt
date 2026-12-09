package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShownCueTest {
    private val a=Line(0,3000,"I learn a new word.")
    private val b=Line(3000,6000,"Can you pick up my ticket?")
    private val c=Line(6000,9000,"The train is on time.")
    private val lesson=listOf(a,b,c)

    @Test fun closingSentenceStaysOnceThePlayheadPassesIt() {
        // The sample lesson ends at 9.0 s, exactly where its last sentence ends. The playhead can reach
        // that end a moment before the player reports the ended state, so the card must not wait for it.
        assertEquals(c,Transcript.shown(lesson,9000))
        // A real video often runs on after its last sentence, such as closing music.
        assertEquals(c,Transcript.shown(lesson,9500))
        assertEquals(c,Transcript.shown(lesson,600_000))
    }

    @Test fun playheadAndGapsBeforeTheEnd() {
        assertEquals(b,Transcript.shown(lesson,4500))
        // A gap between sentences still shows none.
        assertNull(Transcript.shown(listOf(Line(0,1000,"one"),Line(2000,3000,"two")),1500))
        // Nothing has been heard before the first sentence.
        assertNull(Transcript.shown(listOf(Line(2000,3000,"late")),1000))
        assertNull(Transcript.shown(emptyList(),1000))
        // A long sentence that outlasts a shorter later one is the one heard last.
        val long=Line(0,5000,"long")
        assertEquals(long,Transcript.shown(listOf(long,Line(1000,2000,"short")),6000))
    }

    @Test fun shownIsTheActiveLineOrTheClosingOneAfterTheLast() { runBlocking {
        val line=Arb.long(0L..20_000L)
        val lines=Arb.list(Arb.int(0..12),0..8).map { seeds ->
            seeds.mapIndexed { i,len -> Line(i*1000L+len*137L,i*1000L+len*137L+1+len*500L,"l$i") }.sortedBy { it.start }
        }
        checkAll(PropTestConfig(seed=20261209),lines,line) { ls,time ->
            val active=Transcript.active(ls,time)
            val shown=Transcript.shown(ls,time)
            val (before,after)=Transcript.around(ls,time)
            when {
                active!=null -> assertEquals(active,shown)
                after!=null -> assertNull(shown)
                else -> assertEquals(before,shown)
            }
            // Whatever the card shows was really reached: it started at or before the playhead.
            if(shown!=null) assertTrue(shown.start<=time)
            // Past every sentence, the card is never empty.
            if(ls.isNotEmpty() && ls.all { it.end<=time }) assertTrue(shown!=null)
        }
    } }

    @Test fun aStopPastTheSentenceKeepsCardAndListOnIt() {
        // Listening once to the second sentence stops a moment into the third.
        assertEquals(b,Transcript.card(b,Transcript.shown(lesson,6100)))
        assertEquals(b,Transcript.marked(b,Transcript.active(lesson,6100)))
    }

    @Test fun theListMarksOnlyWhatTheCardShows() { runBlocking {
        val line=Arb.long(0L..20_000L)
        val lines=Arb.list(Arb.int(0..12),0..8).map { seeds ->
            seeds.mapIndexed { i,len -> Line(i*1000L+len*137L,i*1000L+len*137L+1+len*500L,"l$i") }.sortedBy { it.start }
        }
        checkAll(PropTestConfig(seed=20261210),lines,line,Arb.int(-1..8)) { ls,time,pick ->
            val studied=ls.getOrNull(pick)
            val marked=Transcript.marked(studied,Transcript.active(ls,time))
            if(marked!=null) assertEquals(marked,Transcript.card(studied,Transcript.shown(ls,time)))
        }
    } }
}
