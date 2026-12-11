package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** An empty viewing history offers nothing to clear; the first opened lesson brings "Xóa lịch sử" back. */
class LibraryEmptyUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val dao get()=StudyDb.get(ui.activity).dao()
    private val clear=hasText("Xóa lịch sử") and hasClickAction()

    @After fun clean() { runBlocking { dao.clearHistory() } }

    @Test fun clearHistoryShowsOnlyWithHistory() {
        runBlocking { dao.clearHistory() }
        ui.openTab("Thư viện")
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Chưa có bài đã mở.").fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodes(clear).assertCountEquals(0)

        runBlocking { dao.visit(Lesson("library-empty-fixture","Library fixture",0,System.currentTimeMillis())) }
        ui.waitUntil(10_000) { ui.onAllNodes(clear).fetchSemanticsNodes().size==1 }
        ui.onAllNodesWithText("Chưa có bài đã mở.").assertCountEquals(0)
    }
}
