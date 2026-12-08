package org.openlearntube.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** A restored scroll state with the offset it must reach once the page has its final size. */
private class KeptScroll(val state: ScrollState, var target: Int)

private val KeptScrollSaver = Saver<KeptScroll, Int>(
    // A restore that has not landed yet saves its target, not the clamped offset.
    save = { maxOf(it.state.value, it.target) },
    restore = { KeptScroll(ScrollState(it), it) },
)

/**
 * Like rememberScrollState, but a recreated page returns to its saved offset.
 *
 * Edge to edge, the first frame after recreation is laid out before the window insets arrive.
 * The taller viewport lowers the maximum offset, ScrollState clamps the restored value to it,
 * and the clamp sticks once the insets shrink the viewport again. This state scrolls back to
 * the saved offset when the content can hold it, unless the reader scrolls first.
 */
@Composable fun rememberKeptScrollState(): ScrollState {
    val kept = rememberSaveable(saver = KeptScrollSaver) { KeptScroll(ScrollState(0), 0) }
    LaunchedEffect(kept) {
        val target = kept.target
        if (target <= 0) return@LaunchedEffect
        withTimeoutOrNull(RESTORE_WINDOW_MS) {
            snapshotFlow { kept.state.isScrollInProgress || kept.state.maxValue in target..<Int.MAX_VALUE }.first { it }
            if (!kept.state.isScrollInProgress && kept.state.value < target) kept.state.scrollTo(target)
        }
        kept.target = 0
    }
    return kept.state
}

private const val RESTORE_WINDOW_MS = 2_000L
