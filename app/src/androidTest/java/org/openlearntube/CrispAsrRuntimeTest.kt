package org.openlearntube

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The packaged runner starts on this device: the installer extracted it, Android lets the app
 * execute it from nativeLibraryDir, its shared libraries resolve, and ggml finds a CPU variant
 * the device supports. CI runs this on x86_64 emulators; local runs cover arm64.
 */
@RunWith(AndroidJUnit4::class) class CrispAsrRuntimeTest {
    private val ctx get()=ApplicationProvider.getApplicationContext<Context>()

    @Test fun packagedRunnerStartsAndReportsThePinnedCommit()=runBlocking {
        val asr=CrispAsr(File(ctx.applicationInfo.nativeLibraryDir))
        assertTrue("runner missing from ${ctx.applicationInfo.nativeLibraryDir}",asr.available)
        val work=File(ctx.cacheDir,"asr-version").apply { mkdirs() }
        try {
            val banner=asr.version(work)
            assertTrue(banner,"e6724282" in banner)
            assertTrue(banner,"ggml backends : cpu" in banner)
        } finally {
            work.deleteRecursively()
        }
    }
}
