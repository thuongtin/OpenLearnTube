package org.openlearntube

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/**
 * Pad TalkBack session (e2b8f35): every action exposed an unlabelled, always-enabled
 * `android.widget.Button` under the real button. The button itself must carry its role, label
 * and enabled state, with no empty role node beneath it.
 */
class ButtonSemanticsUiTest {
    @get:Rule val ui=createComposeRule()

    @OptIn(ExperimentalComposeUiApi::class)
    @Test fun actionIsOneButtonNodeWithItsOwnState() {
        lateinit var input:InputModeManager
        ui.setContent {
            input=LocalInputModeManager.current
            Column {
                Action("Disabled action",enabled=false) {}
                Action("Enabled action") {}
            }
        }
        val button=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)
        for((label,enabled) in listOf("Disabled action" to false,"Enabled action" to true)) {
            // The label is set on the button itself, so the merged tree has one node with its state.
            // (Compose's unmerged test tree still lists the cleared Text child; the real
            // accessibility tree is checked with A11yProbe below.)
            assertEquals("$label nodes",1,ui.onAllNodes(hasText(label)).fetchSemanticsNodes().size)
            val node=ui.onNode(hasText(label) and hasClickAction() and button)
            if(enabled) node.assertIsEnabled() else node.assertIsNotEnabled()
        }
        // Input focus survives the semantics rewrite for keyboard and switch users. Buttons only
        // take focus outside touch mode, as with Material's own semantics.
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        try {
            // Instrumentation.setInTouchMode only records the mode in the window manager on API 24;
            // the open window picks it up at its next relayout, so the request below raced it.
            // Keyboard input mode leaves touch mode through the view root at once on every API.
            ui.runOnIdle { assertTrue("Keyboard input mode",input.requestInputMode(InputMode.Keyboard)) }
            ui.onNode(hasText("Enabled action")).performSemanticsAction(SemanticsActions.RequestFocus)
            ui.onNode(hasText("Enabled action")).assertIsFocused()
        } finally { instrumentation.setInTouchMode(true) }
        ui.onNode(hasText("Disabled action")).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Focused))

        A11yProbe().use { probe ->
            val disabled=probe.nodes { it.label()=="Disabled action" }
            val enabled=probe.nodes { it.label()=="Enabled action" }
            val report=(disabled+enabled).map { n -> n.describe()+" / "+n.descendants().drop(1).map { it.describe() }.toList() }
            Log.i("OLT-A11y","actionNodes=$report")
            assertEquals(report.toString(),1,disabled.size)
            assertEquals(report.toString(),1,enabled.size)
            assertEquals("android.widget.Button",disabled.single().className)
            assertFalse(report.toString(),disabled.single().isEnabled)
            assertEquals("android.widget.Button",enabled.single().className)
            assertTrue(report.toString(),enabled.single().isEnabled)
            for(n in disabled+enabled) assertTrue(report.toString(),n.descendants().drop(1).none { it.isEmptyButton() })
            assertTrue("No empty Button anywhere",probe.nodes(1_000) { it.isEmptyButton() }.isEmpty())
        }
    }
}
