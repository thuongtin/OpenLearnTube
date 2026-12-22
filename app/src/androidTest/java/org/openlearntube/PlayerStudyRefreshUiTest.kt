package org.openlearntube

import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test

/** Refresh the HTTP 410 source through the real window while an actual cue owns playback. */
class PlayerStudyRefreshUiTest {
    companion object {
        @JvmStatic @BeforeClass fun optIn() {
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("f1Player"))
            check(Build.HARDWARE in setOf("ranchu", "goldfish"))
        }
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext.applicationContext

    private fun <T> onMain(read: () -> T): T {
        var value: Result<T>? = null
        instrumentation.runOnMainSync { value = runCatching(read) }
        return checkNotNull(value).getOrThrow()
    }

    private fun await(label: String, timeoutMs: Long, check: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        do {
            if (check()) return
            SystemClock.sleep(40)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw AssertionError("Timed out waiting for $label")
    }

    private inner class WatchWindow {
        private val automation = instrumentation.uiAutomation

        private fun visibleNodes(): List<AccessibilityNodeInfo> {
            if (Build.VERSION.SDK_INT >= 33) automation.clearCache()
            val root = automation.rootInActiveWindow ?: return emptyList()
            return if (root.packageName?.toString() == context.packageName) descendants(root).toList()
                else emptyList()
        }

        private fun descendants(node: AccessibilityNodeInfo, depth: Int = 0): Sequence<AccessibilityNodeInfo> = sequence {
            if (node.isVisibleToUser) yield(node)
            if (depth < 20) for (i in 0 until node.childCount) {
                node.getChild(i)?.let { yieldAll(descendants(it, depth + 1)) }
            }
        }

        private fun AccessibilityNodeInfo.hasLabel(label: String) =
            text?.toString() == label || contentDescription?.toString() == label

        fun has(label: String) = visibleNodes().count { it.hasLabel(label) } == 1

        fun click(label: String, scroll: Int = 0) {
            var direction = scroll
            await("Android action $label", 12_000) {
                val visible = visibleNodes()
                val button = visible.asSequence().filter { it.hasLabel(label) }.mapNotNull { node ->
                    generateSequence(node) { it.parent }.take(5)
                        .firstOrNull { it.isClickable && it.isEnabled && it.isVisibleToUser }
                }.distinct().singleOrNull()
                if (button != null) {
                    // Retry observation/scroll only, never dispatch the click twice.
                    assertTrue("Android rejected $label", button.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                    true
                } else {
                    if (direction != 0) {
                        // Enabling study reflows this same list. The old viewport may now
                        // be below the listening controls; search back at the list boundary.
                        val list = visible.singleOrNull { it.isScrollable && it.actionList.any { action -> action.id == direction } }
                        if (list?.performAction(direction) == true) SystemClock.sleep(350)
                        else direction = if (direction == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    }
                    false
                }
            }
        }
    }

    @Test fun refreshExpiredStudyOnceKeepsCue() = refreshExpiredStudyCue(repeat = false)

    @Test fun refreshExpiredStudyLoopKeepsCue() = refreshExpiredStudyCue(repeat = true)

    private fun refreshExpiredStudyCue(repeat: Boolean) {
        val id = "fixture_dd5"
        val cue = Line(3000, 6000, "Can you pick up my ticket?")
        PlayerFixtureOrigin(context).use { expired ->
            PlayerFixtureOrigin(context).use { healthy ->
                expired.mode = 410
                val resolves = AtomicInteger()
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        val desk = Desk(activity.application, resolveSource = { key ->
                            check(key == id)
                            val url = if (resolves.incrementAndGet() == 1) expired.url else healthy.url
                            Sample.read(context).copy(id = key, video = url, audio = null)
                        }) { _, _ -> emptyList() }
                        activity.setContent { App(desk) }
                        desk.open(id, 3200)
                    }
                    val window = WatchWindow()
                    await("Media3 error", 65_000) {
                        onMain { Playback.running.value?.engine?.playerError != null }
                    }
                    await("HTTP 410 label and retry", 12_000) {
                        window.has("Liên kết media không còn khả dụng (HTTP 410).") && window.has("Thử phát lại")
                    }
                    // A short screen has no playback menu: the loop switch is in the scrolling page instead.
                    if (repeat && window.has(PLAYBACK_MENU_LABEL)) window.click(PLAYBACK_MENU_LABEL)
                    window.click(if (repeat) "Lặp câu" else "Nghe câu này", AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                    val player = onMain { requireNotNull(Playback.running.value) }
                    assertEquals(cue, onMain { player.segment })
                    assertNull(onMain { player.cardSample })
                    val engine = onMain { player.engine }
                    // The next cue starts at this one's end, so the sentence stops just short of it.
                    val stop = onMain { CueStop.of(checkNotNull(player.source?.en).lines, cue) }
                    val returned = AtomicInteger()
                    val listener = object : Player.Listener {
                        override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                            if (reason == Player.DISCONTINUITY_REASON_SEEK &&
                                old.positionMs in stop..(stop + 750) &&
                                new.positionMs in cue.start..(cue.start + 100)) {
                                returned.incrementAndGet()
                            }
                        }
                    }
                    val priorGets = expired.requests.get()
                    assertEquals(1, resolves.get())
                    onMain { engine.addListener(listener) }
                    try {
                        window.click("Lấy liên kết phát mới", AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                        await("fresh source playing within the cue", 65_000) {
                            onMain {
                                engine.isPlaying && engine.currentPosition in cue.start until cue.end &&
                                    engine.currentMediaItem?.mediaId == id &&
                                    engine.currentTracks.groups.any { it.isSelected && it.type == C.TRACK_TYPE_AUDIO }
                            }
                        }
                        assertEquals("Fresh media must retain the active learning cue", cue, onMain { player.segment })
                        assertNull(onMain { player.cardSample })
                        if (repeat) {
                            await("two loop seeks", 14_000) { returned.get() >= 2 }
                            assertTrue(onMain { engine.playWhenReady && player.segment == cue })
                        } else {
                            await("pause at the end of the cue", 8_000) {
                                onMain { !engine.playWhenReady && engine.currentPosition >= stop }
                            }
                            val stopped = onMain { engine.currentPosition }
                            assertTrue("Expected the same cue boundary; stopped=$stopped", stopped in stop until cue.end + 250)
                            assertNull(onMain { player.segment })
                            assertEquals(cue, onMain { player.studied })
                        }
                        assertEquals(1, priorGets)
                        assertEquals(priorGets, expired.requests.get())
                        assertEquals(2, resolves.get())
                        assertTrue(healthy.requests.get() > 0)
                        Log.i("OLT-F1", "studyFreshLink repeat=$repeat passes=true oldGets=$priorGets resolves=${resolves.get()} loops=${returned.get()}")
                    } finally {
                        onMain { engine.removeListener(listener); engine.pause() }
                    }
                    expired.healthy()
                    healthy.healthy()
                }
            }
        }
    }
}
