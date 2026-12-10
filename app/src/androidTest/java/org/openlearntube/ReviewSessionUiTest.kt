package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A forgotten card returns before the sitting ends, and the counter covers this sitting only. */
class ReviewSessionUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private val owned = mutableListOf<Card>()

    private fun seed(vararg words: String) = runBlocking {
        check(dao.cards().first().isEmpty())
        for ((i, word) in words.withIndex()) {
            val lead = "Sitting fixture number $i keeps the "
            val id = dao.save(Card(source = Sample.id, title = "Review sitting fixture", start = 3000L + i, end = 6000,
                sentence = "$lead$word close.", lo = lead.length, hi = lead.length + word.length, gloss = "nghĩa $word",
                createdDay = today()))
            owned += checkNotNull(dao.card(id))
        }
    }

    @After fun clean() = runBlocking { owned.forEach { dao.delete(it.id) } }

    // Room reports between test frames; step one so the page has drawn what it reported.
    private fun shown(text: String): Boolean {
        ui.mainClock.advanceTimeByFrame()
        return ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
    private fun waitFor(text: String) = ui.waitUntil(15_000) { shown(text) }
    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.mainClock.advanceTimeByFrame(); ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }
    private fun turn(counter: String, card: Card, grade: String) {
        waitFor(counter)
        waitFor(card.cloze())
        press("Lật thẻ")
        press(grade)
    }
    private fun revision(card: Card) = runBlocking { checkNotNull(dao.schedule(card.id)).revision }

    @Test fun forgottenCardReturnsUntilRecalledWithoutRegrading() {
        seed("harbour", "lantern")
        val (first, second) = owned
        press("Ôn thẻ đến hạn")
        turn("Thẻ 1 / 2", first, "Quên")
        turn("Thẻ 2 / 3", second, "Nhớ")
        waitFor("Ôn lại thẻ vừa quên. Lượt này không đổi lịch ôn.")
        val scheduled = runBlocking { dao.schedule(first.id) }
        turn("Thẻ 3 / 3", first, "Quên")
        turn("Thẻ 4 / 4", first, "Khó")
        waitFor("Đã hết thẻ đến hạn.")
        // Only the first grade of each card reached the schedule.
        assertEquals(scheduled, runBlocking { dao.schedule(first.id) })
        assertEquals(1, revision(first))
        assertEquals(1, revision(second))
        assertTrue(checkNotNull(scheduled).due > today())
    }

    /** U2: a card flipped and left ungraded opens face down again, so the learner still recalls it first. */
    @Test fun aFlippedCardLeftUngradedOpensFaceDown() {
        seed("harbour")
        press("Ôn thẻ đến hạn")
        waitFor("Thẻ 1 / 1")
        press("Lật thẻ")
        waitFor("Đáp án")
        ui.openTab("Hôm nay")
        press("Ôn thẻ đến hạn")
        waitFor("Thẻ 1 / 1")
        waitFor("Lật thẻ")
        assertTrue(ui.onAllNodesWithText("Đáp án").fetchSemanticsNodes().isEmpty())
        assertEquals(0, revision(owned[0]))
    }

    @Test fun cardsGradedBeforeTheSittingDoNotCount() {
        seed("harbour", "lantern", "meadow")
        // Two cards were graded earlier today, outside this sitting.
        runBlocking { owned.take(2).forEach { check(dao.grade(it.id, 0, 5)) } }
        press("Ôn thẻ đến hạn")
        turn("Thẻ 1 / 1", owned[2], "Nhớ")
        waitFor("Đã hết thẻ đến hạn.")
    }

    /**
     * V15 as the Pad saw it: five saved cards, four already graded earlier today, one still due. The
     * counter covers that one card, and forgetting it brings it back in the same sitting.
     */
    @Test fun oneDueCardOfFiveCountsAloneAndReturnsWhenForgotten() {
        seed("harbour", "lantern", "meadow", "orchard", "pebble")
        runBlocking { owned.take(4).forEach { check(dao.grade(it.id, 0, 5)) } }
        val due = owned[4]
        press("Ôn thẻ đến hạn")
        turn("Thẻ 1 / 1", due, "Quên")
        waitFor("Ôn lại thẻ vừa quên. Lượt này không đổi lịch ôn.")
        assertTrue(ui.onAllNodesWithText("Thẻ 5 / 5").fetchSemanticsNodes().isEmpty())
        turn("Thẻ 2 / 2", due, "Nhớ")
        waitFor("Đã hết thẻ đến hạn.")
        assertEquals(1, revision(due))
    }

    @Test fun todayReopensAForgottenCardAfterLeavingReview() {
        seed("harbour")
        val first = owned.single()
        press("Ôn thẻ đến hạn")
        turn("Thẻ 1 / 1", first, "Quên")
        waitFor("Ôn lại thẻ vừa quên. Lượt này không đổi lịch ôn.")
        // The first grade moved the card to a later day, so Room has nothing due; the repeat is still owed.
        assertTrue(runBlocking { dao.due(today()).first() }.none { it.id == first.id })
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        press("Ôn lại thẻ vừa quên")
        turn("Thẻ 2 / 2", first, "Nhớ")
        waitFor("Đã hết thẻ đến hạn.")
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Đã hết thẻ đến hạn.")
        assertTrue(ui.onAllNodes(hasText("Ôn lại thẻ vừa quên") and hasClickAction()).fetchSemanticsNodes().isEmpty())
        assertEquals(1, revision(first))
    }

    @Test fun deletingAForgottenCardEndsTheSittingAwayFromReview() {
        seed("harbour")
        val first = owned.single()
        press("Ôn thẻ đến hạn")
        turn("Thẻ 1 / 1", first, "Quên")
        waitFor("Ôn lại thẻ vừa quên. Lượt này không đổi lịch ôn.")
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Ôn lại thẻ vừa quên")
        // Deleted while Today is open, so the review page never sees the sitting run out.
        runBlocking { dao.delete(first.id) }
        owned.clear()
        // Let Today see the sitting run out before the next card exists. Saved at once, Room may report the
        // deletion and the save together, and the sitting would rightly go on counting with the new card.
        ui.waitUntil(15_000) { !shown("Ôn lại thẻ vừa quên") }
        val lead = "Sitting fixture number 9 keeps the "
        val next = runBlocking {
            checkNotNull(dao.card(dao.save(Card(source = Sample.id, title = "Review sitting fixture", start = 3009L, end = 6000,
                sentence = "${lead}meadow close.", lo = lead.length, hi = lead.length + 6, gloss = "nghĩa meadow",
                createdDay = today()))))
        }
        owned += next
        press("Ôn thẻ đến hạn")
        turn("Thẻ 1 / 1", next, "Nhớ")
        waitFor("Đã hết thẻ đến hạn.")
    }
}
