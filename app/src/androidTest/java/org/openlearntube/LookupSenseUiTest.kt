package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LookupSenseUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private var owned: Long? = null

    @After fun clean() {
        owned?.let { id -> runBlocking { dao.delete(id) } }
    }

    private fun button(label: String) = hasText(label) and hasClickAction() and !hasSetTextAction()
    private fun click(label: String) = ui.onNode(button(label)).performScrollTo().performClick()
    private fun await(matcher: SemanticsMatcher) =
        ui.waitUntil(20_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }

    @Test fun chosenSenseShowsItsOwnMetadataAndSavesItsGloss() {
        val sentence = "The gauge shows the act."
        val first = "Hành động, việc làm, cử chỉ, hành vi."
        val second = "Nhiệt độ khí nạp."
        val firstOrigin = "https://vi.wiktionary.org/wiki/act#Tiếng_Anh"
        val secondOrigin = "https://vi.wiktionary.org/wiki/ACT#Tiếng_Anh"
        val ipa = "ˈækt"
        assertEquals(0, runBlocking { dao.cards().first().size })
        click("Học thử bài mẫu cục bộ")
        await(button("Bật chế độ Học"))
        click("Bật chế độ Học")
        ui.runOnIdle {
            val player = checkNotNull(Playback.running.value).engine
            player.pause()
            player.seekTo(3300)
            val sample = checkNotNull(Playback.activeSource.value).also { check(it.id == Sample.id) }
            Playback.activeSource.value = sample.copy(
                en = Track("en", false, listOf(Line(3000, 6000, sentence))), vi = null
            )
        }
        await(button("act"))
        click("act")
        await(hasTestTag("lookup-primary-meaning"))
        ui.onNode(hasTestTag("lookup-primary-meaning")).assertTextEquals(first).assertIsSelected()
        ui.onNode(button(second)).assertIsNotSelected()
        ui.onNodeWithText(ipa, substring = true).assertExists()
        ui.onNodeWithText(firstOrigin, substring = true).assertExists()

        click(second)
        ui.onNode(button(first)).assertIsNotSelected()
        ui.onNode(button(second)).assertIsSelected()
        ui.onNodeWithText(secondOrigin, substring = true).assertExists()
        ui.onNodeWithText(firstOrigin, substring = true).assertDoesNotExist()
        ui.onNodeWithText(ipa, substring = true).assertDoesNotExist()

        click(first)
        ui.onNode(button(first)).assertIsSelected()
        ui.onNode(button(second)).assertIsNotSelected()
        ui.onNodeWithText(ipa, substring = true).assertExists()
        ui.onNodeWithText(firstOrigin, substring = true).assertExists()
        val editor = hasText("Nghĩa đã chọn hoặc ghi riêng") and hasSetTextAction()
        ui.onNode(editor).performScrollTo().performTextReplacement("my own gloss")
        ui.onNode(button(first)).assertIsNotSelected()
        ui.onNode(button(second)).assertIsNotSelected()
        ui.onNodeWithText(firstOrigin, substring = true).assertDoesNotExist()
        ui.onNodeWithText(secondOrigin, substring = true).assertDoesNotExist()
        ui.onNodeWithText(ipa, substring = true).assertDoesNotExist()

        click(second)
        ui.onNode(hasText(second) and hasSetTextAction()).assertExists()
        ui.onNode(button("Lưu từ và câu")).assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { runBlocking { dao.cards().first().size } == 1 }
        val card = runBlocking { dao.cards().first().single() }
        owned = card.id
        assertEquals("act", card.word())
        assertEquals(second, card.gloss)
        assertEquals(sentence, card.sentence)
        assertEquals(Sample.id, card.source)
        assertEquals(3000L, card.start)
        assertEquals(6000L, card.end)
    }
}
