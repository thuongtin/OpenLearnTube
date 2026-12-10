package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A saved-word note leaves the lesson in place, and Today tells a playing lesson from a stopped one. */
class StudyPolishUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val saved="Đã lưu vào sổ từ."
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun shown(text:String,substring:Boolean=false)=
        ui.onAllNodesWithText(text,substring=substring).fetchSemanticsNodes().isNotEmpty()

    private fun openSample():Desk {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        button("Học thử bài mẫu cục bộ").scrollIntoView().performClick()
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.waitUntil(10000) { ui.onAllNodesWithTag("player-frame").fetchSemanticsNodes().size==1 }
        return desk
    }

    private val dao get()=StudyDb.get(ui.activity).dao()
    private val owned=mutableListOf<Long>()
    @After fun clean()=runBlocking { owned.forEach { dao.delete(it) } }

    /**
     * V6 from the Pad session, end to end: the word is saved from the lookup sheet, not by setting
     * the note directly, and the player stays where it was while the note shows and after it goes.
     */
    @Test fun savingAWordFromTheLookupLeavesThePlayerInPlace() {
        val desk=openSample()
        val word="cafe\u0301"
        val sentence="A $word is a café."
        ui.runOnIdle {
            if(!desk.learning) desk.toggleLearning()
            val player=checkNotNull(Playback.running.value)
            player.engine.pause()
            player.engine.seekTo(3300)
            val sample=checkNotNull(Playback.activeSource.value).also { check(it.id==Sample.id) }
            Playback.activeSource.value=sample.copy(en=Track("en",false,listOf(Line(3000,6000,sentence))),vi=null)
        }
        val captionWord=(hasText(word) or hasText("cafe")) and hasClickAction()
        ui.waitUntil(10_000) { ui.onAllNodes(captionWord).fetchSemanticsNodes().size==1 }
        ui.waitForIdle()
        val before=ui.onNodeWithTag("player-frame").getBoundsInRoot()
        val cards=runBlocking { dao.cards().first().map { it.id }.toSet() }

        ui.onNode(captionWord).performScrollTo().performClick()
        ui.waitUntil(20_000) { ui.onAllNodesWithTag("lookup-primary-meaning").fetchSemanticsNodes().size==1 }
        button("Lưu từ và câu").assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { runBlocking { dao.cards().first() }.any { it.id !in cards } }
        owned+=runBlocking { dao.cards().first() }.filter { it.id !in cards }.map { it.id }
        ui.waitUntil(5000) { shown(saved) && ui.onAllNodesWithTag("lookup-primary-meaning").fetchSemanticsNodes().isEmpty() }
        ui.onNodeWithText(saved).assertIsDisplayed()
        assertEquals("the player moved when the saved note appeared",before,ui.onNodeWithTag("player-frame").getBoundsInRoot())
        ui.waitUntil(NOTICE_MS+10_000) { !shown(saved) }
        assertEquals("the player moved when the saved note went away",before,ui.onNodeWithTag("player-frame").getBoundsInRoot())
    }

    @Test fun aSavedWordNoteFloatsOverTheLessonWithoutMovingIt() {
        val desk=openSample()
        ui.waitForIdle()
        val before=ui.onNodeWithTag("player-frame").getBoundsInRoot()
        ui.runOnIdle { desk.message=saved }
        ui.waitUntil(5000) { shown(saved) }
        val after=ui.onNodeWithTag("player-frame").getBoundsInRoot()
        assertEquals("the player moved when the note appeared",before,after)
        // The note sits over the page, below the app bar, and can still be closed by hand.
        val bar=ui.onNodeWithTag("watch-top-bar").getBoundsInRoot()
        val note=ui.onNodeWithText(saved).assertIsDisplayed().getBoundsInRoot()
        assertTrue("note $note starts above the bar end ${bar.bottom}",note.top>=bar.bottom)
        button("Đóng").assertIsDisplayed().performClick()
        ui.waitUntil(5000) { !shown(saved) }
        assertEquals("",ui.runOnIdle { desk.message })
    }

    @Test fun aSavedWordNoteClosesItself() {
        val desk=openSample()
        ui.runOnIdle { desk.message=saved }
        ui.waitUntil(5000) { shown(saved) }
        ui.waitUntil(NOTICE_MS+10_000) { !shown(saved) }
        assertEquals("",ui.runOnIdle { desk.message })
    }

    @Test fun aFailedWriteStaysUntilClosed() {
        val desk=openSample()
        ui.runOnIdle { desk.work { error("write refused") } }
        ui.waitUntil(5000) { shown(WORK_FAILED) }
        assertTrue(ui.runOnIdle { desk.messageIsError })
        // A failure is not a passing note: it outlasts the notice timer and waits for Close.
        Thread.sleep(NOTICE_MS+2000)
        ui.onNodeWithText(WORK_FAILED).assertIsDisplayed()
        button("Đóng").performClick()
        ui.waitUntil(5000) { !shown(WORK_FAILED) }
    }

    @Test fun todaySaysALessonIsPlayingUntilItPauses() {
        val desk=openSample()
        val engine=ui.runOnIdle { Playback.running.value!!.engine }
        ui.runOnIdle { engine.seekTo(2000);engine.play() }
        ui.runOnIdle { desk.navigate("home") }
        ui.waitUntil(10000) { shown("Đang phát · ",substring=true) }
        ui.runOnIdle { engine.pause() }
        ui.waitUntil(10000) { !shown("Đang phát · ",substring=true) && shown("Dừng ở ",substring=true) }
    }
}
