package org.openlearntube

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class LearningUiTest {
    @get:Rule(order=0) val journal=object:TestWatcher(){
        override fun starting(description:Description) {
            Log.i("OLT-QuizProbe","start=${description.methodName} ms=${SystemClock.elapsedRealtime()}")
            notebookObservation={stage,count ->
                Log.i("OLT-QuizProbe","stage=$stage count=$count ms=${SystemClock.elapsedRealtime()}")
            }
        }
        override fun finished(description:Description) {
            notebookObservation=null
        }
    }
    @get:Rule(order=1) val ui=createAndroidComposeRule<MainActivity>()
    private val room get()=StudyDb.get(ui.activity)
    private val db get()=room.dao()
    private val input=hasText("Điền từ hoặc cụm") and hasSetTextAction()
    private val empty=hasText("Lưu ít nhất một câu để tạo bài.")
    private val quiz=hasText("Quiz từ sổ từ")
    private val homeQuiz=hasText("Quiz từ câu đã lưu") and hasClickAction()
    private val started=SystemClock.elapsedRealtime()
    private var step="start"
    private val milestones=mutableListOf<String>()
    private var expectedCard:Card?=null
    private var ownedId:Long?=null
    @After fun cleanFixture(){
        // Runs after the test's diagnostics, without ever clearing an unrelated card.
        ownedId?.let{id->runBlocking{db.delete(id)}}
    }
    private fun mark(s:String){
        step=s
        val ms=SystemClock.elapsedRealtime()-started
        milestones+="$s:$ms"
        Log.i("OLT-Quiz","step=$s elapsedMs=$ms monotonicMs=${SystemClock.elapsedRealtime()}")
    }
    private fun count(m:SemanticsMatcher)=ui.onAllNodes(m).fetchSemanticsNodes().size
    private fun await(m:SemanticsMatcher)=ui.waitUntil(10000){count(m)==1}
    private fun route()=ui.runOnIdle{ViewModelProvider(ui.activity)[Desk::class.java].page}
    private fun observe(block:()->Unit){
        try{block()}catch(t:AssertionError){failWithState(t)}
        catch(t:androidx.compose.ui.test.ComposeTimeoutException){failWithState(t)}
    }
    private fun failWithState(cause:Throwable):Nothing{
        // Only fixed route names, counts and elapsed time. Never dump the semantics tree or DB rows.
        fun value(read:()->Any)=runCatching{read().toString()}.getOrDefault("unavailable")
        val state="step=$step elapsedMs=${SystemClock.elapsedRealtime()-started} route=${value{route()}} " +
            "dbCards=${value{runBlocking{db.cards().first().size}}} homeQuiz=${value{count(homeQuiz)}} " +
            "quizHeading=${value{count(quiz)}} emptyHint=${value{count(empty)}} editable=${value{count(input)}}"
        val visible=value{expectedCard?.let{count(hasText(it.cloze()))} ?: -1}
        throw AssertionError("Quiz observation: $state fixtureCloze=$visible milestones=${milestones.joinToString()}",cause)
    }
    private fun openQuiz(){
        await(homeQuiz);ui.onNode(homeQuiz).performScrollTo().performClick()
        mark("quiz-clicked");await(quiz)
    }
    private fun ready(card:Card){
        // Reading a DAO result does not imply that the new route and this card are rendered.
        ui.waitUntil(10000){
            count(quiz)==1 && count(input)==1 && count(hasText(card.cloze()))==1 && count(empty)==0
        }
        ui.onNode(input).performScrollTo().assertIsDisplayed().assertIsEnabled()
        mark("fixture-editable")
    }
    private fun eventCount(id:Long)=room.openHelper.readableDatabase
        .query("SELECT COUNT(*) FROM ReviewEvent WHERE card=?",arrayOf<Any>(id)).use{it.moveToFirst();it.getInt(0)}
    @Test fun saveReviewAndQuiz()=observe {
        mark("precondition")
        assertEquals("Requires an empty disposable study notebook",0,runBlocking{db.cards().first().size})
        ui.onNodeWithText("Học thử bài mẫu cục bộ").performScrollTo().performClick()
        ui.waitUntil(20000){count(hasText("Bật chế độ Học"))==1}
        ui.onNodeWithText("Bật chế độ Học").performClick()
        ui.runOnIdle {val p=Playback.running.value!!;p.engine.pause();p.engine.seekTo(3300)}
        ui.waitUntil(5000){count(hasText("pick"))==1}
        ui.onNodeWithText("pick").performScrollTo().performClick()
        ui.onNodeWithText("Thêm từ sau").performScrollTo().performClick()
        ui.onNodeWithText("pick up",substring=false).assertExists()
        ui.waitUntil(20000){count(hasText("Đang mở từ điển…"))==0}
        ui.onNodeWithText("Nghĩa đã chọn hoặc ghi riêng").performScrollTo().performTextReplacement("đón ai đó")
        mark("saving");ui.onNodeWithText("Lưu từ và câu").performScrollTo().performClick()
        fun fixture()=runBlocking{db.cards().first().singleOrNull()}?.takeIf{
            it.source==Sample.id && it.start==3000L && it.word()=="pick up" && it.gloss=="đón ai đó"
        }
        ui.waitUntil(10000){fixture()!=null}
        val saved=checkNotNull(fixture())
        ownedId=saved.id;expectedCard=saved
        mark("saved");ui.onNodeWithText("Hôm nay").performClick()
        ui.onNodeWithText("Ôn thẻ đến hạn").performScrollTo().performClick()
        val initial=checkNotNull(runBlocking{db.schedule(saved.id)})
        ui.onNodeWithText("Lật thẻ").performClick()
        mark("grading");ui.onNodeWithText("Nhớ").performScrollTo().performClick()
        ui.waitUntil(10000){runBlocking{db.schedule(saved.id)?.revision}==initial.revision+1 && eventCount(saved.id)==1}
        val before=checkNotNull(runBlocking{db.schedule(saved.id)})
        mark("grade-committed");ui.onNodeWithText("Hôm nay").performClick()
        openQuiz();ready(saved)
        ui.onNode(input).performTextInput("wrong")
        ui.onNodeWithText("Kiểm tra").performScrollTo().performClick()
        ui.onNodeWithText("Chưa đúng. Hãy thử lại.").assertExists()
        mark("wrong-confirmed");ui.onNode(input).performTextReplacement("pick up")
        ui.onNodeWithText("Kiểm tra").performScrollTo().performClick()
        ui.onNodeWithText("Đúng!").assertExists()
        assertEquals(before,runBlocking{db.schedule(saved.id)});assertEquals(1,eventCount(saved.id))
        mark("correct-schedule-preserved")
    }
    @Test fun emptyQuizTracksCommittedCard()=observe {
        assertEquals("Requires an empty disposable study notebook",0,runBlocking{db.cards().first().size})
        openQuiz();await(empty);ui.onNode(input).assertDoesNotExist()
        ui.onNodeWithText("Tìm video").assertIsEnabled()
        mark("empty-before-insert")
        val card=Card(source=Sample.id,title="Fixture",start=3000,end=6000,sentence="A ticket.",lo=2,hi=8,gloss="vé",createdDay=today())
        val id=runBlocking{db.save(card)}
        ownedId=id;expectedCard=card
        // Hold the route constant: Room invalidation must deliver the added row to this open quiz.
        mark("row-inserted");ready(card);assertEquals("quiz",route())
        runBlocking{db.delete(id)};ownedId=null
        await(empty);ui.onNode(input).assertDoesNotExist();assertEquals("quiz",route())
        mark("empty-after-delete");ui.onNodeWithText("Tìm video").performClick()
        await(hasText("Tìm video") and !hasClickAction());assertEquals("search",route())
    }
}
