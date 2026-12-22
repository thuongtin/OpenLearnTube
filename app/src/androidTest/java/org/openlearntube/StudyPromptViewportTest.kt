package org.openlearntube

import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

/** Scroll position uses the real study surface and persistent Room fixtures. */
class StudyPromptViewportTest {
    companion object {
        @JvmStatic @BeforeClass fun disposableOnly() {
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("studyPromptViewport"))
            check(android.os.Build.HARDWARE in setOf("goldfish", "ranchu"))
        }
    }

    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private val owned = mutableListOf<Long>()

    private fun seed(): Pair<Card, Card> = runBlocking {
        check(dao.cards().first().isEmpty())
        fun fixture(word: String, lead: String) = Card(
            source = Sample.id, title = "Viewport fixture", start = 3000, end = 6000,
            sentence = "$lead$word. " +
                "This longer English subtitle still needs its beginning to answer the current question. ".repeat(5),
            lo = lead.length, hi = lead.length + word.length, gloss = "Nghĩa của $word", createdDay = today()
        )
        suspend fun insert(card: Card): Card {
            val id = dao.save(card)
            owned += id
            return checkNotNull(dao.card(id))
        }
        val first = insert(fixture("ticket", "Start with the "))
        val second = insert(fixture("letter", "Look for the "))
        check(first.cloze() != second.cloze())
        first to second
    }

    @After fun cleanFixtures() {
        runBlocking { owned.forEach { dao.delete(it) } }
    }

    private fun button(label: String) = ui.onNode(hasText(label) and hasClickAction())
    // Today offers a review only once Room reports the seeded cards as due.
    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        button(label).performScrollTo().performClick()
    }
    private fun offset(tag: String? = null) = ui.onNode(
        if (tag == null) SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) else hasTestTag(tag)
    ).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
    private fun waitForCard(card: Card) = ui.waitUntil(12000) {
        ui.onAllNodesWithText(card.cloze()).fetchSemanticsNodes().size == 1
    }

    @Test fun gradingStartsNextReviewAtTop() {
        val (old, next) = seed()
        press("Ôn thẻ đến hạn")
        waitForCard(old)
        press("Lật thẻ")
        button("Nghe lại đoạn gốc").performScrollTo()
        button("Nhớ").assertIsDisplayed()
        val before = offset("review-content")
        assertTrue("The sentence must require scrolling in this fixture", before > 0f)
        button("Nhớ").performClick()
        waitForCard(next)
        val after = offset("review-content")
        Log.i("OLT-PromptViewport", "review oldOffset=$before nextOffset=$after")
        assertEquals(1, runBlocking { checkNotNull(dao.schedule(old.id)).revision })
        assertEquals(0, runBlocking { checkNotNull(dao.schedule(next.id)).revision })
        assertEquals("A new review prompt must start from the top", 0f, after, 0f)
        ui.onNodeWithText("Ôn tập").assertIsDisplayed()
        button("Nhớ").assertDoesNotExist()
    }

    @Test fun recreationKeepsScrollOnTheSameFlippedCard() {
        val (card, _) = seed()
        press("Ôn thẻ đến hạn")
        waitForCard(card)
        press("Lật thẻ")
        button("Nghe lại đoạn gốc").performScrollTo()
        button("Nhớ").assertIsDisplayed()
        val before = offset("review-content")
        assertTrue("The sentence must require scrolling in this fixture", before > 0f)
        ui.activityRule.scenario.recreate()
        waitForCard(card)
        val after = offset("review-content")
        Log.i("OLT-PromptViewport", "recreated oldOffset=$before sameCardOffset=$after")
        assertEquals("Recreating keeps scroll for the same flipped card", before, after, 1f)
        button("Nhớ").assertIsDisplayed()
        assertEquals(0, runBlocking { checkNotNull(dao.schedule(card.id)).revision })
    }

    @Test fun advancingQuizStartsNextPromptAtTopAndLeavesScheduleUnchanged() {
        val (next, old) = seed() // newest card appears first in the quiz
        val schedules = runBlocking { listOf(dao.schedule(old.id), dao.schedule(next.id)) }
        press("Quiz từ sổ từ")
        waitForCard(old)
        press("Hiện đáp án")
        button("Câu tiếp").performScrollTo().assertIsDisplayed()
        val before = offset()
        assertTrue("The next button must require scrolling in this fixture", before > 0f)
        button("Câu tiếp").performClick()
        waitForCard(next)
        val after = offset()
        Log.i("OLT-PromptViewport", "quiz oldOffset=$before nextOffset=$after")
        assertEquals(schedules, runBlocking { listOf(dao.schedule(old.id), dao.schedule(next.id)) })
        assertEquals("A new quiz prompt must start from the top", 0f, after, 0f)
        ui.onNodeWithText("Quiz từ sổ từ").assertIsDisplayed()
        ui.onNodeWithText(old.sentence).assertDoesNotExist()
    }
}
