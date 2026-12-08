package org.openlearntube

import android.os.Build
import android.os.FileObserver
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.media3.common.C
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class PackViewportUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun await(label: String, timeoutMs: Long = 15_000, probe: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            if (probe()) return
            SystemClock.sleep(50)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw AssertionError("Timed out waiting for $label")
    }

    private class LibraryWindow(private val packageName: String, private val packTitle: String) {
        private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

        private fun nodes(node: AccessibilityNodeInfo, depth: Int = 0): Sequence<AccessibilityNodeInfo> =
            sequence {
                yield(node)
                if (depth < 20) for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { yieldAll(nodes(it, depth + 1)) }
                }
            }

        private fun visible(): List<AccessibilityNodeInfo> {
            if (Build.VERSION.SDK_INT >= 33) automation.clearCache()
            return automation.rootInActiveWindow
                ?.takeIf { it.packageName?.toString() == packageName }
                ?.let { nodes(it).filter { n -> n.isVisibleToUser }.toList() }.orEmpty()
        }

        private fun AccessibilityNodeInfo.hasLabel(label: String) =
            text?.toString() == label || contentDescription?.toString() == label

        fun has(label: String) = visible().count { it.hasLabel(label) } == 1

        private fun button(nodes: List<AccessibilityNodeInfo>, label: String) =
            nodes.filter { it.hasLabel(label) }.mapNotNull { n ->
                generateSequence(n) { it.parent }.take(5).firstOrNull { it.isClickable && it.isVisibleToUser }
            }.distinct().singleOrNull()

        fun tab() = button(visible(), "Thư viện")?.takeIf { it.isEnabled }

        fun row(status: String, enabled: Boolean): AccessibilityNodeInfo? {
            val nodes = visible()
            if (nodes.count { it.hasLabel(packTitle) } != 1 || nodes.count { it.hasLabel(status) } != 1) return null
            return button(nodes, "Học gói")?.takeIf { it.isEnabled == enabled }
        }

        fun packIsOffscreen() = visible().none { it.hasLabel("Học gói") }

        /** Scrolls the library to its end, where the only pack row is the last item. */
        fun scrollToEnd() {
            val forward = AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            val deadline = SystemClock.elapsedRealtime() + 20_000
            do {
                val scroll = visible().singleOrNull { it.isScrollable && it.actionList.any { a -> a.id == forward } } ?: return
                if (scroll.performAction(forward)) SystemClock.sleep(400) else SystemClock.sleep(50)
            } while (SystemClock.elapsedRealtime() < deadline)
            throw AssertionError("The library did not reach its end")
        }

        fun scrollTo(label: String, direction: Int) {
            val deadline = SystemClock.elapsedRealtime() + 20_000
            do {
                val nodes = visible()
                if (nodes.count { it.hasLabel(label) } == 1) return
                val scroll = nodes.singleOrNull { it.isScrollable && it.actionList.any { a -> a.id == direction } }
                if (scroll?.performAction(direction) == true) SystemClock.sleep(400)
                else SystemClock.sleep(50)
            } while (SystemClock.elapsedRealtime() < deadline)
            val labels = visible().mapNotNull { it.text ?: it.contentDescription }.take(20)
            throw AssertionError("Could not scroll to $label, visible fixture labels=$labels")
        }
    }

    private fun composeRoots(view: View): Sequence<RootForTest> = sequence {
        if (view is RootForTest) yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(composeRoots(view.getChildAt(i)))
    }

    private fun semanticsTree(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
        yield(node)
        node.children.forEach { yieldAll(semanticsTree(it)) }
    }

    // Read the existing semantics directly on main; do not ask Compose Test to drive measure/layout.
    private fun capturePackAction(activity: MainActivity, tag: String): () -> Boolean {
        val content = activity.findViewById<View>(android.R.id.content)
        val node = composeRoots(content).flatMap { semanticsTree(it.semanticsOwner.rootSemanticsNode) }
            .single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
        check(SemanticsProperties.Disabled !in node.config)
        return checkNotNull(node.config[SemanticsActions.OnClick].action)
    }

    @Suppress("DEPRECATION") // FileObserver(File,mask) requires API 29.
    @Test fun completedPackValidationSurvivesOffscreenRow() {
        assumeTrue(InstrumentationRegistry.getArguments().containsKey("g4Viewport"))
        check(Build.HARDWARE in setOf("ranchu","goldfish"))
        val ctx=instrumentation.targetContext.applicationContext
        val dao=StudyDb.get(ctx).dao()
        val repo=DownloadRepository(ctx,dao)
        val source=Sample.read(ctx).copy(id="g4-viewport-fixture")
        val historyCount=40
        val pack=runBlocking {
            check(dao.lesson("g4-viewport-0")==null)
            for(i in 0 until historyCount) dao.visit(Lesson("g4-viewport-$i","G4 history $i",0,i.toLong()))
            repo.download(source,"audio",true){}
        }
        val path=File(ctx.noBackupFilesDir,"packs/"+pack.directory)
        val media=AtomicInteger()
        val manifest=AtomicInteger()
        val observer=object:FileObserver(path.absolutePath,FileObserver.OPEN) {
            override fun onEvent(event:Int,path:String?) {
                if(event and FileObserver.OPEN == 0) return
                if(path=="audio")media.incrementAndGet()
                if(path=="lesson.json")manifest.incrementAndGet()
            }
        }
        observer.startWatching()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val title = "${pack.title} · âm thanh"
                val ready = "Sẵn sàng học offline"
                val broken = "Gói hỏng hoặc thiếu file"
                val window = LibraryWindow(ctx.packageName, title)
                val top = "G4 history ${historyCount - 1} · 0s"
                await("Library tab") { window.tab() != null }
                assertTrue(checkNotNull(window.tab()).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                await("latest fixture history") { window.has(top) }

                fun packAtViewport(status: String, enabled: Boolean) {
                    // The pack is the library's last row since the vocabulary moved to its own tab.
                    window.scrollToEnd()
                    await("visible pack $status (enabled=$enabled)") { window.row(status, enabled) != null }
                }

                fun movePackOffscreen() {
                    window.scrollTo(top, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                    assertTrue("The pack action must leave the viewport", window.packIsOffscreen())
                }

                packAtViewport(ready, true)
                Log.i("OLT-PackViewport", "atViewport manifest=${manifest.get()} media=${media.get()}")
                await("initial manifest and media reads", 8_000) { manifest.get() >= 1 && media.get() >= 1 }
                // Wait for prior inotify callbacks before measuring a new viewport.
                SystemClock.sleep(250)
                val before = manifest.get()
                val mediaBefore = media.get()
                movePackOffscreen()
                packAtViewport(ready, true)
                Log.i("OLT-PackViewport", "atViewport manifest=${manifest.get()} media=${media.get()}")
                SystemClock.sleep(250)
                val after = manifest.get()
                val mediaAfter = media.get()
                Log.i("OLT-PackViewport", "manifestBefore=$before manifestAfter=$after mediaBefore=$mediaBefore mediaAfter=$mediaAfter")
                assertEquals("A completed validation should not re-read the exact same manifest on scroll", before, after)
                assertEquals("A completed validation should not re-hash the exact same media on scroll", mediaBefore, mediaAfter)

                observer.stopWatching()
                val audio = File(path, "audio")
                val original = audio.readBytes()
                lateinit var cachedOpen: () -> Boolean
                scenario.onActivity { cachedOpen = capturePackAction(it, "offline-pack-open-audio-${source.id}") }
                audio.writeBytes(byteArrayOf(1, 2, 3))
                // Invoke the exact closure from the ready row, not a fresh accessibility action.
                instrumentation.runOnMainSync { assertTrue(cachedOpen()) }
                await("rejected open message", 10_000) {
                    window.has("Lỗi nguồn hoặc gói bài. Các thẻ đã lưu vẫn còn.")
                }
                assertNull(Playback.activeSource.value)
                // Do not scroll before observing the invalidated visible action.
                await("visible disabled pack following rejected full check", 6_000) {
                    window.row(broken, false) != null
                }
                Log.i("OLT-PackViewport", "rejectedOpenChangedVisibleRow=true withoutScroll=true")
                movePackOffscreen()
                packAtViewport(broken, false)
                movePackOffscreen()
                audio.writeBytes(original)
                packAtViewport(ready, true)
                assertTrue(checkNotNull(window.row(ready, true)).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                await("selected local audio playing") {
                    var playing = false
                    instrumentation.runOnMainSync {
                        val player = Playback.running.value
                        playing = player?.source?.id == source.id && player.source?.audio?.startsWith("file:") == true &&
                            player.engine.isPlaying &&
                            player.engine.currentTracks.groups.any { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                    }
                    playing
                }
                Log.i("OLT-PackViewport", "playbackRecheckedCorruption=true corruptRowDisabled=true restoredPackLocalAudio=true")
            }
        } finally {
            observer.stopWatching()
            runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                repo.remove(pack)
                val db=StudyDb.get(ctx).openHelper.writableDatabase
                for(i in 0 until historyCount) db.execSQL("DELETE FROM Lesson WHERE id=?", arrayOf("g4-viewport-$i"))
            }
        }
    }
}
