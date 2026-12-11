package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A Vietnamese track timed against another cut of the video is detected and hidden. */
class TrackSyncTest {
    private data class Timings(val en:List<Line>,val vi:List<Line>)
    // Cue timings, without text, of real manual EN and VI tracks; see the header of the file.
    private val real:Map<String,Timings> by lazy {
        val rows=javaClass.getResourceAsStream("/track-sync/cue-timings.csv")!!.bufferedReader().readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split(',') }
        rows.groupBy { it[0] }.mapValues { (_,r) ->
            fun lines(lang:String)=r.filter { it[1]==lang }.map { Line(it[2].toLong(),it[3].toLong(),"x") }
            Timings(lines("en"),lines("vi"))
        }
    }
    private fun track(lines:List<Line>,lang:String="en",auto:Boolean=false,model:String?=null)=Track(lang,auto,lines,model)
    private fun cuesAt(starts:List<Long>,length:Long=2000)=starts.map { Line(it,it+length,"x") }
    private fun video(id:String,en:Track?,vi:Track?)=Video(id,id,null,null,false,en,vi)

    @Test fun pepperIsOutOfStep() {
        val pepper=real.getValue("aDblEBU41nA")
        assertEquals(73,pepper.en.size); assertEquals(87,pepper.vi.size)
        assertTrue(TrackSync.misaligned(track(pepper.en),track(pepper.vi,"vi")))
    }

    @Test fun everyOtherRealPairKeepsItsVietnameseLine() {
        // JDqpcHGfJ2I is the one other pair a few seconds off (its VI runs 2.8 s early), and is hidden too.
        real.filterKeys { it!="aDblEBU41nA" && it!="JDqpcHGfJ2I" }.forEach { (id,t) ->
            assertFalse(id,TrackSync.misaligned(track(t.en),track(t.vi,"vi")))
            assertTrue(id,TrackSync.agreement(t.en,t.vi)!!>=0.8)
        }
        val early=real.getValue("JDqpcHGfJ2I")
        assertTrue(TrackSync.misaligned(track(early.en),track(early.vi,"vi")))
    }

    @Test fun aSmallLagOnARealTrackStaysShown() {
        real.filterKeys { it!="aDblEBU41nA" && it!="JDqpcHGfJ2I" }.forEach { (id,t) ->
            for(lag in listOf(-1000L,-500L,500L,1000L)) {
                val moved=t.vi.map { it.copy(start=it.start+lag,end=it.end+lag) }
                assertFalse("$id $lag",TrackSync.misaligned(track(t.en),track(moved,"vi")))
            }
        }
    }

    @Test fun mostRealTracksShiftedBySeveralSecondsAreDetected() {
        // A dense track can match English starts by chance, so a shift is not always caught. Measured offline on 61
        // real pairs it caught 43 to 58 of them at every shift from 1.5 s to 20 s. This fixture holds the three
        // densest tracks among its six, where chance matches are likeliest, so it only has to catch two in five.
        val pairs=real.filterKeys { it!="aDblEBU41nA" && it!="JDqpcHGfJ2I" }
        val shifts=listOf(-8000L,-5000L,-3000L,-2000L,2000L,3000L,5000L,8000L)
        val caught=shifts.sumOf { shift -> pairs.count { (_,t) ->
            val moved=t.vi.map { it.copy(start=it.start+shift,end=it.end+shift) }
            TrackSync.misaligned(track(t.en),track(moved,"vi"))
        } }
        assertTrue("caught $caught of ${pairs.size*shifts.size}",caught*5>=pairs.size*shifts.size*2)
    }

    @Test fun jitterWithinHalfASecondNeverTriggers() { runBlocking {
        checkAll(Arb.list(Arb.int(1500..6000),8..120),Arb.list(Arb.int(-500..500),120..120)) { gaps,jitter ->
            val starts=gaps.runningFold(0L) { at,g -> at+g }.dropLast(1)
            val en=cuesAt(starts)
            val vi=en.mapIndexed { i,c -> c.copy(start=c.start+jitter[i],end=c.end+jitter[i]) }
            assertEquals(1.0,TrackSync.agreement(en,vi)!!,0.0)
            assertFalse(TrackSync.misaligned(track(en),track(vi,"vi")))
        }
    } }

    @Test fun aShiftLongerThanTheToleranceTriggersWhenCuesAreFarApart() { runBlocking {
        // Starts at least 4.5 s apart and a shift of 1.5 to 3 s: the nearest start after the shift is over a second away.
        checkAll(Arb.list(Arb.int(4500..9000),8..60),Arb.int(1500..3000),Arb.int(0..1)) { gaps,shift,dir ->
            val starts=gaps.runningFold(10_000L) { at,g -> at+g }.dropLast(1)
            val en=cuesAt(starts,4000)
            val d=if(dir==0) shift else -shift
            val vi=en.map { it.copy(start=it.start+d,end=it.end+d) }
            assertEquals(0.0,TrackSync.agreement(en,vi)!!,0.0)
            assertTrue(TrackSync.misaligned(track(en),track(vi,"vi")))
        }
    } }

    @Test fun tooFewCuesAreNotJudged() {
        val en=cuesAt((0 until TrackSync.MIN_CUES-1).map { it*5000L })
        val vi=cuesAt((0 until 20).map { 100_000L+it*5000L })
        assertNull(TrackSync.agreement(en,vi))
        assertNull(TrackSync.agreement(vi,en.take(3)))
        assertFalse(TrackSync.misaligned(track(en),track(vi,"vi")))
    }

    @Test fun onlyAManualEnglishReferenceIsTrusted() {
        val pepper=real.getValue("aDblEBU41nA")
        val vi=track(pepper.vi,"vi")
        assertTrue(TrackSync.misaligned(track(pepper.en),vi))
        assertFalse(TrackSync.misaligned(track(pepper.en,auto=true),vi))
        assertFalse(TrackSync.misaligned(track(pepper.en,model="cohere"),vi))
        assertFalse(TrackSync.misaligned(track(pepper.en),track(pepper.vi,"vi",auto=true)))
        assertFalse(TrackSync.misaligned(null,vi))
        assertFalse(TrackSync.misaligned(track(pepper.en),null))
    }

    @Test fun theViewHidesTheLineOnceAndTellsTheLearner() {
        val pepper=real.getValue("aDblEBU41nA")
        val bad=video("p",track(pepper.en),track(pepper.vi,"vi"))
        val sync=ViSync()
        assertEquals(ViSync.Outcome(false,announce=true),sync.check(bad,true))
        // Word timing arriving later, or the same video again, neither announces nor hides anything more.
        assertEquals(ViSync.Outcome(false),sync.check(bad,false))
        // The learner turns the line back on: it stays on for this video.
        sync.chose()
        assertEquals(ViSync.Outcome(true),sync.check(bad,true))
    }

    @Test fun aVideoWithMatchingTracksKeepsTheLineAndTheNextVideoRestoresIt() {
        val pepper=real.getValue("aDblEBU41nA"); val fine=real.getValue("Zsc9B3-1kTI")
        val sync=ViSync()
        assertEquals(ViSync.Outcome(false,announce=true),sync.check(video("p",track(pepper.en),track(pepper.vi,"vi")),true))
        assertEquals(ViSync.Outcome(true),sync.check(video("ok",track(fine.en),track(fine.vi,"vi")),false))
        assertEquals(ViSync.Outcome(true),sync.check(video("ok",track(fine.en),track(fine.vi,"vi")),true))
    }

    @Test fun aLineTheLearnerHidAlreadyIsNotAnnouncedOrOverridden() {
        val pepper=real.getValue("aDblEBU41nA"); val fine=real.getValue("Zsc9B3-1kTI")
        val sync=ViSync()
        assertEquals(ViSync.Outcome(false),sync.check(video("p",track(pepper.en),track(pepper.vi,"vi")),false))
        // It was the learner's choice, so the next video does not turn it back on.
        assertEquals(ViSync.Outcome(false),sync.check(video("ok",track(fine.en),track(fine.vi,"vi")),false))
    }

    @Test fun theVerdictWaitsForBothTracks() {
        val pepper=real.getValue("aDblEBU41nA")
        val sync=ViSync()
        assertEquals(ViSync.Outcome(true),sync.check(video("p",track(pepper.en),null),true))
        assertEquals(ViSync.Outcome(false,announce=true),sync.check(video("p",track(pepper.en),track(pepper.vi,"vi")),true))
        assertNotNull(TrackSync.agreement(pepper.en,pepper.vi))
    }

    @Test fun anOfflinePackStillWantsViWhenOnlyTheAutomaticHidingTurnedItOff() {
        val pepper=real.getValue("aDblEBU41nA")
        val sync=ViSync()
        assertTrue(sync.wanted(true))
        assertFalse(sync.wanted(false))
        // Hidden for being out of step: the learner never chose that, so a download keeps the track.
        assertEquals(ViSync.Outcome(false,announce=true),sync.check(video("p",track(pepper.en),track(pepper.vi,"vi")),true))
        assertTrue(sync.wanted(false))
        // Turning it back on and then off again is the learner's own choice and excludes it.
        sync.chose()
        assertFalse(sync.wanted(false))
        assertTrue(sync.wanted(true))
    }
}
