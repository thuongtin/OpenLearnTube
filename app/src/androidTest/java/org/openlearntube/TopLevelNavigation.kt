package org.openlearntube

import android.view.KeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Test tag of the Thư viện list. A text inside the list is not a stable handle: it leaves the
 * tree once a lazy scroll moves its row out of view.
 */
internal const val LIBRARY_LIST = "library-list"

/** Label of the back button on pages pushed above the four destinations. */
internal const val BACK = "Quay lại"

internal fun tabMatcher(label: String) =
    hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

/**
 * Opens one of the four destinations (Hôm nay, Tìm, Thư viện, Sổ từ).
 *
 * Pushed pages such as Watch, Review and Quiz hide the navigation and offer a back button, and
 * the phone navigation bar steps aside while the keyboard is up. Leave those states the way a
 * learner would, then select the destination.
 */
internal fun ComposeTestRule.openTab(label: String) {
    val tab = tabMatcher(label)
    val back = hasText(BACK) and hasClickAction()
    repeat(6) {
        waitForIdle()
        when {
            onAllNodes(tab).fetchSemanticsNodes().isNotEmpty() -> {
                onNode(tab).performClick()
                waitForIdle()
                return
            }
            onAllNodes(back).fetchSemanticsNodes().isNotEmpty() -> onNode(back).performClick()
            // Only the keyboard can hide the bar on a destination; system Back closes it.
            else -> InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        }
    }
    onNode(tab).performClick()
}

/**
 * Opens the footer's playback menu when the modes are behind it; large text shows them in the page
 * instead. Returns whether a menu was opened and so has to be closed.
 */
internal fun ComposeTestRule.openPlaybackModes():Boolean {
    val menu=hasText(PLAYBACK_MENU_LABEL) and hasClickAction()
    if(onAllNodes(menu).fetchSemanticsNodes().isEmpty()) return false
    onNode(menu).performClick()
    waitForIdle()
    return true
}

/** Closes the menu that [openPlaybackModes] opened. */
internal fun ComposeTestRule.closePlaybackModes(opened:Boolean) {
    if(!opened) return
    InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
    waitForIdle()
}
