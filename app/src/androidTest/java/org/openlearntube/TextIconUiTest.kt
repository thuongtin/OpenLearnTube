package org.openlearntube

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.AppIcons

/** At a large font size an icon grows with the label beside it instead of shrinking next to it. */
class TextIconUiTest {
    @get:Rule val ui=createComposeRule()

    @Test fun anIconBesideTextFollowsTheFontSize() {
        var scale by mutableFloatStateOf(1f)
        ui.setContent {
            val base=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density,scale)) {
                // The same pairing StudyButton draws: an 18 dp design icon before a labelLarge label.
                MaterialTheme { Row { TextIcon(AppIcons.DeleteOutline,18.dp,Modifier.testTag("icon"))
                    Text("Xóa thẻ",style=MaterialTheme.typography.labelLarge) } }
            }
        }
        fun icon():Dp=ui.onNodeWithTag("icon").getBoundsInRoot().let { it.right-it.left }
        fun label():Dp=ui.onNodeWithText("Xóa thẻ").getBoundsInRoot().let { it.bottom-it.top }
        val (icon1,label1)=icon() to label()
        assertEquals(18f,icon1.value,.5f)
        ui.runOnIdle { scale=2f }
        val (icon2,label2)=icon() to label()
        assertTrue("icon $icon2",icon2>=icon1*1.5f)
        // The icon stays close to its proportion to the label; a fixed 18 dp icon would halve it.
        assertTrue("icon $icon2 label $label2",icon2/label2>=icon1/label1*.85f)
    }
}
