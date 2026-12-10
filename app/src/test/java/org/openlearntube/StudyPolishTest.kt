package org.openlearntube

import androidx.media3.common.Player
import io.kotest.property.Arb
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyPolishTest {
    @Test fun onlyAPlainConfirmationOnTheLessonFloats() {
        assertTrue(floatsOverPage("watch",error=false,offline=false,hasRetry=false))
        assertFalse(floatsOverPage("watch",error=true,offline=false,hasRetry=false))
        assertFalse(floatsOverPage("watch",error=false,offline=true,hasRetry=false))
        assertFalse(floatsOverPage("watch",error=false,offline=false,hasRetry=true))
        for(page in listOf("home","library","vocab","review","quiz","search","channels","channel"))
            assertFalse(page,floatsOverPage(page,error=false,offline=false,hasRetry=false))
    }

    @Test fun aLessonNotInThePlayerShowsItsStoredStop() { runBlocking {
        checkAll(Arb.long(0L..10_000_000L),Arb.long(0L..10_000_000L),Arb.boolean()) { stored,now,playing ->
            assertEquals("Dừng ở ${clock(stored)}",resumeLine("a",stored,null))
            assertEquals("Dừng ở ${clock(stored)}",resumeLine("a",stored,LiveStop("b",now,playing)))
        }
    } }

    @Test fun theLessonInThePlayerShowsWhereItIsNow() { runBlocking {
        checkAll(Arb.long(0L..10_000_000L),Arb.long(0L..10_000_000L)) { stored,now ->
            assertEquals("Đang phát · ${clock(now)}",resumeLine("a",stored,LiveStop("a",now,true)))
            assertEquals("Dừng ở ${clock(now)}",resumeLine("a",stored,LiveStop("a",now,false)))
        }
    } }

    /** The strip says what Today's resume line would say for the open lesson, and only "open" before it knows the place. */
    @Test fun stripSaysWhetherTheOpenLessonPlays() { runBlocking {
        checkAll(Arb.long(0L..10_000_000L),Arb.boolean()) { now,playing ->
            assertEquals(resumeLine("a",0,LiveStop("a",now,playing)),stripLine(now,playing))
        }
        checkAll(Arb.long(Long.MIN_VALUE..-1L),Arb.boolean()) { unknown,playing ->
            assertEquals("Đang mở",stripLine(unknown,playing))
        }
    } }

    /**
     * U9: Today drops the resume card only when the strip shows the same lesson, continuing it would not
     * start over, its player has not failed (continuing is what finds a fresh link), and no pack saved
     * meanwhile waits for it (continuing is what opens the pack).
     */
    @Test fun resumeCardRepeatsTheStripOnlyForTheLiveUnfinishedLesson() { runBlocking {
        val ids=listOf("a","b")
        checkAll(Arb.element(ids),Arb.element(ids+listOf<String?>(null)),Arb.element(ids),Arb.boolean(),Arb.boolean(),Arb.boolean(),Arb.boolean(),Arb.boolean(),Arb.long(0L..10_000_000L)) {
            lesson,open,loaded,ended,failed,playing,pack,cue,now ->
            val live=LiveStop(loaded,now,playing,ended,failed)
            assertEquals(open==lesson && loaded==lesson && !ended && !failed && !pack && !cue,resumeRepeatsStrip(lesson,open,live,pack,cue))
            assertFalse(resumeRepeatsStrip(lesson,open,null,pack,cue))
        }
    } }

    /** A play tap acts without a failure, and after one only when the lesson's own retry would. */
    @Test fun aPlayTapAfterAFailureFollowsTheRetryPolicy() { runBlocking {
        checkAll(Arb.boolean(),Arb.boolean(),Arb.boolean(),Arb.boolean(),Arb.boolean()) { failed,busy,owns,denied,retry ->
            var asked=false
            val allowed=playTapAllowed(failed,busy,owns,denied) { asked=true;retry }
            assertEquals(!failed || (!busy && owns && !denied && retry),allowed)
            // The retry policy reads the failed source, so it is only asked once the player still holds one.
            if(!failed || busy || !owns || denied) assertFalse(asked)
        }
    } }

    @Test fun playingMeansPlayRequestedAndNotEndedOrSuppressed() { runBlocking {
        val states=listOf(Player.STATE_IDLE,Player.STATE_BUFFERING,Player.STATE_READY,Player.STATE_ENDED)
        val reasons=listOf(Player.PLAYBACK_SUPPRESSION_REASON_NONE,Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
            Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_OUTPUT)
        checkAll(Arb.boolean(),Arb.element(states),Arb.element(reasons)) { wanted,state,reason ->
            val moving=wanted && reason==Player.PLAYBACK_SUPPRESSION_REASON_NONE && (state==Player.STATE_READY || state==Player.STATE_BUFFERING)
            assertEquals(moving,playingNow(wanted,state,reason))
        }
        // A call holding audio focus keeps play requested and the player ready, but nothing plays.
        assertFalse(playingNow(true,Player.STATE_READY,Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS))
        assertTrue(playingNow(true,Player.STATE_BUFFERING))
        assertFalse(playingNow(true,Player.STATE_ENDED))
        assertFalse(playingNow(false,Player.STATE_READY))
    } }
}
