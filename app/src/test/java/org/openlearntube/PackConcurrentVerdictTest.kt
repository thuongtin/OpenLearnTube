package org.openlearntube

import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class PackConcurrentVerdictTest {
    @Test fun parallelCompletionRetainsEveryVisibleVerdict() = runBlocking {
        // Match the observed continuation on IO workers in the Compose harness.
        val packs = (1..16).map { n ->
            OfflinePack("fixture-$n", "audio", "dir-$n", "Fixture")
        }.toSet()
        repeat(12) { round ->
            val gate = CyclicBarrier(packs.size)
            val ownerJob = SupervisorJob()
            val scope = CoroutineScope(ownerJob + Dispatchers.Unconfined)
            val checks = PackChecks(scope, { listOf(PackFileStamp(true, 100, 1)) }) { _, _ ->
                gate.await(3, TimeUnit.SECONDS)
                true
            }
            try {
                checks.setVisible(packs)
                // Each visible visit publishes before completion. It may finish before
                // this snapshot, which is fine: its verdict must already be retained.
                withTimeout(6000) { ownerJob.children.toList().joinAll() }
                val snapshot = checks.ready.value
                assertEquals("round=$round visible=${packs.size} published=${snapshot.size}",
                    packs.associateWith { true }, snapshot)
            } finally {
                checks.close()
                scope.cancel()
            }
        }
    }
}
