package org.openlearntube

import android.content.Context
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/** A caption job keeps the CPU awake while it runs, with the screen off and nothing playing, and never after. */
@RunWith(AndroidJUnit4::class) class CaptionWakeTest {
    private val ctx get()=ApplicationProvider.getApplicationContext<Context>()

    @Test fun theLockIsHeldWhileTheJobRunsAndReleasedAfter() { runBlocking {
        var held:PowerManager.WakeLock?=null
        val result=awake(ctx) { lock -> held=lock; assertTrue(checkNotNull(lock).isHeld); 7 }
        assertTrue(result==7)
        assertFalse(checkNotNull(held).isHeld)
    } }

    @Test fun aFailedJobReleasesTheLock() { runBlocking {
        var held:PowerManager.WakeLock?=null
        try {
            awake(ctx) { lock -> held=lock; error("runner failed") }
            fail("the failure is passed on")
        } catch(e:IllegalStateException) { }
        assertFalse(checkNotNull(held).isHeld)
    } }

    @Test fun aCancelledJobReleasesTheLock() { runBlocking {
        val started=CompletableDeferred<PowerManager.WakeLock>()
        val job=async { awake(ctx) { lock -> started.complete(checkNotNull(lock)); awaitCancellation() } }
        val lock=started.await()
        assertTrue(lock.isHeld)
        job.cancel()
        job.join()
        assertFalse(lock.isHeld)
    } }
}
