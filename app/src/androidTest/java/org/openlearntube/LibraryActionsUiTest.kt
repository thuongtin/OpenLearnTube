package org.openlearntube

import android.os.Process
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Callable
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

/** Opt-in, disposable device only. Seed data is a precondition, not evidence of user downloads. */
class LibraryActionsUiTest {
    companion object {
        private const val A="Keep your ticket on the platform."
        private const val B="Your concert ticket is ready."
        private const val INITIAL="vé"
        private const val EDITED="vé lên tàu"
        private const val HISTORY="Xóa lịch sử xem, giữ lại thẻ và bài tải?"
        private const val BULK="Xóa vĩnh viễn mọi thẻ, lịch ôn và các lượt ôn đã ghi? Lịch sử xem và bài tải được giữ lại."
        @JvmStatic @BeforeClass fun optIn(){
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("libraryFixture"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ctx get()=ui.activity.applicationContext
    private val room get()=StudyDb.get(ctx)
    private val dao get()=room.dao()
    private val packRoot get()=File(ctx.noBackupFilesDir,"packs")
    private val receipt get()=File(ctx.cacheDir,"library-fixture-receipt")
    private fun sha(b:ByteArray)=MessageDigest.getInstance("SHA-256").digest(b).joinToString(""){"%02x".format(it)}
    private data class Snapshot(val tables:Map<String,List<List<String>>>, val files:Map<String,String>){
        fun rows(name:String)=tables.getValue(name)
        fun transform(name:String, f:(List<List<String>>)->List<List<String>>)=copy(tables=tables+(name to f(rows(name))))
    }
    private fun snapshot():Snapshot{
        val rows=room.runInTransaction(Callable {
            LocalRestore.tables.associate { t ->
                val rs=room.openHelper.readableDatabase.query("SELECT ${t.columns} FROM ${t.name} ORDER BY ${t.order}").use { c->
                    buildList {while(c.moveToNext())add(List(c.columnCount){c.getString(it)})}
                }
                t.name to rs
            }
        })
        val files=packRoot.walkTopDown().filter{it.isFile}.associate{it.relativeTo(packRoot).path to sha(it.readBytes())}.toSortedMap()
        return Snapshot(rows,files)
    }
    private fun digest(s:Snapshot)=sha(JSONArray().apply {
        s.tables.toSortedMap().forEach { (table,rows)->put(table);put(JSONArray(rows)) }
        s.files.forEach{(name,hash)->put(name);put(hash)}
    }.toString().toByteArray())
    private fun checkpoint(stage:String,s:Snapshot){
        assertEquals(s,snapshot())
        receipt.writeText("$stage\n${Process.myPid()}\n${digest(s)}")
        Log.i("OLT-Library","stage=$stage lessons=${s.rows("Lesson").size} cards=${s.rows("Card").size} states=${s.rows("ReviewState").size} events=${s.rows("ReviewEvent").size} packFiles=${s.files.size}")
    }
    private fun resume(stage:String):Snapshot {
        val r=receipt.readLines();assertEquals(stage,r[0]);assertNotEquals(Process.myPid(),r[1].toInt())
        return snapshot().also{assertEquals("cold snapshot: $stage",r[2],digest(it))}
    }
    private fun until(f:()->Boolean)=ui.waitUntil(12000,f)
    private fun library()=ui.onNode(hasText("Thư viện") and hasClickAction()).performClick()
    private fun locate(m:SemanticsMatcher){
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(m)
    }
    private fun action(label:String){
        val m=hasText(label) and hasClickAction()
        if(label=="Xóa lịch sử"){
            // This action belongs to the first lazy item; do not search past a partially visible header.
            ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            until{ui.onAllNodes(m).fetchSemanticsNodes().size==1}
        }else locate(m)
        val node=ui.onNode(m)
        node.performScrollTo()
        until{node.isDisplayed()}
        node.assertIsEnabled().performClick()
    }
    private fun filter(text:String){
        locate(hasSetTextAction())
        ui.onNode(hasSetTextAction()).performScrollTo().performTextReplacement(text)
        ui.runOnIdle{ui.activity.window.insetsController?.hide(android.view.WindowInsets.Type.ime())}
        until{ui.runOnIdle{!ui.activity.window.decorView.rootWindowInsets.isVisible(android.view.WindowInsets.Type.ime())}}
    }
    private fun inDialog(m:SemanticsMatcher)=ui.onNode(m and hasAnyAncestor(isDialog()))
    private fun dialogText(label:String)=inDialog(hasText(label,substring=true)).assertExists()
    private fun answer(label:String)=inDialog(hasText(label) and hasClickAction()).performClick()
    private fun contextLabel(sentence:String){
        val found=ui.onAllNodes(hasAnyAncestor(isDialog()) and hasText(sentence,substring=true)).fetchSemanticsNodes().isNotEmpty()
        Log.i("OLT-Library","contextInDialog=$found")
        dialogText(sentence)
        dialogText("At the station · "+if(sentence==A)"0:00" else "0:03")
    }
    @Test fun seed() {
        val clean=snapshot();assertTrue(clean.tables.values.all{it.isEmpty()});assertTrue(clean.files.isEmpty());assertFalse(receipt.exists())
        val day=today()
        runBlocking {
            val v=Sample.read(ctx)
            dao.visit(Lesson(v.id,v.title,3200,100));dao.visit(Lesson("lib-fixture-2","Library fixture",1000,101))
            dao.bookmark(Bookmark(v.id,v.title));dao.transcript(v.id,v.en!!);dao.transcript(v.id,v.vi!!)
            DownloadRepository(ctx,dao).download(v,"audio",true){}
            fun card(text:String,start:Long)=Card(source=v.id,title=v.title,start=start,end=start+3000,sentence=text,lo=text.indexOf("ticket"),hi=text.indexOf("ticket")+6,gloss=INITIAL,createdDay=day-3)
            val a=dao.save(card(A,0));val b=dao.save(card(B,3000))
            assertTrue(dao.grade(a,0,5,day-2));assertTrue(dao.grade(a,1,5,day-1));assertTrue(dao.grade(b,0,2,day))
        }
        val s=snapshot()
        assertEquals(listOf(1,2,2,6,2,2,3,1),LocalRestore.tables.map{s.rows(it.name).size})
        assertEquals(setOf("audio","lesson.json"),s.files.keys.map{File(it).name}.toSet())
        checkpoint("seeded",s)
    }
    @Test fun edit() {
        val before=resume("seeded");library();filter("platform");action("Sửa")
        contextLabel(A);inDialog(hasSetTextAction()).performTextReplacement("discard this");answer("Hủy")
        assertEquals(before,snapshot())
        action("Sửa");contextLabel(A);inDialog(hasSetTextAction()).performTextReplacement(EDITED);answer("Lưu")
        val expected=before.transform("Card"){rs->rs.map{r->if(r[5]==A)r.toMutableList().apply{set(8,EDITED)} else r}}
        until{snapshot()==expected}
        filter("concert");action("Sửa");contextLabel(B);inDialog(hasSetTextAction()).assertTextContains(INITIAL);answer("Hủy")
        action("Xóa thẻ");contextLabel(B);dialogText("các lượt ôn");answer("Hủy")
        action("Xóa lịch sử");dialogText(HISTORY);answer("Hủy")
        action("Xóa toàn bộ thẻ và lịch ôn");dialogText(BULK);answer("Hủy")
        checkpoint("edited",expected) // The next process checks the cancelled operations again.
    }
    @Test fun clearHistory() {
        val before=resume("edited");library()
        action("Xóa lịch sử");dialogText(HISTORY);answer("Xóa")
        val expected=before.transform("Lesson"){emptyList()};until{snapshot()==expected}
        ui.onNodeWithText("Xóa lịch sử").assertIsNotEnabled()
        checkpoint("historyCleared",expected)
    }
    @Test fun deleteOne() {
        val cleared=resume("historyCleared");assertTrue(cleared.rows("Lesson").isEmpty())
        // Separate sentinel history row: later deletions must preserve *non-empty* history.
        runBlocking {dao.visit(Lesson("lib-sentinel","Fixture history after clear",2345,102))}
        val before=snapshot();library();filter("platform");action("Xóa thẻ");contextLabel(A)
        dialogText("các lượt ôn");answer("Xóa")
        val id=before.rows("Card").single{it[5]==A}[0]
        val expected=before.transform("Card"){it.filter{r->r[0]!=id}}
            .transform("ReviewState"){it.filter{r->r[0]!=id}}.transform("ReviewEvent"){it.filter{r->r[1]!=id}}
        until{snapshot()==expected}
        assertEquals(B,expected.rows("Card").single()[5]);assertEquals(1,expected.rows("ReviewEvent").size)
        checkpoint("oneDeleted",expected)
    }
    @Test fun clearNotebook() {
        val before=resume("oneDeleted");library()
        filter("concert");action("Sửa");contextLabel(B);answer("Hủy")
        filter("no-fixture-matches") // Bulk means all, even with no visible matching card.
        action("Xóa toàn bộ thẻ và lịch ôn");dialogText(BULK);answer("Xóa")
        val expected=listOf("Card","ReviewState","ReviewEvent").fold(before){s,t->s.transform(t){emptyList()}}
        until{snapshot()==expected}
        ui.onNodeWithText("Xóa toàn bộ thẻ và lịch ôn").assertIsNotEnabled()
        checkpoint("allDeleted",expected)
    }
    @Test fun coldFinal(){
        val s=resume("allDeleted");library()
        locate(hasText("Fixture history after clear · 2s"));ui.onNodeWithText("Fixture history after clear · 2s").assertExists()
        locate(hasText("Gói đã tải"));until{ui.onAllNodesWithText("Sẵn sàng học offline").fetchSemanticsNodes().isNotEmpty()}
        locate(hasText("Học gói"));ui.onNodeWithText("Học gói").assertIsEnabled()
        ui.onNode(hasText("Hôm nay") and hasClickAction()).performClick()
        ui.onNodeWithText("0 thẻ đến hạn · 0 lượt ôn · 0 thẻ mới").assertExists()
        checkpoint("coldFinal",s)
    }
}
