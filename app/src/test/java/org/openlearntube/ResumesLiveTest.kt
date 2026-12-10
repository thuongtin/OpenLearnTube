package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reopening a lesson continues from the live player only when the player holds that lesson. */
class ResumesLiveTest {
    @Test fun theLoadedLessonContinuesLive() = assertTrue(resumesLive("a","a",ended=false,sample=false))

    @Test fun aCardSentenceHeardInPlaceDoesNotMoveTheResumePoint() =
        // The lesson stopped at 1:12; a saved card's sentence from 1:39 then played in place.
        assertFalse(resumesLive("a","a",ended=false,sample=true))

    @Test fun onlyTheLoadedUnfinishedLessonContinuesLive() { runBlocking {
        val ids=Arb.element("a","b","c")
        checkAll(ids.orNull(),ids,Arb.boolean(),Arb.boolean()) { loaded,id,ended,sample ->
            assertEquals(loaded==id && !ended && !sample,resumesLive(loaded,id,ended,sample))
        }
    } }

    @Test fun aCardSentenceHeardToTheEndIsNoFinishedLesson() =
        assertFalse(restartsCompleted("a","a",ended=true,sample=true))

    @Test fun onlyTheLoadedLessonHeardToTheEndStartsOver() { runBlocking {
        val ids=Arb.element("a","b","c")
        checkAll(ids.orNull(),ids,Arb.boolean(),Arb.boolean()) { loaded,id,ended,sample ->
            assertEquals(loaded==id && ended && !sample,restartsCompleted(loaded,id,ended,sample))
            // Starting over and continuing live never both apply.
            assertFalse(restartsCompleted(loaded,id,ended,sample) && resumesLive(loaded,id,ended,sample))
        }
    } }
}
