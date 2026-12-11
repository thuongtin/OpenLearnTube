package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkRefreshPolicyTest {
    private val policy=LinkRefreshPolicy(delays=listOf(1_000L,4_000L),settleMs=60_000L)

    @Test fun backsOffThenStopsForOneLesson() {
        assertEquals(1_000L,policy.next("a",0))
        // The fresh link from the first attempt is denied again soon after.
        assertEquals(4_000L,policy.next("a",2_500))
        assertNull(policy.next("a",8_000))
        // Spent stays spent while denials keep coming close together.
        assertNull(policy.next("a",9_000))
    }

    @Test fun anotherLessonHasItsOwnBudget() {
        policy.next("a",0);policy.next("a",2_000)
        assertNull(policy.next("a",7_000))
        assertEquals(1_000L,policy.next("b",7_500))
    }

    @Test fun aDenialLongAfterTheLastAttemptStartsAgain() {
        policy.next("a",0);policy.next("a",2_000)
        assertNull(policy.next("a",7_000))
        // The last attempt ran at 6 s; the link it got played for longer than the settle time.
        assertNull(policy.next("a",6_000+59_999))
        assertEquals(1_000L,policy.next("a",6_000+60_000))
        assertEquals(4_000L,policy.next("a",6_000+61_500))
    }

    @Test fun settleTimeCountsFromWhenTheAttemptRuns() {
        // The attempt runs after its wait, so the settle time starts there, not at the denial.
        assertEquals(1_000L,policy.next("a",0))
        assertEquals(4_000L,policy.next("a",60_500))
    }

    @Test fun resetForgetsSpentAttempts() {
        policy.next("a",0);policy.next("a",2_000)
        assertNull(policy.next("a",7_000))
        policy.reset()
        assertEquals(1_000L,policy.next("a",7_500))
    }

    @Test fun noAttemptsWithoutDelays() {
        assertNull(LinkRefreshPolicy(delays=emptyList()).next("a",0))
    }
}
