package org.openlearntube

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

/** Every shared action keeps its label node in the same enabled state as the button. */
class ButtonLabelSemanticsUiTest {
    @get:Rule val ui=createComposeRule()

    @Test fun actionLabelFollowsButtonState() {
        ui.setContent {
            Column {
                Action("Disabled action",enabled=false) {}
                Action("Enabled action") {}
            }
        }
        ui.onNode(hasText("Disabled action") and hasClickAction()).assertIsNotEnabled()
        ui.onNode(hasText("Disabled action") and !hasClickAction(),useUnmergedTree=true).assertIsNotEnabled()
        ui.onNode(hasText("Enabled action") and hasClickAction()).assertIsEnabled()
        ui.onNode(hasText("Enabled action") and !hasClickAction(),useUnmergedTree=true).assertIsEnabled()
    }
}
