package org.openlearntube

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class PackChecksTest {
    private val pack=OfflinePack(source="fixture",kind="audio",directory="fixture-dir",title="Fixture")
    private val video=pack.copy(kind="video",directory="video-dir")
    private val stamp=listOf(PackFileStamp(true,100,1))
    private val changed=listOf(PackFileStamp(true,101,2))

    @Test fun ownerKeepsWorkAcrossViewportExitAndPublishesOnlyVisibleVerdicts()=runBlocking {
        withTimeout(5000) {
            val stamps=AtomicInteger()
            val reads=AtomicInteger()
            val readStarted=CompletableDeferred<Unit>()
            val finishRead=CompletableDeferred<Unit>()
            val checks=PackChecks(this,{ stamps.incrementAndGet();stamp }) { p,_->
                assertEquals(pack,p)
                reads.incrementAndGet()
                readStarted.complete(Unit)
                finishRead.await()
                true
            }
            checks.setVisible(setOf(pack))
            readStarted.await()
            assertTrue(checks.ready.value.isEmpty())
            checks.setVisible(emptySet())
            checks.setVisible(setOf(pack))
            checks.setVisible(setOf(pack))
            finishRead.complete(Unit)
            assertEquals(mapOf(pack to true),checks.ready.first { it[pack]==true })
            assertEquals(1,reads.get())
            assertEquals(2,stamps.get())
            checks.setVisible(emptySet())
            assertTrue(checks.ready.value.isEmpty())
            checks.setVisible(setOf(pack))
            assertTrue(checks.ready.first{it[pack]==true}.containsKey(pack))
            assertEquals(1,reads.get())
            assertEquals(3,stamps.get())
            checks.setVisible(emptySet())
        }
    }

    @Test fun rejectingOpenAndChangingFilesCannotPublishTheOlderValidity()=runBlocking {
        withTimeout(5000) {
            val current=AtomicReference(stamp)
            val reads=AtomicInteger()
            val firstStarted=CompletableDeferred<Unit>()
            val finishOld=CompletableDeferred<Unit>()
            val checks=PackChecks(this,{current.get()}) { _,fingerprint->
                when(reads.incrementAndGet()){
                    1->{firstStarted.complete(Unit);finishOld.await();true}
                    2->throw IllegalStateException("Bad fixture")
                    else->fingerprint==changed
                }
            }
            checks.setVisible(setOf(pack))
            firstStarted.await()
            checks.invalidate(pack)
            assertEquals(mapOf(pack to false),checks.ready.first { it[pack]==false })
            finishOld.complete(Unit)
            assertEquals(mapOf(pack to false),checks.ready.value)
            checks.setVisible(emptySet())
            current.set(changed)
            checks.setVisible(setOf(pack))
            assertNull(checks.ready.value[pack])
            assertEquals(mapOf(pack to true),checks.ready.first { it[pack]==true })
            assertEquals(3,reads.get())
            checks.setVisible(emptySet())
        }
    }

    @Test fun twoFastResultsReachTheOwnerAndNeverValidateAnUnseenPack()=runBlocking {
        withTimeout(5000) {
            val readCount=AtomicInteger()
            val checks=PackChecks(this,{stamp}) { p,_ ->
                readCount.incrementAndGet()
                p==pack
            }
            assertTrue(checks.ready.value.isEmpty())
            assertEquals(0,readCount.get())
            checks.setVisible(setOf(pack,video))
            assertEquals(mapOf(pack to true,video to false),checks.ready.first { it.size==2 })
            assertEquals(2,readCount.get())
            checks.setVisible(setOf(video))
            assertEquals(mapOf(video to false), checks.ready.value)
            checks.setVisible(emptySet())
        }
    }

    @Test fun cancellingBeforeStampDoesNotBlockReentry()=runBlocking {
        withTimeout(5000) {
            val stamps=AtomicInteger()
            val first=CompletableDeferred<Unit>()
            val cancelled=CompletableDeferred<Unit>()
            val checks=PackChecks(this,{
                if(stamps.incrementAndGet()==1){
                    first.complete(Unit)
                    try { awaitCancellation() } finally { cancelled.complete(Unit) }
                }
                stamp
            }) { _,_-> true }
            checks.setVisible(setOf(pack))
            first.await()
            checks.setVisible(emptySet())
            cancelled.await()
            checks.setVisible(setOf(pack))
            assertEquals(mapOf(pack to true),checks.ready.first { it.size==1 })
            assertEquals(2,stamps.get())
            checks.setVisible(emptySet())
        }
    }
    @Test fun droppingTheOwnerCancelsAStillRunningDigest()=runBlocking {
        withTimeout(5000) {
            val entered=CompletableDeferred<Unit>()
            val cancelled=CompletableDeferred<Unit>()
            val checks=PackChecks(this,{stamp}) { _,_->
                entered.complete(Unit)
                try { awaitCancellation() } finally { cancelled.complete(Unit) }
            }
            checks.setVisible(setOf(pack))
            entered.await()
            checks.close()
            cancelled.await()
            assertTrue(checks.ready.value.isEmpty())
        }
    }
}
