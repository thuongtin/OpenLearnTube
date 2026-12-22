package org.openlearntube

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.WidthClass
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.OpenLearnTubeTheme

/** Study controls at the narrowest supported window with 200% text. */
class StudyControlsLayoutUiTest {
    @get:Rule val ui=createComposeRule()

    private fun actions(cue:Line?=null,next:Line?=null,stopAt:Line?=cue ?: next,continuous:Boolean=true,
        playing:Boolean=false,togglePlay:()->Unit={})=StudyActions(
        cue=cue,previous=null,next=next,looping=false,continuous=continuous,stopAt=stopAt,speed=1f,
        listen={},loop={},go={},setContinuous={},setSpeed={},playing=playing,togglePlay=togglePlay,
    )

    private fun narrow(content:@androidx.compose.runtime.Composable ()->Unit)=frame(288.dp,2f,WidthClass.Compact,content)

    private fun frame(width:Dp,fontScale:Float,widthClass:WidthClass,content:@androidx.compose.runtime.Composable ()->Unit) {
        ui.setContent {
            val base=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density,fontScale=fontScale),LocalWidthClass provides widthClass) {
                OpenLearnTubeTheme(dark=false) { Box(Modifier.width(width).testTag("frame")) { content() } }
            }
        }
    }

    private val footerLabels=listOf(PLAY_LABEL,"Câu trước","Nghe câu này","Câu sau",PLAYBACK_MENU_LABEL)

    /** U1: the footer offers Pause while the lesson plays and Play when it is paused, and the tap reaches the player. */
    @Test fun footerOffersPlayOrPauseForTheLesson() {
        var playing by mutableStateOf(true)
        var taps=0
        ui.setContent {
            OpenLearnTubeTheme(dark=false) {
                Box(Modifier.width(600.dp)) {
                    StudyControls(actions(cue=Line(0,1000,"Now"),playing=playing,togglePlay={ taps++; playing=!playing }),compact=false)
                }
            }
        }
        ui.onNode(hasText(PAUSE_LABEL) and hasClickAction()).assertIsDisplayed().performClick()
        ui.onNode(hasText(PLAY_LABEL) and hasClickAction()).assertIsDisplayed()
        assertTrue(ui.onAllNodesWithText(PAUSE_LABEL).fetchSemanticsNodes().isEmpty())
        assertEquals(1,taps)
    }

    /** U1: toggling playback from the keyboard or a D-pad keeps focus on the play/pause button. */
    @OptIn(ExperimentalComposeUiApi::class,ExperimentalTestApi::class)
    @Test fun playPauseKeepsFocusAcrossTheToggle() {
        var playing by mutableStateOf(false)
        lateinit var input:InputModeManager
        ui.setContent {
            input=LocalInputModeManager.current
            OpenLearnTubeTheme(dark=false) {
                Box(Modifier.width(600.dp)) {
                    StudyControls(actions(cue=Line(0,1000,"Now"),playing=playing,togglePlay={ playing=!playing }),compact=false)
                }
            }
        }
        try {
            // Buttons take focus only outside touch mode, as for a keyboard or switch user.
            ui.runOnIdle { assertTrue("Keyboard input mode",input.requestInputMode(InputMode.Keyboard)) }
            ui.onNode(hasText(PLAY_LABEL) and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
            ui.onNode(hasText(PLAY_LABEL) and hasClickAction()).assertIsFocused()
            ui.onRoot().performKeyInput { pressKey(Key.Enter) }
            ui.onNode(hasText(PAUSE_LABEL) and hasClickAction()).assertIsFocused()
            ui.onRoot().performKeyInput { pressKey(Key.Enter) }
            ui.onNode(hasText(PLAY_LABEL) and hasClickAction()).assertIsFocused()
        } finally { InstrumentationRegistry.getInstrumentation().setInTouchMode(true) }
    }

    /** U1 with large text: only the main control stays in the footer, and play/pause stays beside it. */
    @Test fun compactFooterKeepsPlayPauseBesideListenOnce() {
        narrow { StudyControls(actions(cue=Line(0,1000,"Now")),compact=true) }
        val frame=ui.onNodeWithTag("frame").getBoundsInRoot()
        for(label in listOf(PLAY_LABEL,"Nghe câu này")) {
            val box=ui.onNode(hasText(label) and hasClickAction()).assertIsDisplayed().assertHeightIsAtLeast(48.dp).getBoundsInRoot()
            assertTrue("$label leaves the window: $box in $frame",box.left>=frame.left && box.right<=frame.right)
        }
    }

    /**
     * U18: on a phone-width footer every control keeps a one-line caption, so the controls are level
     * and none grows taller than the others; each still says its full label to TalkBack.
     */
    @Test fun phoneFooterCaptionsStayOnOneLine() {
        frame(360.dp,1f,WidthClass.Compact) { StudyControls(actions(cue=Line(0,1000,"Now"),next=Line(2000,3000,"Next")),compact=false) }
        val boxes=footerLabels.map { label -> ui.onNode(hasText(label) and hasClickAction()).assertIsDisplayed().getBoundsInRoot() }
        // The round listen button is taller by design; the others share one height.
        val tops=boxes.filterIndexed { i,_ -> footerLabels[i]!="Nghe câu này" }
        // Bounds come from whole pixels, so equal heights can differ by a pixel once read back in dp.
        val heights=tops.map { it.bottom-it.top }
        assertTrue("Footer controls differ in height: $heights",heights.max()-heights.min()<=1.dp)
    }

    @Test fun playbackMenuOffersLoopContinuousAndSpeed() {
        var picked=0f
        var looped=false
        ui.setContent {
            OpenLearnTubeTheme(dark=false) {
                Box(Modifier.width(600.dp)) {
                    StudyControls(StudyActions(cue=Line(0,1000,"Now"),previous=null,next=null,looping=false,continuous=true,
                        stopAt=Line(0,1000,"Now"),speed=1f,listen={},loop={ looped=it },go={},setContinuous={},
                        setSpeed={ picked=it }),compact=false)
                }
            }
        }
        val menu=ui.onNode(hasText(PLAYBACK_MENU_LABEL) and hasClickAction())
        menu.performClick()
        ui.onNode(hasText("Liên tục") and isToggleable()).assertIsOn()
        ui.onNode(hasText("Lặp câu") and isToggleable()).assertIsOff().performClick()
        assertTrue(looped)
        menu.performClick()
        ui.onNode(hasText("1.25×") and hasClickAction()).performClick()
        assertEquals(1.25f,picked)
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
