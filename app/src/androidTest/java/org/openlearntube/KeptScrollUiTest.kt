package org.openlearntube

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.rememberKeptScrollState

/** A recreated page keeps its offset when its first frame is laid out taller than the final one. */
class KeptScrollUiTest {
    @get:Rule val ui = createComposeRule()

    private fun restoredOffset(kept: Boolean): Pair<Int, Int> {
        val restore = StateRestorationTester(ui)
        lateinit var scroll: ScrollState
        restore.setContent { Page(kept) { scroll = it } }
        ui.runOnIdle { runBlocking { scroll.scrollTo(scroll.maxValue) } }
        val before = ui.runOnIdle { scroll.value }
        assertTrue(before > 0)
        restore.emulateSavedInstanceStateRestore()
        ui.waitForIdle()
        return before to ui.runOnIdle { scroll.value }
    }

    @Composable private fun Page(kept: Boolean, expose: (ScrollState) -> Unit) {
        val scroll = if (kept) rememberKeptScrollState() else rememberScrollState()
        expose(scroll)
        // Stand-in for the window insets that reach a recreated activity after its first layout:
        // every new composition lays out one taller frame before its final viewport.
        var insetsArrived by remember { mutableStateOf(false) }
        Box(Modifier.height(if (insetsArrived) 300.dp else 360.dp).onGloballyPositioned { insetsArrived = true }) {
            Column(Modifier.verticalScroll(scroll)) { Spacer(Modifier.height(2000.dp)) }
        }
    }

    @Test fun plainScrollStateLosesTheClampedOffset() {
        val (before, after) = restoredOffset(kept = false)
        assertTrue("The plain state is clamped by the taller first frame: $before -> $after", after < before)
    }

    @Test fun keptScrollStateReturnsToTheSavedOffset() {
        val (before, after) = restoredOffset(kept = true)
        assertEquals(before, after)
    }
}
