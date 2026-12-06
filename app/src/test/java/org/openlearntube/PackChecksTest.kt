package org.openlearntube

import androidx.compose.runtime.State
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class PackChecksTest {
    private val pack=OfflinePack(source="fixture",kind="audio",directory="fixture-dir",title="Fixture")
    private val stamp=listOf(PackFileStamp(true,100,1))
    private suspend fun awaitVerdict(state:State<Boolean?>):Boolean=withTimeout(5000) {
        while(state.value==null) yield()
        checkNotNull(state.value)
    }

    @Test fun libraryPublishesAfterTheObservingRowIsCancelled()=runBlocking {
        withTimeout(8000) {
            val checks=PackChecks(this)
            val attached=CompletableDeferred<State<Boolean?>>()
            val readStarted=CompletableDeferred<Unit>()
            val finishRead=CompletableDeferred<Unit>()
            val row=launch {
                checks.attach(pack,stamp,{ attached.complete(it) }) {
                    readStarted.complete(Unit)
                    finishRead.await()
                    true
                }
                awaitCancellation()
            }
            val verdict=attached.await()
            readStarted.await()
            assertNull(verdict.value)
            checks.attach(pack,stamp,{ assertSame(verdict,it) }) {
                fail("Attach during I/O must not start another validation")
                false
            }
            row.cancelAndJoin()
            assertNull(verdict.value)
            finishRead.complete(Unit)
            assertTrue(awaitVerdict(verdict))
            checks.attach(pack,stamp,{ assertSame(verdict,it) }) {
                fail("Returning row must reuse the completed validation for the same stamp")
                false
            }
        }
    }

    @Test fun rejectedOpenAndChangedStampNeverReuseAnOlderVerdict()=runBlocking {
        withTimeout(8000) {
            val checks=PackChecks(this)
            val first=CompletableDeferred<State<Boolean?>>()
            val finishOld=CompletableDeferred<Unit>()
            checks.attach(pack,stamp,{first.complete(it)}) { finishOld.await();true }
            val old=first.await()
            assertNull(old.value)
            checks.invalidate(pack)
            assertEquals(1,checks.revision(pack))
            val second=CompletableDeferred<State<Boolean?>>()
            checks.attach(pack,stamp,{second.complete(it)}) { throw IllegalStateException("corrupt fixture") }
            val invalid=second.await()
            assertNotSame(old,invalid)
            assertFalse(awaitVerdict(invalid))
            finishOld.complete(Unit)
            assertTrue(awaitVerdict(old))
            checks.attach(pack,stamp,{assertSame(invalid,it)}) {
                fail("Older work must not replace the invalid verdict")
                true
            }
            val changed=CompletableDeferred<State<Boolean?>>()
            checks.attach(pack,listOf(PackFileStamp(true,101,2)),{changed.complete(it)}) { true }
            val restored=changed.await()
            assertNotSame(invalid,restored)
            assertTrue(awaitVerdict(restored))
        }
    }
}
