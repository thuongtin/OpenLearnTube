package org.openlearntube

import android.os.SystemClock
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.sign

/*
 * Scrolling that never reads the semantics tree on the instrumentation thread.
 *
 * Compose's performScrollToNode and performScrollTo walk semantics children and parents on the
 * test thread (androidx.compose.ui.test Actions.kt: matchDescendant and scrollToNode, unchanged
 * on androidx-main as of 2026-12). Each step builds nodes from LayoutNode.collapsedSemantics,
 * which reads through the owner's SnapshotStateObserver. When the UI thread recomposes or
 * measures at the same moment, for example right after a tab change or a study mode toggle,
 * the test dies with "Detected multithreaded access to SnapshotStateObserver" instead of a
 * readable failure. Node lookup through onAllNodes already runs on the UI thread, so these
 * helpers only fetch nodes that way and do every tree walk and scroll inside runOnUiThread.
 */

/** Test tag of the lesson transcript list. */
internal const val LESSON_LIST = "lesson-list"

private const val TIMEOUT_MS = 15_000L
// A scroll counts as finished once its position holds this long. Windows driven by real frames,
// such as the hard-space phases, run the scroll animation outside waitForIdle.
private const val SETTLE_MS = 200L

/**
 * Waits until exactly one node matches [matcher] and returns it. A tab change or a study toggle
 * can leave zero or two matching lists for a frame, and fetchSemanticsNode on a miss prints the
 * tree off the UI thread.
 */
internal fun ComposeTestRule.soleNode(matcher: SemanticsMatcher): SemanticsNodeInteraction {
    sole(matcher)
    return onNode(matcher)
}

private fun ComposeTestRule.sole(matcher: SemanticsMatcher): SemanticsNode {
    var node: SemanticsNode? = null
    waitUntil(TIMEOUT_MS) {
        node = onAllNodes(matcher).fetchSemanticsNodes().singleOrNull()
        node != null
    }
    return checkNotNull(node)
}

/**
 * Scrolls the one list matching [list] until a node matching [target] is placed inside it and
 * in view, paging from the top like performScrollToNode when the target is not composed yet.
 */
internal fun ComposeTestRule.scrollListTo(list: SemanticsMatcher, target: SemanticsMatcher) {
    var rewound = false
    val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
    while (SystemClock.uptimeMillis() < deadline) {
        waitForIdle()
        val node = sole(list)
        when (runOnUiThread { node.pageTowards(target, rewound) }) {
            Step.InView -> return
            Step.Rewound -> rewound = true
            Step.Moved -> Unit
            Step.AtEnd -> throw AssertionError("No node matching ${target.description} in ${list.description}")
        }
        awaitSettled(node)
    }
    throw AssertionError("Gave up scrolling ${list.description} to ${target.description}")
}

/**
 * performScrollTo for the one node matching [target], done on the UI thread. A node with no
 * scrolling ancestor, such as an app bar action, is already where it stays.
 */
internal fun ComposeTestRule.bringIntoView(target: SemanticsMatcher) {
    val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
    while (SystemClock.uptimeMillis() < deadline) {
        waitForIdle()
        val node = sole(target)
        val scroller = runOnUiThread { node.scrollingAncestor() } ?: return
        if (runOnUiThread { scroller.revealChild(node) } == Step.InView) return
        awaitSettled(scroller)
    }
    throw AssertionError("Gave up scrolling ${target.description} into view")
}

/** Waits until [scroller] stops moving, or leaves the tree, after a scroll was requested. */
private fun ComposeTestRule.awaitSettled(scroller: SemanticsNode) {
    var last: Float? = null
    var since = SystemClock.uptimeMillis()
    waitUntil(TIMEOUT_MS) {
        val now = SystemClock.uptimeMillis()
        val position = runOnUiThread {
            if (scroller.layoutInfo.isAttached) scroller.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value() else null
        } ?: return@waitUntil true
        if (position != last) {
            last = position
            since = now
        }
        now - since >= SETTLE_MS
    }
}

private enum class Step { InView, Moved, Rewound, AtEnd }

private fun SemanticsNode.scrollingAncestor(): SemanticsNode? {
    var parent = parent
    while (parent != null) {
        if (SemanticsActions.ScrollBy in parent.config) return parent
        parent = parent.parent
    }
    return null
}

private fun SemanticsNode.findPlaced(matcher: SemanticsMatcher): SemanticsNode? {
    for (child in children) {
        if (!child.layoutInfo.isPlaced) continue
        if (matcher.matches(child)) return child
        child.findPlaced(matcher)?.let { return it }
    }
    return null
}

private fun SemanticsNode.pageTowards(target: SemanticsMatcher, rewound: Boolean): Step {
    // The list left the tree after it was fetched: fetch it again on the next step.
    if (!layoutInfo.isAttached) return Step.Moved
    findPlaced(target)?.let { return revealChild(it) }
    val axis = config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
    if (!rewound) {
        if (axis != null && axis.value() > 0f) {
            config.getOrNull(SemanticsActions.ScrollToIndex)?.action?.invoke(0)
                ?: scrollBy(-axis.value())
        }
        return Step.Rewound
    }
    if (axis == null || axis.value() >= axis.maxValue()) return Step.AtEnd
    scrollBy(boundsInRoot.height)
    return Step.Moved
}

/**
 * Scrolls this list by the smaller of the deltas that align either edge of [child] with the
 * visible part of the list, the rule performScrollTo uses. A child taller than the list that
 * already covers it needs no scroll.
 */
private fun SemanticsNode.revealChild(child: SemanticsNode): Step {
    val viewport = boundsInRoot
    val item = Rect(child.positionInRoot, child.size.toSize())
    val top = item.top - viewport.top
    val bottom = item.bottom - viewport.bottom
    val dy = if (sign(top) == sign(bottom)) (if (abs(top) < abs(bottom)) top else bottom) else 0f
    val axis = config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
    val blocked = axis == null || (dy > 0f && axis.value() >= axis.maxValue()) || (dy < 0f && axis.value() <= 0f)
    if (abs(dy) < 1f || blocked) return Step.InView
    scrollBy(if (axis?.reverseScrolling == true) -dy else dy)
    return Step.Moved
}

private fun SemanticsNode.scrollBy(dy: Float) {
    config[SemanticsActions.ScrollBy].action?.invoke(0f, dy)
}
