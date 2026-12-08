package org.openlearntube

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** IPA under the word chips starts off and, once shown, comes from the bundled dictionary. */
class IpaToggleUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun press(label:String)=button(label).performScrollTo().performClick()

    @Test fun ipaStartsHiddenAndFillsFromTheOnDeviceDictionary() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        press("Học thử bài mẫu cục bộ")
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        press("Bật chế độ Học")
        ui.waitUntil(10000) { ui.onAllNodesWithText("ticket").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(ui.runOnIdle { desk.showIpa })
        button("Ẩn IPA").assertDoesNotExist()
        button("Hiện IPA").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
            .assertHeightIsAtLeast(48.dp)
        press("Hiện IPA")
        assertTrue(ui.runOnIdle { desk.showIpa })
        // The sentence words are common dictionary entries, so at least one gets an IPA line.
        ui.waitUntil(15000) { ui.runOnIdle { desk.wordIpa.isNotEmpty() } }
        button("ticket").assertHeightIsAtLeast(48.dp)
        press("Ẩn IPA")
        assertFalse(ui.runOnIdle { desk.showIpa })
        button("Hiện IPA").assertExists()
        // Hiding the lyrics hides the IPA control with them.
        press("Ẩn lời")
        button("Hiện IPA").assertDoesNotExist()
        press("Hiện lời")
        button("Hiện IPA").assertExists()
    }
}
