package org.openlearntube

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The navigation frame adapts to the window without losing page state or a destination. */
class AdaptiveFrameUiTest {
    @get:Rule val ui=createComposeRule()
    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val tab=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Tab)

    private var focus:FocusManager?=null

    private fun host(width:Dp,height:Dp):Pair<Desk,(Dp)->Unit> {
        lateinit var desk:Desk
        ui.runOnUiThread { desk=Desk(app) }
        var frameWidth by mutableStateOf(width)
        // Anchor the frame at the top start: a frame wider than the screen still shows its rail.
        ui.setContent { Box(Modifier.wrapContentSize(Alignment.TopStart,unbounded=true).requiredSize(frameWidth,height)) {
            focus=LocalFocusManager.current
            App(desk)
        } }
        return desk to { w -> frameWidth=w }
    }

    @Test fun crossingCompactWidthKeepsThePageState() {
        val (desk,resize)=host(400.dp,700.dp)
        ui.onNode(hasText("Sổ từ") and tab).performClick()
        ui.runOnIdle { assertEquals("vocab",desk.page) }
        val filter=hasSetTextAction()
        ui.onNode(filter).performTextInput("ticket")
        // The bar steps aside while the keyboard is open; close it to see the frame.
        ui.runOnIdle { checkNotNull(focus).clearFocus(force=true) }
        ui.waitUntil(5_000) { ui.onAllNodesWithTag("navigation-bar").fetchSemanticsNodes().size==1 }
        ui.onNodeWithTag("navigation-bar").assertExists()
        // Bar to rail, rail to bar, and bar to the expanded rail.
        for((width,frame) in listOf(700.dp to "navigation-rail",400.dp to "navigation-bar",900.dp to "navigation-rail")) {
            resize(width)
            // A keyboard that a busy guest shows late still steps the bar aside for a moment.
            ui.waitUntil(5_000) { ui.onAllNodesWithTag(frame).fetchSemanticsNodes().size==1 }
            ui.onNodeWithTag(frame).assertExists()
            ui.onNode(filter).assertTextContains("ticket")
            ui.onNode(hasText("Sổ từ") and tab).assertIsSelected()
        }
    }

    @Test fun shortWideWindowReachesEveryDestination() {
        val (desk,_)=host(800.dp,220.dp)
        ui.onNodeWithTag("navigation-rail").assertExists()
        for((label,page) in listOf("Sổ từ" to "vocab","Hôm nay" to "home","Kênh" to "channels","Thư viện" to "library","Tìm" to "search")) {
            ui.onNode(hasText(label) and tab).performScrollTo().assertIsDisplayed().performClick()
            ui.runOnIdle { assertEquals(label,page,desk.page) }
        }
    }
}
