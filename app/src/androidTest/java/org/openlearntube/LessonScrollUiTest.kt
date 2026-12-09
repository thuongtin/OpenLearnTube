package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The transcript keeps its place for the lesson it belongs to and no other. */
class LessonScrollUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun shown(text:String)=ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun lists()=ui.onAllNodesWithTag("lesson-list").fetchSemanticsNodes().size
    private fun scrolled()=ui.onNodeWithTag("lesson-list").fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    @Test fun anotherLessonOpensAtTheTopOfItsTranscript() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        ui.waitUntil(12_000) { Playback.running.value!=null }
        // The transcript shows in study mode. Its lines start after the bundled media ends, so no
        // line plays and nothing follows playback: only the saved offset places the list.
        ui.runOnIdle { if(!desk.learning) desk.toggleLearning() }
        val base=Sample.read(ui.activity)
        fun lesson(id:String)=base.copy(id=id,vi=null,
            en=Track("en",false,List(80) { Line((600+it)*1000L,(600+it)*1000L+900,"Line $it of $id") }))
        fun open(v:Video) {
            ui.runOnIdle { checkNotNull(Playback.running.value).open(v,0);desk.watch() }
            ui.waitUntil(12_000) { ui.runOnIdle { desk.video?.id==v.id && !desk.busy } }
            ui.waitUntil(10_000) { lists()==1 }
        }
        fun leave() {
            ui.runOnIdle { desk.navigate("home") }
            ui.waitUntil(5000) { lists()==0 }
        }
        val first=lesson("scroll-first")
        open(first)
        ui.onNodeWithTag("lesson-list").performScrollToIndex(40)
        ui.waitUntil(5000) { shown("Line 40 of scroll-first") }
        // Coming back to the same lesson keeps its place.
        leave()
        open(first)
        ui.waitUntil(5000) { shown("Line 40 of scroll-first") }
        ui.onNodeWithText("Line 40 of scroll-first").assertIsDisplayed()
        assertTrue(scrolled()>0f)
        // A different lesson in the same page slot starts at the top of its list. A short window
        // fills with the player and the sentence card, so the first line itself may sit below.
        leave()
        open(lesson("scroll-second"))
        ui.waitForIdle()
        assertEquals(0f,scrolled())
        assertFalse(shown("Line 40 of scroll-second"))
    }
}
