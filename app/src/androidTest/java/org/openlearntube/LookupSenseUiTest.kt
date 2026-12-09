package org.openlearntube

import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    private fun click(label: String) = ui.onNode(button(label)).scrollIntoView().performClick()
    private fun await(matcher: SemanticsMatcher) =
        ui.waitUntil(20_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }

    private fun openActLookup(sentence: String) = openLookup(sentence, "act")

    /** Opens the lookup for [word] in [sentence], shown as the sample lesson's line at 0:03. */
    private fun openLookup(sentence: String, word: String) {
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
        await(button(word))
        click(word)
        await(hasTestTag("lookup-primary-meaning"))
    }

    @Test fun aDirectObjectChoosesTheMeaningThatTakesOne() {
        // "provide for", "provide against" comes first in the lexicon, but a system is provided.
        openLookup("Grammar provides a system of rules.", "provides")
        ui.onNode(hasTestTag("lookup-primary-meaning")).assert(hasText("Cung cấp, chu cấp; lo cái ăn, cái mặc cho."))
    }

    private val firstMeaning = "Hành động, việc làm, cử chỉ, hành vi."
    private val secondMeaning = "Nhiệt độ khí nạp."

    @Test fun chosenSenseShowsItsOwnMetadataAndSavesItsGloss() {
        val sentence = "The gauge shows the act."
        val first = firstMeaning
        val second = secondMeaning
        val firstOrigin = "https://vi.wiktionary.org/wiki/act#Tiếng_Anh"
        val secondOrigin = "https://vi.wiktionary.org/wiki/ACT#Tiếng_Anh"
        val ipa = "ˈækt"
        assertEquals(0, runBlocking { dao.cards().first().size })
        openActLookup(sentence)
        // Screen readers hear the part of speech after the meaning.
        ui.onNode(hasTestTag("lookup-primary-meaning")).assertTextEquals(first, "danh từ").assertIsSelected()
        val alternateMeaning = ui.onNode(button(second)).assertIsNotSelected()
        ui.onNodeWithText(ipa, substring = true).assertExists()
        val sourceDetails = ui.onNodeWithText(firstOrigin, substring = true).assertExists()
        assertTrue(
            "Alternate meanings must precede potentially tall provenance text",
            alternateMeaning.fetchSemanticsNode().positionInRoot.y <
                sourceDetails.fetchSemanticsNode().positionInRoot.y
        )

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

    private fun descendants(node: AccessibilityNodeInfo, depth: Int = 0): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)
        if (depth < 24) for (i in 0 until node.childCount) {
            node.getChild(i)?.let { yieldAll(descendants(it, depth + 1)) }
        }
    }

    private fun androidChoice(label: String): AccessibilityNodeInfo {
        // Scroll in the fixture, then read and act on the platform node, not a Compose test node.
        ui.onNode(button(label)).performScrollTo().assertIsDisplayed()
        val appPackage = ui.activity.packageName
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        var target: AccessibilityNodeInfo? = null
        ui.waitUntil(12_000) {
            if (Build.VERSION.SDK_INT >= 33) automation.clearCache()
            val root = automation.rootInActiveWindow?.takeIf { it.packageName?.toString() == appPackage }
            target = root?.let { active ->
                descendants(active)
                    .filter { it.text?.toString() == label && it.isVisibleToUser && !it.isEditable }
                    .mapNotNull { leaf ->
                        generateSequence(leaf) { it.parent }.take(7).takeWhile {
                            it.packageName?.toString() == appPackage && it.windowId == active.windowId
                        }.firstOrNull { it.isEnabled && it.isClickable && !it.isEditable &&
                            it.actionList.any { action -> action.id == AccessibilityNodeInfo.ACTION_CLICK } }
                    }.distinct().singleOrNull()
            }
            target != null
        }
        return checkNotNull(target)
    }

    @Suppress("DEPRECATION")
    private fun assertAndroidChoice(label: String, phase: String, checked: Boolean): AccessibilityNodeInfo {
        val node = androidChoice(label)
        assertTrue("$phase: expected a checkable Android node", node.isCheckable)
        assertEquals("$phase: unexpected checked state on Android node", checked, node.isChecked)
        Log.i("OLT-MeaningNode", "phase=$phase checkable=true checked=$checked")
        return node
    }

    @Test fun androidAccessibilityExposesAndMovesTheCheckedMeaning() {
        openActLookup("The gauge shows the act.")
        assertAndroidChoice(firstMeaning, "initialPrimary", true)
        val alternate = assertAndroidChoice(secondMeaning, "initialAlternate", false)
        assertTrue("Android rejected alternate meaning action", alternate.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        ui.waitForIdle()
        assertAndroidChoice(secondMeaning, "afterClickAlternate", true)
        assertAndroidChoice(firstMeaning, "afterClickPrimary", false)
        val editor = hasText("Nghĩa đã chọn hoặc ghi riêng") and hasSetTextAction()
        ui.onNode(editor).performScrollTo().performTextReplacement("my own gloss")
        assertAndroidChoice(firstMeaning, "afterEditPrimary", false)
        assertAndroidChoice(secondMeaning, "afterEditAlternate", false)
    }

}
