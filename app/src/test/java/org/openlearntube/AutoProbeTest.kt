package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Turning the caption filter on checks only a bounded few of the newest unknown uploads. */
class AutoProbeTest {
    private fun ids(n:Int)=(0 until n).map { "v%010d".format(it) }

    @Test fun aPassTakesTheNewestUntried() =
        assertEquals(ids(12).drop(2).take(AutoProbe.BATCH),AutoProbe.next(ids(12),ids(2).toSet()))

    @Test fun theSessionLimitEndsBackgroundChecks() {
        val tried=HashSet<String>()
        var passes=0
        while(true) {
            val pass=AutoProbe.next(ids(100),tried)
            if(pass.isEmpty()) break
            tried+=pass; passes++
        }
        assertEquals(AutoProbe.SESSION_LIMIT,tried.size)
        assertEquals((AutoProbe.SESSION_LIMIT+AutoProbe.BATCH-1)/AutoProbe.BATCH,passes)
    }

    @Test fun aPassIsBoundedNewestFirstAndNeverRepeats() { runBlocking {
        val id=Arb.int(0..40).map { "v%010d".format(it) }
        checkAll(Arb.list(id,0..40),Arb.set(id,0..35)) { unknown,tried ->
            val pass=AutoProbe.next(unknown,tried)
            assertTrue(pass.size<=AutoProbe.BATCH)
            assertTrue(tried.size+pass.size<=maxOf(AutoProbe.SESSION_LIMIT,tried.size))
            assertTrue(pass.none { it in tried })
            assertEquals(pass.distinct(),pass)
            // Nothing newer is skipped: the pass is the start of what is left, in the list's order.
            val left=unknown.filter { it !in tried }.distinct()
            assertEquals(left.take(pass.size),pass)
            if(pass.size<left.size) assertTrue(pass.size==AutoProbe.BATCH || tried.size+pass.size>=AutoProbe.SESSION_LIMIT)
        }
    } }
}
