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

    @Test fun closingSentenceStaysAfterTheMediaEnds() {
        // The sample lesson ends at 9.0 s, exactly where its last sentence ends.
        assertNull(Transcript.shown(lesson,9000,ended=false))
        assertEquals(c,Transcript.shown(lesson,9000,ended=true))
        assertEquals(c,Transcript.shown(lesson,9500,ended=true))
    }

    @Test fun playingOrPausedFollowsThePlayhead() {
        assertEquals(b,Transcript.shown(lesson,4500,ended=false))
        assertEquals(b,Transcript.shown(lesson,4500,ended=true))
        // A gap before the first sentence has nothing heard yet, even at the end of a short media.
        assertNull(Transcript.shown(listOf(Line(2000,3000,"late")),1000,ended=true))
        assertNull(Transcript.shown(emptyList(),1000,ended=true))
    }

    @Test fun shownIsTheActiveLineOrTheLastHeardOneOnlyAfterTheEnd() { runBlocking {
        val line=Arb.long(0L..20_000L)
        val lines=Arb.list(Arb.int(0..12),0..8).map { seeds ->
            seeds.mapIndexed { i,len -> Line(i*1000L+len*137L,i*1000L+len*137L+1+len*500L,"l$i") }.sortedBy { it.start }
        }
        checkAll(PropTestConfig(seed=20261209),lines,line) { ls,time ->
            val active=Transcript.active(ls,time)
            assertEquals(active,Transcript.shown(ls,time,ended=false))
            val ended=Transcript.shown(ls,time,ended=true)
            if(active!=null) assertEquals(active,ended)
            else assertEquals(Transcript.around(ls,time).first,ended)
            // Whatever the card shows after the end was really heard: it started at or before the playhead.
            if(ended!=null) assertTrue(ended.start<=time)
        }
    } }
}
