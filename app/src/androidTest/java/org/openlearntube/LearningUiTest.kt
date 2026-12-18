package org.openlearntube

import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

class LearningUiTest {
    private val ui by lazy { createAndroidComposeRule<MainActivity>() }
    @get:Rule val harness=TestRule { action, test ->
        if (test.methodName == "emptyQuizTracksCommittedCard") action else ui.apply(action,test)
    }
    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val room get()=StudyDb.get(app)
    private val db get()=room.dao()
    private val input=hasText("Điền từ hoặc cụm") and hasSetTextAction()
    private val empty=hasText("Lưu ít nhất một câu để tạo bài.")
    // Today's row and the quiz page share one name; the page says it as its heading.
    private val quiz=hasText("Quiz từ sổ từ") and isHeading()
    private val homeQuiz=hasText("Quiz từ sổ từ") and hasClickAction()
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
        Log.i("OLT-Quiz","step=$s elapsedMs=$ms")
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
            "quizHeading=${value{count(quiz)}} emptyHint=${value{count(empty)}} editable=${value{count(input)}} " +
            "field=${value{answerField()}}"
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
    /** The quiz field's text: only the fixture answers this test types, never a learner's data. */
    private fun answerField()=ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().map {
        it.config.getOrNull(SemanticsProperties.EditableText)?.text
    }
    /**
     * Sets the answer through the field's own SetText action and grades it only once the field holds it.
     * Typing at the cursor needs the field's input session, which the API 35 emulator has been seen to
     * drop between focus and the typed text, leaving an empty answer that grades as nothing at all.
     * Grading uses the button's semantics action for the same reason: this test is not measuring touch dispatch.
     */
    private fun answer(text:String){
        ui.onNode(input).performScrollTo().performTextReplacement(text)
        ui.waitUntil(5000){count(input and hasText(text))==1}
        ui.onNodeWithText("Kiểm tra").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
    }
    private fun eventCount(id:Long)=room.openHelper.readableDatabase
        .query("SELECT COUNT(*) FROM ReviewEvent WHERE card=?",arrayOf<Any>(id)).use{it.moveToFirst();it.getInt(0)}
    @Test fun saveReviewAndQuiz()=observe {
        mark("precondition")
        assertEquals("Requires an empty disposable study notebook",0,runBlocking{db.cards().first().size})
        ui.onNodeWithText("Học thử bài mẫu").performScrollTo().performClick()
        ui.waitUntil(20000){count(hasText("Tắt chế độ Học"))==1}
        ui.runOnIdle {val p=Playback.running.value!!;p.engine.pause();p.engine.seekTo(3300)}
        ui.waitUntil(5000){count(hasText("pick"))==1}
        ui.onNodeWithText("pick").performScrollTo().performClick()
        ui.onNodeWithText("Thêm từ sau").performScrollTo().performClick()
        ui.onNodeWithText("pick up",substring=false).assertExists()
        ui.waitUntil(20000){count(hasText("Đang mở từ điển…"))==0}
        ui.onNodeWithText("Nghĩa đã chọn hoặc ghi riêng").performScrollTo().performTextReplacement("đón ai đó")
        mark("saving");ui.onNodeWithText("Lưu từ và câu").assertIsDisplayed().performClick()
        fun fixture()=runBlocking{db.cards().first().singleOrNull()}?.takeIf{
            it.source==Sample.id && it.start==3000L && it.word()=="pick up" && it.gloss=="đón ai đó"
        }
        ui.waitUntil(10000){fixture()!=null}
        val saved=checkNotNull(fixture())
        ownedId=saved.id;expectedCard=saved
        mark("saved");ui.openTab("Hôm nay")
        // Today offers a review only once Room reports the saved card as due.
        ui.waitUntil(10000){ui.onAllNodesWithText("Ôn thẻ đến hạn").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithText("Ôn thẻ đến hạn").performScrollTo().performClick()
        val initial=checkNotNull(runBlocking{db.schedule(saved.id)})
        ui.onNodeWithText("Lật thẻ").performClick()
        mark("grading");ui.onNodeWithText("Nhớ").performScrollTo().performClick()
        ui.waitUntil(10000){runBlocking{db.schedule(saved.id)?.revision}==initial.revision+1 && eventCount(saved.id)==1}
        val before=checkNotNull(runBlocking{db.schedule(saved.id)})
        mark("grade-committed");ui.openTab("Hôm nay")
        openQuiz();ready(saved)
        mark("answering-wrong");answer("wrong")
        await(hasText("Chưa đúng. Hãy thử lại."))
        mark("wrong-confirmed");answer("pick up")
        await(hasText("Đúng!"))
        assertEquals(before,runBlocking{db.schedule(saved.id)});assertEquals(1,eventCount(saved.id))
        mark("correct-schedule-preserved")
    }
    @Test fun emptyQuizTracksCommittedCard() {
        assertEquals("Requires an empty disposable study notebook",0,runBlocking{db.cards().first().size})
        ActivityScenario.launch<MainActivity>(Intent(app,MainActivity::class.java)).use { activity ->
            val native=RealWindow(app.packageName)
            fun assertRoute(expected:String) {
                activity.onActivity { actual ->
                    assertEquals(expected,ViewModelProvider(actual)[Desk::class.java].page)
                }
            }
            // Today may place the Quiz row below a short screen; click scrolls like a screen reader would.
            native.click("Quiz từ sổ từ")
            native.requireTransition("quiz empty",present=listOf("Quiz từ sổ từ","Lưu ít nhất một câu để tạo bài."),
                enabled="Tìm video", forbidden="Điền từ hoặc cụm")
            assertRoute("quiz")
            mark("empty-before-insert")
            val fixture=Card(source=Sample.id,title="Fixture",start=3000,end=6000,sentence="A ticket.",
                lo=2,hi=8,gloss="vé",createdDay=today())
            val id=runBlocking{db.save(fixture)}
            ownedId=id
            mark("row-inserted")
            native.requireTransition("committed quiz card",present=listOf("Quiz từ sổ từ",fixture.cloze()),
                enabled="Điền từ hoặc cụm",forbidden="Lưu ít nhất một câu để tạo bài.",editable=true)
            assertRoute("quiz")
            runBlocking{db.delete(id)}; ownedId=null
            native.requireTransition("quiz empty after delete",present=listOf("Quiz từ sổ từ","Lưu ít nhất một câu để tạo bài."),
                enabled="Tìm video",forbidden="Điền từ hoặc cụm")
            assertRoute("quiz")
            mark("empty-after-delete")
            native.click("Tìm video")
            native.requireTransition("search route",present=listOf("Tìm video"),forbidden="Quiz từ sổ từ")
            assertRoute("search")
        }
    }

    // An actual window recomposer must apply changes across Room invalidations. Using the
    // simulated Compose clock here can instead run recompose inline on Room's executor.
    private class RealWindow(private val appPackage:String) {
        private val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        private fun descendants(node:AccessibilityNodeInfo,depth:Int=0):Sequence<AccessibilityNodeInfo> = sequence {
            if(node.isVisibleToUser)yield(node)
            if(depth<20) for(i in 0 until node.childCount) node.getChild(i)?.let { yieldAll(descendants(it,depth+1)) }
        }
        private fun nodes():List<AccessibilityNodeInfo> {
            if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
            val root=automation.rootInActiveWindow ?: return emptyList()
            return if(root.packageName?.toString()==appPackage) descendants(root).toList() else emptyList()
        }
        private fun label(node:AccessibilityNodeInfo,text:String) =
            node.text?.toString()==text || node.contentDescription?.toString()==text
        private fun await(stage:String,detail:()->String={""},check:(List<AccessibilityNodeInfo>)->Boolean) {
            val deadline=SystemClock.elapsedRealtime()+12_000L
            do {
                val visible=nodes()
                if(visible.isNotEmpty() && check(visible))return
                SystemClock.sleep(50)
            } while(SystemClock.elapsedRealtime()<deadline)
            error("Timed out at real quiz window stage: $stage"+detail())
        }
        /**
         * Scrolls the page through accessibility actions until [text] is on screen, like a screen
         * reader would. Each scroll settles before the next read, and the sweep runs forward and then
         * back once, because a scroll still in flight can carry the row past the viewport.
         */
        fun reveal(text:String) {
            await("window before reveal $text") { true }
            for(direction in listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
                for(step in 0 until 8) {
                    val visible=nodes()
                    if(visible.any { label(it,text) })return
                    val scroller=visible.firstOrNull { n -> n.actionList.any { it.id==direction } } ?: break
                    if(!scroller.performAction(direction))break
                    SystemClock.sleep(420)
                }
            }
            await("reveal $text") { nodes -> nodes.any { label(it,text) } }
        }
        private fun targets(nodes:List<AccessibilityNodeInfo>,text:String) =
            nodes.asSequence().filter { label(it,text) }.mapNotNull { target ->
                generateSequence(target){it.parent}.take(7).firstOrNull { it.isClickable && it.isEnabled }
            }.distinct().toList()
        /** Reveals [text], then clicks its single enabled clickable ancestor. */
        fun click(text:String) {
            reveal(text)
            await("click $text",detail={
                val visible=nodes()
                " (labels=${visible.count { label(it,text) }} targets=${targets(visible,text).size})"
            }) { nodes -> targets(nodes,text).singleOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)==true }
        }
        fun requireTransition(stage:String,present:List<String>,enabled:String?=null,forbidden:String,
            editable:Boolean=false) = await(stage) { nodes ->
            present.all { text->nodes.count { label(it,text) }==1 } &&
                nodes.none { label(it,forbidden) } &&
                (enabled==null || nodes.any { node->
                    label(node,enabled) && generateSequence(node){it.parent}.take(5).any {
                        it.isEnabled && if(editable) {
                            it.isEditable && it.actionList.any { action -> action.id==AccessibilityNodeInfo.ACTION_SET_TEXT }
                        } else it.isClickable
                    }
                })
        }
    }
}
