package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The study card and the transcript mark the same sentence after a sentence is heard once (35b). */
class StudyMarkUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun press(label:String)=button(label).scrollIntoView().performClick()
    private fun row(text:String)=ui.onNode(hasText(text) and hasClickAction() and hasStateDescription())

    private fun hasStateDescription()=SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)

    @Test fun aSentenceHeardOnceKeepsTheListOnIt() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        press("Học thử bài mẫu")
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        ui.waitUntil(10000) { ui.onAllNodesWithText("ticket").fetchSemanticsNodes().isNotEmpty() }
        val heard="Can you pick up my ticket?"
        press("Nghe câu này")
        val svc=ui.runOnIdle { Playback.running.value!! }
        ui.waitUntil(10000) { ui.runOnIdle { svc.cuePlayback==null && svc.studied?.text==heard && !svc.engine.isPlaying } }
        // Listening once stops at the end of this sentence's speech, just before the next one starts at 6000.
        ui.runOnIdle { assertTrue(svc.engine.currentPosition in 5500 until 6000) }
        ui.mainClock.advanceTimeBy(500)
        ui.waitForIdle()
        // A small screen may not have composed the rows yet; bring each into view before reading its mark.
        val list=ui.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText(heard) and hasClickAction() and hasStateDescription())
        row(heard).assertIsSelected()
        list.performScrollToNode(hasText("The train is on time.") and hasClickAction() and hasStateDescription())
        row("The train is on time.").assert(!isSelected())
        // On a phone the card is the list's first item; it still holds the sentence just heard.
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        ui.waitUntil(5000) { ui.onAllNodes(hasText("ticket") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
    }
}
