package org.openlearntube

import androidx.compose.ui.test.*
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.text.Normalizer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibrarySearchUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun normalizedQueriesFindTheRightSavedContextWithoutEditingIt() {
        val dao=StudyDb.get(InstrumentationRegistry.getInstrumentation().targetContext).dao()
        val original="I can’t find my ticket at Gate F4."
        val other="My pass is at Gate F4."
        val meaning="vé lên tàu"
        fun add(sentence:String,word:String,gloss:String)=Card(
            source="f4-library-search-test",title="Library search test",start=3700,end=6500,sentence=sentence,
            lo=sentence.indexOf(word),hi=sentence.indexOf(word)+word.length,gloss=gloss,createdDay=today()
        )
        val a=runBlocking { dao.save(add(original,"ticket",meaning)) }
        val b=runBlocking { dao.save(add(other,"pass","thẻ ra vào")) }
        val originalRows=runBlocking { listOf(dao.card(a),dao.card(b),dao.schedule(a),dao.schedule(b)) }
        try {
            ui.onNode(hasText("Thư viện") and hasClickAction()).performClick()
            val list=ui.onNode(hasScrollToIndexAction())
            fun query(s:String) {
                val field=hasSetTextAction() and hasText("Tìm từ, nghĩa hoặc câu")
                list.performScrollToNode(field)
                ui.onNode(field).performScrollTo().performTextReplacement(s)
                // Free the viewport before checking results, including on 320x640 devices.
                val ime=WindowInsetsCompat.Type.ime()
                ui.runOnIdle {
                    val window=ui.activity.window
                    WindowCompat.getInsetsController(window,window.decorView).hide(ime)
                }
                ui.waitUntil(5_000) {
                    ui.runOnIdle { ViewCompat.getRootWindowInsets(ui.activity.window.decorView)?.isVisible(ime)!=true }
                }
            }
            fun result(s:String) {
                list.performScrollToNode(hasText(s))
                val node=ui.onNodeWithText(s)
                node.performScrollTo()
                ui.waitUntil(5_000) { node.isDisplayed() }
                node.assertIsDisplayed()
            }
            fun assertFiltered(s:String, expected:String, excluded:String) {
                query(s)
                result(expected)
                ui.onNodeWithText(excluded).assertDoesNotExist()
            }
            assertFiltered("can’t find",original,other)
            android.util.Log.i("OLT-F4Search","exactMatches=true")
            assertFiltered(Normalizer.normalize(meaning,Normalizer.Form.NFD),original,other)
            android.util.Log.i("OLT-F4Search","canonicalVietnameseMatches=true")
            assertFiltered("CAN'T   FIND",original,other)
            android.util.Log.i("OLT-F4Search","captionApostropheAndWhitespaceMatch=true")
            query("ve len tau")
            result("Không tìm thấy thẻ phù hợp.")
            ui.onNodeWithText(original).assertDoesNotExist()
            query("   ")
            result(other)
            result(original)
            assertEquals(originalRows,runBlocking { listOf(dao.card(a),dao.card(b),dao.schedule(a),dao.schedule(b)) })
            android.util.Log.i("OLT-F4Search","differentAccentsExcluded=true blankShowsAll=true roomUnchanged=true")
        } finally {
            runBlocking { dao.delete(a); dao.delete(b) }
        }
    }
}
