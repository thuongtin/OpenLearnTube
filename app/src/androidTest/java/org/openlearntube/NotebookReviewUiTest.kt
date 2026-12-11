package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The notebook leads into Ôn tập when cards are due, and Back from that review returns to the notebook. */
class NotebookReviewUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val dao get()=StudyDb.get(ui.activity).dao()
    private var owned:Long?=null
    private val desk get()=ViewModelProvider(ui.activity)[Desk::class.java]
    private val due=hasText("thẻ đến hạn",substring=true) and hasText("Ôn ",substring=true) and hasClickAction()

    private fun seed()=runBlocking {
        check(dao.cards().first().isEmpty())
        owned=dao.save(Card(source=Sample.id,title="Notebook review fixture",start=3000,end=6000,
            sentence="Keep your ticket safe.",lo=10,hi=16,gloss="Vé",createdDay=today()))
    }

    @After fun clean() { owned?.let { runBlocking { dao.delete(it) } } }

    private fun back()=ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
    private fun page()=ui.runOnIdle { desk.page }

    @Test fun dueCardsOpenReviewFromTheNotebookAndBackReturnsThere() {
        seed()
        ui.openTab("Sổ từ")
        ui.waitUntil(10_000) { ui.onAllNodes(hasText("Ôn 1 thẻ đến hạn") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText("Ôn 1 thẻ đến hạn") and hasClickAction()).performClick()
        ui.waitForIdle()
        assertEquals("review",page())
        ui.onNodeWithText("Ôn tập").assertExists()
        // A visit to the player from review, then Back, lands on the same review with its way back intact.
        ui.runOnIdle {
            desk.returnToPlayer()
            assertEquals("watch",desk.page)
            desk.back()
            assertEquals("review",desk.page)
        }
        back()
        ui.waitForIdle()
        assertEquals("vocab",page())

        // Review opened from Today still returns to Today.
        ui.openTab("Hôm nay")
        ui.waitUntil(10_000) { ui.onAllNodes(hasText("Ôn thẻ đến hạn") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText("Ôn thẻ đến hạn") and hasClickAction()).performScrollTo().performClick()
        ui.waitForIdle()
        assertEquals("review",page())
        back()
        ui.waitForIdle()
        assertEquals("home",page())
    }

    @Test fun anEmptyNotebookOffersNoReview() {
        runBlocking { check(dao.cards().first().isEmpty()) }
        ui.openTab("Sổ từ")
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Sổ từ đang trống.").fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodes(due).assertCountEquals(0)
    }
}
