package org.openlearntube

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.OpenLearnTubeTheme

/** Study controls at the narrowest supported window with 200% text. */
class StudyControlsLayoutUiTest {
    @get:Rule val ui=createComposeRule()

    private fun actions(cue:Line?=null,next:Line?=null,stopAt:Line?=cue ?: next,continuous:Boolean=true)=StudyActions(
        cue=cue,previous=null,next=next,looping=false,continuous=continuous,stopAt=stopAt,speed=1f,
        listen={},loop={},go={},setContinuous={},setSpeed={},
    )

    private fun narrow(content:@androidx.compose.runtime.Composable ()->Unit) {
        ui.setContent {
            val base=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density,fontScale=2f)) {
                OpenLearnTubeTheme(dark=false) { Box(Modifier.width(288.dp).testTag("frame")) { content() } }
            }
        }
    }

    @Test fun speedChoicesStayWholeWithLargeText() {
        narrow { SpeedChoice(actions()) }
        val frame=ui.onNodeWithTag("frame").getBoundsInRoot()
        val radio=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.RadioButton)
        for((_,label) in studySpeeds) {
            val node=ui.onNode(hasText(label) and radio)
            node.assertExists().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            val box=node.getBoundsInRoot()
            assertTrue("$label leaves the window: $box in $frame",box.left>=frame.left && box.right<=frame.right)
        }
        ui.onNode(hasText("1.0×") and radio).assertIsSelected()
    }

    @Test fun continuousCannotStopWhenNoSentenceIsLeft() {
        narrow { PlaybackModes(actions(),inline=true) }
        ui.onNodeWithText("Liên tục").assertIsNotEnabled()
    }

    @Test fun continuousCannotStopOnTheClosingSentenceOnceItIsOver() {
        // Past the last sentence the card still shows it for lookup, but there is nothing left to finish.
        narrow { PlaybackModes(actions(cue=Line(0,1000,"Last"),stopAt=null),inline=true) }
        ui.onNodeWithText("Liên tục").assertIsNotEnabled()
    }

    @Test fun continuousStopsAfterTheNextSentenceInAGap() {
        narrow { PlaybackModes(actions(next=Line(3000,4000,"Next")),inline=true) }
        ui.onNodeWithText("Liên tục").assertIsEnabled()
    }

    @Test fun wordChipSpeaksItsIpaWhenShown() {
        narrow { WordChip("ticket","ˈtɪkɪt",showIpa=true,chosen=false,large=false) {} }
        ui.onNode(hasText("ticket") and hasClickAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"/ˈtɪkɪt/"))
    }
}
