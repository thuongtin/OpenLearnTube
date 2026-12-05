package org.openlearntube

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class LookupRequestOwnershipTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val app get()=instrumentation.targetContext.applicationContext as Application
    private val cue=Line(3000,6000,"pick up")
    private val entry=Entry("fixture meaning","","","")

    private fun <T> main(block:()->T):T {
        var result:Result<T>?=null
        instrumentation.runOnMainSync { result=runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }

    @Test fun canceledLookupDoesNotMarkReplacementReady() {
        val first=CompletableDeferred<List<Entry>>()
        val current=CompletableDeferred<List<Entry>>()
        val firstStarted=CountDownLatch(1)
        val currentStarted=CountDownLatch(1)
        val firstReturnedToMain=CountDownLatch(1)
        val allowCanceledIoToReturn=CompletableDeferred<Unit>()
        val desk=main { Desk(app) { _,term ->
            when(term) {
                "pick" -> try {
                    withContext(Dispatchers.IO) {
                        firstStarted.countDown()
                        try { first.await() }
                        finally { withContext(NonCancellable) { allowCanceledIoToReturn.await() } }
                    }
                } finally {
                    firstReturnedToMain.countDown()
                }
                "pick up" -> withContext(Dispatchers.IO) { currentStarted.countDown();current.await() }
                else -> error("Unexpected fixture term")
            }
        } }
        try {
            main {
                desk.selection=Selection(cue,0,0,3000,false)
                desk.adjust(0,0)
            }
            assertTrue("First lookup reached its controlled suspension",firstStarted.await(5,TimeUnit.SECONDS))
            main { desk.adjust(0,1) }
            assertTrue("Replacement reached its controlled suspension",currentStarted.await(5,TimeUnit.SECONDS))
            allowCanceledIoToReturn.complete(Unit)
            assertTrue("Cancelled IO reached its finally on main",firstReturnedToMain.await(5,TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()
            assertTrue("Cancelled lookup must not end the pending replacement",main { desk.lookupBusy })
            assertEquals(emptyList<Entry>(),main { desk.entries })
            current.complete(listOf(entry))
            val deadline=android.os.SystemClock.uptimeMillis()+5_000
            while(main { desk.entries.isEmpty() } && android.os.SystemClock.uptimeMillis()<deadline) {
                Thread.sleep(10)
            }
            assertEquals(listOf(entry),main { desk.entries })
            assertEquals(entry.gloss,main { desk.gloss })
            assertFalse("Only the replacement completion clears pending state",main { desk.lookupBusy })
        } finally {
            allowCanceledIoToReturn.complete(Unit);current.cancel();first.cancel()
            main { desk.closeLookup(false);desk.viewModelScope.cancel() }
        }
    }

    @Test fun singleLookupKeepsPendingStateUntilItCompletes() {
        val result=CompletableDeferred<List<Entry>>()
        val started=CountDownLatch(1)
        val desk=main { Desk(app) { _,_ -> started.countDown();result.await() } }
        try {
            main {
                desk.selection=Selection(cue,0,0,3000,false)
                desk.adjust(0,0)
            }
            assertTrue(started.await(5,TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()
            assertTrue(main { desk.lookupBusy })
            result.complete(emptyList())
            instrumentation.waitForIdleSync()
            assertFalse(main { desk.lookupBusy })
            assertEquals(emptyList<Entry>(),main { desk.entries })
        } finally {
            result.cancel()
            main { desk.closeLookup(false);desk.viewModelScope.cancel() }
        }
    }
}
