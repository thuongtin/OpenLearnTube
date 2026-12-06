package org.openlearntube

import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class PackDigestCancellationTest {
    @Test fun cancelAfterLargeRegularFileDigestHasStarted() = runBlocking {
        val inst = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("oltDigest") == "1")
        check(Build.HARDWARE in setOf("ranchu", "goldfish") && Build.VERSION.SDK_INT == 36)
        val ctx = inst.targetContext
        val repo = DownloadRepository(ctx, StudyDb.get(ctx).dao())
        val dao = StudyDb.get(ctx).dao()
        val sample = Sample.read(ctx)
        val source = sample.copy(id="digest-cancel-large")
        val pack = repo.download(source,"audio",true) {}
        val root = File(ctx.noBackupFilesDir, "packs/${pack.directory}")
        val audio = File(root,"audio")
        val manifest = File(root,"lesson.json")
        val mediaPath = audio.canonicalPath
        val original = audio.readBytes()
        val originalManifest = manifest.readText()
        val stage = AtomicBoolean()
        val total = 256L * 1024 * 1024
        val chunk = ByteArray(64 * 1024)
        var checkJob: Job? = null
        try {
            // A top-level large free box preserves the valid sample MP4 and gives a sparse regular file.
            RandomAccessFile(audio,"rw").use {
                it.seek(original.size.toLong())
                it.writeInt(total.toInt())
                it.writeInt(0x66726565)
                it.setLength(original.size + total)
            }
            val digest = MessageDigest.getInstance("SHA-256")
            audio.inputStream().use {
                while (true) {
                    val n = it.read(chunk)
                    if(n<0) break
                    digest.update(chunk,0,n)
                }
            }
            val expected = digest.digest().joinToString("") { "%02x".format(it) }
            val paddedManifest = JSONObject(originalManifest).put("audio",expected).toString()
            manifest.writeText(paddedManifest)
            val active = launch(Dispatchers.IO) {
                repo.open(pack)
                stage.set(true)
            }.also { checkJob = it }
            val totalFile = audio.length()
            val cursor = withTimeout(10_000) {
                var position: Long?
                do {
                    position = hashCursor(mediaPath, totalFile)
                    if(position==null) {
                        assertFalse("Digest finished before a large media read was observed", active.isCompleted)
                        delay(1)
                    }
                } while(position==null)
                position
            }
            val t0 = SystemClock.elapsedRealtime()
            active.cancelAndJoin()
            val delta = SystemClock.elapsedRealtime() - t0
            Log.i("OLT-Digest","cancelAtBytes=$cursor fileBytes=$totalFile settledMs=$delta openReturned=${stage.get()}")
            assertEquals(paddedManifest,manifest.readText())
            assertEquals(totalFile,audio.length())
            assertEquals(listOf(pack),dao.forId(source.id))
            assertFalse("Canceled pack validation still read to EOF and returned a Video",stage.get())
            assertTrue(active.isCancelled)
        } finally {
            withContext(NonCancellable) {
                checkJob?.cancelAndJoin()
                audio.writeBytes(original)
                manifest.writeText(originalManifest)
                val reopened = repo.open(pack)
                assertTrue(reopened.audio!!.startsWith("file:"))
                Log.i("OLT-Digest","originalPackStillOpens=true originalBytes=${original.size}")
                repo.remove(pack)
            }
        }
    }

    private fun hashCursor(mediaPath: String, total: Long): Long? =
        File("/proc/self/fd").list().orEmpty().firstNotNullOfOrNull { fd ->
            try {
                if(android.system.Os.readlink("/proc/self/fd/$fd")!=mediaPath) null
                else File("/proc/self/fdinfo/$fd").useLines { lines ->
                    lines.firstOrNull { it.startsWith("pos:") }?.substringAfter(':')?.trim()?.toLongOrNull()
                }?.takeIf { it in 1024L*1024..total/4 && it%65536==0L }
            } catch (_: android.system.ErrnoException) { null }
              catch (_: java.io.IOException) { null }
        }
}
