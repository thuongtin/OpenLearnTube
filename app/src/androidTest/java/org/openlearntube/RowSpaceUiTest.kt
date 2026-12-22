package org.openlearntube

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.openlearntube.ui.Dimens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * U10, U11, U13, U14 and U16: a button that acts on a row sits on that row when there is room,
 * instead of taking a full-width row of its own, and the Thư viện tabs narrow the list to one section.
 */
class RowSpaceUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val dao get()=StudyDb.get(ui.activity).dao()
    private val owned=mutableListOf<Long>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun press(label:String)=button(label).scrollIntoView().performClick()
    private fun bounds(matcher:SemanticsMatcher):Rect=ui.onNode(matcher).fetchSemanticsNode().boundsInRoot
    private fun dp(px:Float):Dp=with(ui.density) { px.toDp() }
    private val fontScale get()=ui.density.fontScale
    /** A tablet window at default text, where every one of these rows has room for its button. */
    private val roomy get()=ui.activity.resources.configuration.screenWidthDp>=600 && fontScale<=1f

    private fun save(word:String,sentence:String):Card=runBlocking {
        val start=sentence.indexOf(word).also { check(it>=0) }
        val id=dao.save(Card(source=Sample.id,title="Row space fixture",start=3000L,end=6000L,sentence=sentence,
            lo=start,hi=start+word.length,gloss="Nghĩa mẫu.",createdDay=today()))
        owned.add(id)
        checkNotNull(dao.card(id))
    }

    @After fun cleanup() { runBlocking { owned.forEach { dao.delete(it) } } }

    /**
     * The button follows the field on its line exactly when [fitsBeside] says the row has room: the row is
     * the field, the gap and the button side by side, and the field alone in a column.
     */
    private fun assertFollows(field:Rect,action:Rect,needs:Dp) {
        val beside=action.left>=field.right && action.center.y in field.top..field.bottom
        if(beside) assertTrue("button beside the field in a ${dp(action.right-field.left)} row",
            fitsBeside(dp(action.right-field.left),fontScale,needs))
        else {
            assertTrue("button $action neither beside nor below the field $field",action.top>=field.bottom)
            assertFalse("button below the field in a ${dp(field.width)} row",fitsBeside(dp(field.width),fontScale,needs))
        }
        if(roomy) assertTrue("a tablet at default text keeps the button beside the field",beside)
    }

    @Test fun searchButtonSitsAtTheEndOfTheField() {
        ui.openTab("Tìm")
        val field=bounds(hasText("Từ khóa hoặc liên kết YouTube") and hasSetTextAction())
        assertFollows(field,bounds(hasText("Tìm hoặc mở") and hasClickAction()),480.dp)
    }

    @Test fun quizCheckSitsAtTheEndOfTheAnswer() {
        assertEquals(0,runBlocking { dao.cards().first().size })
        save("water","Please bring water.")
        save("ticket","Keep your ticket safe.")
        press("Quiz từ sổ từ")
        ui.waitUntil(15000) { ui.onAllNodes(hasText("Điền từ hoặc cụm") and hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        val field=bounds(hasText("Điền từ hoặc cụm") and hasSetTextAction())
        assertFollows(field,bounds(hasText("Kiểm tra") and hasClickAction()),320.dp)
        // Still the same check: a wrong answer is still marked as one.
        ui.onNode(hasText("Điền từ hoặc cụm") and hasSetTextAction()).performTextInput("tick")
        press("Kiểm tra")
        ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
    }

    @Test fun notebookActionsAreNamedAndWhole() {
        assertEquals(0,runBlocking { dao.cards().first().size })
        save("ticket","Can you pick up my ticket?")
        ui.openTab("Sổ từ")
        ui.waitUntil(10000) { ui.onAllNodes(hasText("ticket")).fetchSemanticsNodes().isNotEmpty() }
        val source=bounds(hasText("Row space fixture",substring=true))
        for(label in listOf("Nghe lại đoạn gốc","Sửa","Xóa thẻ")) {
            val action=bounds(hasText(label) and hasClickAction())
            assertTrue("$label at $action is not under the source $source",action.top>=source.bottom)
            assertTrue("$label is ${dp(action.width)} wide",dp(action.width)>=Dimens.touch-0.5.dp)
        }
    }

    @Test fun lookupSpeakButtonFollowsTheWord() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        press("Học thử bài mẫu")
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000L) } }
        // Lessons open in study mode, so the switch offers to leave it.
        button("Tắt chế độ Học").assertExists()
        ui.waitUntil(10000) { ui.onAllNodes(hasText("ticket") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        press("ticket")
        val term=hasText("ticket") and isHeading()
        ui.waitUntil(10000) { ui.onAllNodes(term).fetchSemanticsNodes().isNotEmpty() }
        val speak=(hasText("Nghe cách đọc") or hasText("Máy chưa có giọng đọc tiếng Anh") or hasText("Đang kiểm tra giọng đọc tiếng Anh…")) and
            hasClickAction()
        val word=bounds(term);val action=bounds(speak)
        val sameLine=action.left>=word.right && action.center.y in word.top..word.bottom
        assertTrue("speak button $action is neither after nor below the word $word",sameLine || action.top>=word.bottom)
        if(roomy) assertTrue("a tablet keeps the speak button after the word",sameLine)
        press("Đóng bảng tra")
    }

    @Test fun libraryTabsShowOneSection() {
        ui.openTab("Thư viện")
        ui.waitForIdle()
        fun tab(label:String)=ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes()
        // Wide windows show the sections side by side, with no tabs at all.
        if(ui.activity.resources.configuration.screenWidthDp>=840) { assertTrue(tab("Gói đã tải").isEmpty());return }
        press("Gói đã tải")
        ui.onNodeWithText("Gói đã tải (",substring=true).assertExists()
        ui.onAllNodes(hasText("Bài đã mở (",substring=true)).assertCountEquals(0)
        press("Tất cả")
        ui.onNodeWithText("Bài đã mở (",substring=true).assertExists()
    }
}
