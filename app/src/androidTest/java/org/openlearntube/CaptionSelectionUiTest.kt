package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CaptionSelectionUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private var owned: Long? = null
    private val word = "cafe\u0301"
    private val sentence = "A ${word} is a café."
    private val gloss = "Tiệm cà phê."

    @After fun clean() {
        owned?.let { id -> runBlocking { dao.delete(id) } }
    }

    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()

    @Test fun decomposedCaptionUsesAccentInLookupSaveAndQuiz() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        click("Học thử bài mẫu cục bộ")
        ui.waitUntil(20_000) { ui.onAllNodesWithText("Bật chế độ Học").fetchSemanticsNodes().size == 1 }
        click("Bật chế độ Học")
        ui.runOnIdle {
            val player = checkNotNull(Playback.running.value)
            player.engine.pause()
            player.engine.seekTo(3300)
            val sample = checkNotNull(Playback.activeSource.value).also { check(it.id == Sample.id) }
            Playback.activeSource.value = sample.copy(
                en = Track("en", false, listOf(Line(3000, 6000, sentence))), vi = null
            )
        }

        val captionWord = (hasText(word) or hasText("cafe")) and hasClickAction()
        ui.waitUntil(8_000) { ui.onAllNodes(captionWord).fetchSemanticsNodes().size == 1 }
        ui.onNode(captionWord).performScrollTo().performClick()
        val meaning = hasTestTag("lookup-primary-meaning")
        ui.waitUntil(20_000) { ui.onAllNodes(meaning).fetchSemanticsNodes().size == 1 }
        ui.onNode(meaning).assertTextEquals(gloss)
        ui.onNode(hasText(word) and !hasClickAction()).assertExists()
        ui.onNode(hasText("Lưu từ và câu") and hasClickAction()).assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { runBlocking { dao.cards().first().size } == 1 }
        val card = runBlocking { dao.cards().first().single() }
        owned = card.id
        assertEquals(word, card.word())
        assertEquals(sentence, card.sentence)
        assertEquals(gloss, card.gloss)
        assertEquals(Sample.id, card.source)
        assertEquals(3000L, card.start)
        assertEquals(6000L, card.end)

        val before = runBlocking { dao.schedule(card.id) }
        ui.onNode(hasText("Hôm nay") and hasClickAction()).performClick()
        click("Quiz từ câu đã lưu")
        val answer = hasText("Điền từ hoặc cụm") and hasSetTextAction()
        ui.waitUntil(10_000) {
            ui.onAllNodes(answer).fetchSemanticsNodes().size == 1 &&
                ui.onAllNodesWithText("A […] is a […].").fetchSemanticsNodes().size == 1
        }
        ui.onNode(answer).performScrollTo().performTextReplacement("café")
        click("Kiểm tra")
        ui.onNodeWithText("Đúng!").assertExists()
        assertEquals(before, runBlocking { dao.schedule(card.id) })
    }
}
