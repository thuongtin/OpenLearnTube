package org.openlearntube

import android.content.ComponentName
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Native window navigation with a resolver that finishes after the requested route changes. */
class SourceNavigationUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext.applicationContext

    private fun <T> onMain(block: () -> T): T {
        var value: Result<T>? = null
        instrumentation.runOnMainSync { value = runCatching(block) }
        return checkNotNull(value).getOrThrow()
    }

    private fun await(label: String, check: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 12_000
        do {
            if (check()) return
            SystemClock.sleep(40)
        } while (SystemClock.elapsedRealtime() < deadline)
        val visible = root()?.let { descendants(it).mapNotNull { node -> node.text?.toString() }.take(16).toList() }
        error("Timed out waiting for $label; visible labels=$visible")
    }

    private fun root(): AccessibilityNodeInfo? {
        val automation = instrumentation.uiAutomation
        if (Build.VERSION.SDK_INT >= 33) automation.clearCache()
        return automation.rootInActiveWindow?.takeIf { it.packageName?.toString() == context.packageName }
    }

    private fun descendants(node: AccessibilityNodeInfo, depth: Int = 0): Sequence<AccessibilityNodeInfo> = sequence {
        if (node.isVisibleToUser) yield(node)
        if (depth < 20) for (i in 0 until node.childCount) {
            node.getChild(i)?.let { yieldAll(descendants(it, depth + 1)) }
        }
    }

    private fun matches(label: String) = root()?.let { descendants(it) }.orEmpty().filter {
        it.text?.toString() == label || it.contentDescription?.toString() == label
    }

    private fun clickTopLevel(label: String) = await("clickable $label tab") {
        val action = matches(label)
            .mapNotNull { node ->
                generateSequence(node) { it.parent }.take(4).firstOrNull { it.isClickable && it.isEnabled }
            }.distinct().singleOrNull() ?: return@await false
        assertTrue("The button must accept the click", action.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        true
    }

    @Test fun backDoesNotOpenTheAbandonedSource() =
        checkNavigation("FixtureNav1", "home") {
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        }

    @Test fun libraryTabDoesNotOpenTheAbandonedSource() =
        checkNavigation("FixtureNav2", "library") { clickTopLevel("Thư viện") }

    @Test fun anOpenThatIsNotAbandonedStillStartsPlayback() =
        checkNavigation("FixtureNav3", "watch", null)

    private fun checkNavigation(id: String, expectedPage: String, leave: (() -> Unit)?) {
        val started = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val sample = Sample.read(context)
        val prior = sample.copy(id = "PriorSource-$id")
        val next = sample.copy(id = id, title = "Resolved fixture")
        // Host the same App in a fresh window. Reusing the singleTask MainActivity
        // can expose its original Desk's semantics while the fixture content attaches.
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            lateinit var desk: Desk
            lateinit var host: ComponentActivity
            lateinit var connection: ListenableFuture<MediaController>
            scenario.onActivity { activity ->
                host = activity
                val token = SessionToken(context, ComponentName(context, Playback::class.java))
                connection = MediaController.Builder(context, token).buildAsync()
                desk = Desk(activity.application, resolveSource = { requested ->
                    check(requested == id)
                    started.countDown()
                    check(finish.await(25, TimeUnit.SECONDS))
                    next
                }) { _, _ -> emptyList() }
                activity.setContent { App(desk) }
            }
            try {
                connection.get(15, TimeUnit.SECONDS)
                await("the fixture window and its service") {
                    onMain { host.hasWindowFocus() && Playback.running.value != null } && root() != null
                }
                val service = onMain { checkNotNull(Playback.running.value) }
                clickTopLevel("Tìm")
                await("the search window before opening") {
                    onMain { desk.page == "search" } && matches("Tìm video").any()
                }
                onMain { service.open(prior, 250) }
                await("the original media playing") { onMain { service.source === prior && service.engine.isPlaying } }
                val job = onMain {
                    val scope = checkNotNull(desk.viewModelScope.coroutineContext[Job])
                    val before = scope.children.toSet()
                    desk.open(id)
                    scope.children.single { it !in before }
                }
                assertTrue("The delayed resolver was entered", started.await(8, TimeUnit.SECONDS))
                if (leave != null) {
                    leave()
                    await("navigation to $expectedPage") { onMain { desk.page == expectedPage } }
                }
                finish.countDown()
                runBlocking { withTimeout(10_000) { job.join() } }
                val stored = runBlocking { desk.dao.lesson(id) }
                val actual = onMain {
                    listOf(desk.page, service.source?.id, service.engine.playWhenReady, desk.busy, desk.retry == null)
                }
                Log.i("OLT-SourceNav", "route=${actual[0]} previous=${actual[1] == prior.id} " +
                    "playing=${actual[2]} busy=${actual[3]} retryCleared=${actual[4]} history=${stored != null}")
                assertEquals(listOf(expectedPage, if (leave == null) id else prior.id, true, false, true), actual)
                if (leave == null) assertEquals(id, stored?.id) else assertNull(stored)
            } finally {
                finish.countDown()
                onMain {
                    desk.viewModelScope.cancel()
                    Playback.running.value?.engine?.pause()
                    MediaController.releaseFuture(connection)
                }
            }
        }
    }
}
