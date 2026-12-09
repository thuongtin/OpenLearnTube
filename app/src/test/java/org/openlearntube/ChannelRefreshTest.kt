package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class ChannelRefreshTest {
    /** A fake clock that only moves when the pacer pauses. */
    private class Clock { var now=0L }

    private fun page(id:String)=ChannelPage(id,"name $id",null,emptyList())

    @Test fun startsAreSpacedAndBounded() { runBlocking {
        val clock=Clock()
        val starts=Collections.synchronizedList(ArrayList<Long>())
        val running=AtomicInteger(); val peak=AtomicInteger()
        val pacer=Pacer(gapMs=1000,parallel=2,now={ clock.now },pause={ clock.now+=it })
        val ids=(1..7).map { "c$it" }
        val summary=refreshChannels(ids,pacer,fetch={ id ->
            starts+=clock.now
            peak.accumulateAndGet(running.incrementAndGet(),::maxOf)
            withContext(Dispatchers.Default) { Thread.sleep(5) }
            running.decrementAndGet()
            page(id)
        },report={})
        assertEquals(RefreshSummary(7,7,7,0,0,null),summary)
        assertEquals((0 until 7).map { it*1000L },starts.sorted())
        assertTrue(peak.get()<=2)
    } }

    @Test fun firstDenialStopsChannelsNotYetStarted() { runBlocking {
        val denial=SourceDenied(429)
        val fetched=Collections.synchronizedList(ArrayList<String>())
        val reported=Collections.synchronizedList(ArrayList<ChannelOutcome>())
        val pacer=Pacer(gapMs=0,parallel=1)
        val summary=refreshChannels(listOf("a","b","c","d"),pacer,fetch={ id ->
            fetched+=id
            if(id=="b") throw denial
            page(id)
        },report={ reported+=it })
        assertEquals(listOf("a","b"),fetched)
        assertSame(denial,summary.stoppedBy)
        assertEquals(RefreshSummary(2,4,1,0,0,denial),summary)
        assertEquals(listOf(ChannelOutcome.Listed("a",page("a"))),reported)
    } }

    @Test fun aStoppedRefreshDoesNotWaitOutTheGapForSkippedChannels() { runBlocking {
        val clock=Clock()
        val pacer=Pacer(gapMs=60_000,parallel=2,now={ clock.now },pause={ clock.now+=it })
        val summary=refreshChannels((1..50).map { "c$it" },pacer,fetch={ throw UnknownHostException("offline") },report={})
        assertEquals(1,summary.attempted)
        assertTrue(summary.stoppedBy is UnknownHostException)
        // At most one more gap was waited before the stop was seen, not 49 of them.
        assertTrue(clock.now<=60_000)
    } }

    @Test fun unavailableAndBrokenChannelsDoNotStopTheOthers() { runBlocking {
        val broken=IllegalStateException("parse")
        val reported=Collections.synchronizedList(ArrayList<ChannelOutcome>())
        val summary=refreshChannels(listOf("gone","bad","ok","ok"),Pacer(0,1),fetch={ id ->
            when(id) { "gone" -> throw ContentNotAvailableException("terminated"); "bad" -> throw broken; else -> page(id) }
        },report={ reported+=it })
        assertEquals(RefreshSummary(3,3,1,1,1,null),summary)
        assertEquals(listOf(ChannelOutcome.Unavailable("gone"),ChannelOutcome.Failed("bad",broken),ChannelOutcome.Listed("ok",page("ok"))),reported)
    } }

    @Test fun cancellingTheRefreshCancelsWaitingChannels() { runBlocking {
        val started=CompletableDeferred<Unit>()
        val fetched=AtomicInteger()
        val job=async {
            refreshChannels((1..5).map { "c$it" },Pacer(0,1),fetch={ id ->
                fetched.incrementAndGet(); started.complete(Unit); kotlinx.coroutines.awaitCancellation()
            },report={})
        }
        started.await(); job.cancel()
        assertTrue(runCatching { job.await() }.exceptionOrNull() is kotlinx.coroutines.CancellationException)
        assertEquals(1,fetched.get())
    } }

    @Test fun everyChannelIsReportedOnceUnlessTheRefreshStopped() { runBlocking {
        val kinds=Arb.element("ok","gone","bad","denied","offline")
        checkAll(PropTestConfig(seed=20261209,iterations=300),Arb.list(kinds,0..12),Arb.int(1..3)) { plan,parallel ->
            val ids=plan.indices.map { "c$it" }
            val reported=Collections.synchronizedList(ArrayList<String>())
            val summary=refreshChannels(ids,Pacer(0,parallel),fetch={ id ->
                when(plan[id.drop(1).toInt()]) {
                    "gone" -> throw ContentNotAvailableException("gone")
                    "bad" -> throw IllegalStateException("bad")
                    "denied" -> throw SourceDenied(403)
                    "offline" -> throw UnknownHostException("x")
                    else -> page(id)
                }
            },report={ reported+=it.id })
            assertEquals(reported.size,reported.toSet().size)
            assertEquals(summary.listed+summary.unavailable+summary.failed,reported.size)
            if(summary.stoppedBy==null) {
                assertEquals(ids.toSet(),reported.toSet())
                assertTrue(plan.none { it=="denied" || it=="offline" })
            } else assertTrue(summary.attempted>reported.size)
            if(parallel==1 && summary.stoppedBy!=null) {
                // Sequentially, nothing after the first stopping channel is attempted.
                assertEquals(plan.indexOfFirst { it=="denied" || it=="offline" }+1,summary.attempted)
            }
        }
    } }
}
