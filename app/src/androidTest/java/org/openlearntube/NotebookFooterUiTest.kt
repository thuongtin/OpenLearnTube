package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Sổ từ keeps the action that deletes every card below the last card, away from search and the first card. */
class NotebookFooterUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val dao=StudyDb.get(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext).dao()
    private val bulk=hasText("Xóa toàn bộ thẻ và lịch ôn") and hasClickAction()
    private fun card(line:String,word:String)=Card(source=Sample.id,title="Footer fixture",start=3000,end=6000,sentence=line,
        lo=line.indexOf(word),hi=line.indexOf(word)+word.length,gloss="Nghĩa.",createdDay=today())

    @Test fun theBulkDeleteSitsBelowTheLastCard() {
        assertEquals(0,runBlocking { dao.cards().first().size })
        val ids=runBlocking { listOf(dao.save(card("Can you pick up my ticket?","ticket")),dao.save(card("The train leaves at noon.","train"))) }
        try {
            ui.openTab("Sổ từ")
            ui.waitUntil(10_000) { ui.onAllNodes(hasText("2 thẻ")).fetchSemanticsNodes().isNotEmpty() }
            val list=ui.onNode(hasScrollToIndexAction())
            // The end of the list shows the last card and, under it, the action.
            list.performScrollToNode(bulk)
            val action=ui.onNode(bulk).assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
            val lastCard=ui.onAllNodes(hasText("ticket",substring=true) or hasText("train",substring=true))
                .fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
            assertTrue("action $action above a card ending at $lastCard",action.top>=lastCard)
            // Search and the first card come before it.
            list.performScrollToIndex(0)
            ui.onNode(hasText("Tìm từ, nghĩa hoặc câu")).assertIsDisplayed()
            // Still behind a confirmation that keeps the cards when cancelled.
            list.performScrollToNode(bulk)
            ui.onNode(bulk).performClick()
            ui.onNode(hasText("Lịch sử xem và bài tải được giữ lại",substring=true) and hasAnyAncestor(isDialog())).assertExists()
            ui.onNode(hasText("Hủy") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
            assertEquals(2,runBlocking { dao.cards().first().size })
        } finally {
            runBlocking { ids.forEach { dao.delete(it) } }
        }
        // With no cards there is nothing to delete, so the action is gone.
        ui.waitUntil(10_000) { ui.onAllNodes(hasText("0 thẻ")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0,ui.onAllNodes(bulk).fetchSemanticsNodes().size)
    }
}
