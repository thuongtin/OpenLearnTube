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

    @Test fun playingMeansPlayRequestedAndNotEnded() { runBlocking {
        val states=listOf(Player.STATE_IDLE,Player.STATE_BUFFERING,Player.STATE_READY,Player.STATE_ENDED)
        checkAll(Arb.boolean(),Arb.element(states)) { wanted,state ->
            assertEquals(wanted && (state==Player.STATE_READY || state==Player.STATE_BUFFERING),playingNow(wanted,state))
        }
        assertTrue(playingNow(true,Player.STATE_BUFFERING))
        assertFalse(playingNow(true,Player.STATE_ENDED))
        assertFalse(playingNow(false,Player.STATE_READY))
    } }
}
