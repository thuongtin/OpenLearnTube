package org.openlearntube

import android.os.Build
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class QuizInputUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private val owned = mutableListOf<Long>()
    private val input = hasText("Điền từ hoặc cụm") and hasSetTextAction()
    private fun showing(label: String) = ui.onAllNodesWithText(label).fetchSemanticsNodes().size
    private fun click(label: String) =
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    private val dictionary by lazy { Dictionary(ui.activity.applicationContext) }
    private fun save(word: String, sentence: String): Card = runBlocking {
        val start = sentence.indexOf(word).also { check(it >= 0) }
        val gloss = checkNotNull(dictionary.lookup(word).firstOrNull()).gloss
        val id = dao.save(Card(source = Sample.id, title = "Quiz input fixture", start = 3000L,
            end = 6000L, sentence = sentence, lo = start, hi = start + word.length,
            gloss = gloss, createdDay = today()))
        owned.add(id)
        checkNotNull(dao.card(id))
    }

    @After fun cleanup() {
        runBlocking { owned.forEach { dao.delete(it) } }
    }

    /** The editor info the focused field hands to the keyboard, once its input session has started. */
    private fun editorInfo(): EditorInfo {
        var got: EditorInfo? = null
        ui.waitUntil(5000) {
            ui.runOnUiThread {
                val view = ui.activity.window.decorView.findFocus()
                val info = EditorInfo()
                if (view?.onCreateInputConnection(info) != null) got = info
            }
            got != null
        }
        return checkNotNull(got)
    }

    @Test fun clozeFieldAsksTheKeyboardForNoSuggestions() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        save("water", "Please bring water.")
        save("train", "Take the train.")
        val ticket = save("ticket", "Keep your ticket safe.")

        click("Quiz từ câu đã lưu")
        ui.waitUntil(15000) { showing(ticket.cloze()) == 1 }
        ui.onNode(input).performClick()
        val info = editorInfo()
        val type = info.inputType
        assertEquals(InputType.TYPE_CLASS_TEXT, type and InputType.TYPE_MASK_CLASS)
        assertTrue("inputType=0x${type.toString(16)}", type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0)
        assertEquals("inputType=0x${type.toString(16)}", 0, type and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        // Gboard ignores the no-suggestions flag on a normal text field; a visible password keeps the letters readable.
        assertEquals("inputType=0x${type.toString(16)}", InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            type and InputType.TYPE_MASK_VARIATION)
        // The flag exists from API 26; on older releases NoSuggestions leaves imeOptions alone.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            assertTrue(info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)
        assertEquals(EditorInfo.IME_ACTION_DONE, info.imeOptions and EditorInfo.IME_MASK_ACTION)
        ui.onNode(input).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Password))
        ui.onNode(input).performTextInput("tick")
        ui.onNode(input).assert(hasText("tick"))
        ui.onNode(input).performImeAction()
        ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
    }

    @Test fun meaningChoicesMoveBetweenRounds() {
        assertEquals(0, runBlocking { dao.cards().first().size })
        val cards = listOf(save("water", "Please bring water."), save("train", "Take the train."),
            save("ticket", "Keep your ticket safe."))
        val glosses = cards.map { it.gloss }
        val ticket = cards.last()
        val day = today()
        val vetted = runBlocking { QuizChoices.choices(ticket, cards) { w -> dictionary.lookup(w).map { it.gloss } } }
        assertEquals(glosses.toSet(), vetted.toSet())
        fun shown(): List<String> = glosses.map { g ->
            g to ui.onNode(hasText(g) and hasClickAction()).fetchSemanticsNode().boundsInRoot.top
        }.sortedBy { it.second }.map { it.first }

        click("Quiz từ câu đã lưu")
        ui.waitUntil(15000) { showing(ticket.cloze()) == 1 }
        ui.waitUntil(15000) { showing("Chọn nghĩa") == 1 }
        click("Chọn nghĩa")
        ui.onNodeWithText("Chọn nghĩa của ticket").assertExists()
        val first = shown()
        assertEquals(QuizOrder.arrange(vetted, ticket.id, day, 0), first)

        // The three saved cards come round again on the fourth question.
        repeat(3) { n ->
            click("Câu tiếp")
            ui.waitUntil(15000) { showing("Chọn nghĩa của ${cards[(2 - (n + 1)).mod(3)].word()}") == 1 }
        }
        ui.onNodeWithText("Chọn nghĩa của ticket").assertExists()
        assertEquals(QuizOrder.arrange(vetted, ticket.id, day, 3), shown())
    }
}
