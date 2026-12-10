package org.openlearntube

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The caption service really starts in the foreground with the type it asks for. Android 15 and
 * later throw, and the app dies, when a service starts without a type its manifest allows, so a
 * job that reaches its outcome at all proves the promotion was accepted.
 */
@RunWith(AndroidJUnit4::class) class CaptionServiceStartTest {
    private val ctx get()=ApplicationProvider.getApplicationContext<Context>()

    @Test fun aJobStartsTheServiceAndEndsWithAnOutcome() { runBlocking {
        ActivityScenario.launch(MainActivity::class.java).use {
            withTimeout(10_000) { while(CaptionJobs.running) delay(50) }
            val source="service-start-${System.nanoTime()}"
            // No audio behind it: the job fails cleanly once the service has taken it.
            assertTrue(CaptionJobs.start(ctx,CaptionRequest(source,"Fixture","file:///nonexistent/audio.m4a",null)))
            val outcome=withTimeout(30_000) { CaptionJobs.outcomes.first { it.source==source } }
            assertFalse(outcome.ok)
            withTimeout(10_000) { while(CaptionJobs.running) delay(50) }
            Log.i("OLT-CaptionService","sdk=${Build.VERSION.SDK_INT} started=true outcome=\"${outcome.message}\"")
        }
    } }
}
