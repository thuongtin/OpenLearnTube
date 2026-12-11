package org.openlearntube

import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

/** Opt-in, disposable device only. Seed data is a precondition, not evidence of user downloads. */
class LibraryActionsUiTest {
    companion object {
        private const val A="Keep your ticket on the platform."
        private const val B="Your concert ticket is ready."
        private const val INITIAL="vé"
        private const val EDITED="vé lên tàu"
        private const val HISTORY="Xóa lịch sử xem, giữ lại thẻ và bài tải?"
        private const val BULK_ACTION="Xóa toàn bộ thẻ và lịch ôn"
        private const val BULK="Xóa vĩnh viễn mọi thẻ, lịch ôn và các lượt ôn đã ghi? Lịch sử xem và bài tải được giữ lại."
        @JvmStatic @BeforeClass fun optIn(){
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("libraryFixture"))
            check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        }
    }
    private val ui by lazy { createAndroidComposeRule<MainActivity>() }
    @get:Rule val harness = TestRule { base, description ->
        if (description.methodName in setOf("clearHistory", "deleteOne", "clearNotebook")) base else ui.apply(base, description)
    }
    private val ctx get()=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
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
    private fun library()=ui.openTab("Thư viện")
    private fun vocab()=ui.openTab("Sổ từ")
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
        val before=resume("seeded");vocab();filter("platform");action("Sửa")
        contextLabel(A);inDialog(hasSetTextAction()).performTextReplacement("discard this");answer("Hủy")
        assertEquals(before,snapshot())
        action("Sửa");contextLabel(A);inDialog(hasSetTextAction()).performTextReplacement(EDITED);answer("Lưu")
        val expected=before.transform("Card"){rs->rs.map{r->if(r[5]==A)r.toMutableList().apply{set(8,EDITED)} else r}}
        until{snapshot()==expected}
        filter("concert");action("Sửa");contextLabel(B);inDialog(hasSetTextAction()).assertTextContains(INITIAL);answer("Hủy")
        action("Xóa thẻ");contextLabel(B);dialogText("các lượt ôn");answer("Hủy")
        library();action("Xóa lịch sử");dialogText(HISTORY);answer("Hủy")
        vocab();action(BULK_ACTION);dialogText(BULK);answer("Hủy")
        checkpoint("edited",expected) // The next process checks the cancelled operations again.
    }
    @Test fun clearHistory() {
        val before = resume("edited")
        val expected = before.transform("Lesson") { emptyList() }
        ActivityScenario.launch(MainActivity::class.java).use {
            val native = NativeLibraryUi(ctx.packageName)
            native.click("Thư viện")
            val history = native.click("Xóa lịch sử")
            val dialogWindow = native.visible(HISTORY, otherThan = history.window).windowId
            native.click("Xóa", window = dialogWindow)
            native.waitFor("history rows cleared and all other rows and packs unchanged") { snapshot() == expected }
            native.assertActionDisabled("Xóa lịch sử", history)
            checkpoint("historyCleared", expected)
        }
    }

    /** Exercise the real Compose recomposer and window stack, not the simulated test frame clock. */
    private class NativeLibraryUi(private val appPackage: String) {
        private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

        private fun root(): AccessibilityNodeInfo? {
            if (android.os.Build.VERSION.SDK_INT >= 33) automation.clearCache()
            return automation.rootInActiveWindow
        }

        private fun descendants(node: AccessibilityNodeInfo, depth: Int = 0): Sequence<AccessibilityNodeInfo> =
            sequence {
                yield(node)
                if (depth < 20) for (index in 0 until node.childCount) {
                    node.getChild(index)?.let { yieldAll(descendants(it, depth + 1)) }
                }
            }

        fun waitFor(label: String, predicate: () -> Boolean) {
            find(label) { if (predicate()) Unit else null }
        }

        private fun <T : Any> find(label: String, query: () -> T?): T {
            val deadline = SystemClock.elapsedRealtime() + 12_000
            do {
                query()?.let { return it }
                SystemClock.sleep(50)
            } while (SystemClock.elapsedRealtime() < deadline)
            val root = root()
            val ui = root?.let { descendants(it).mapNotNull { n ->
                (n.text ?: n.contentDescription)?.let { text ->
                    "${n.className}:$text [visible=${n.isVisibleToUser}, enabled=${n.isEnabled}]"
                }
            }.take(24).toList() }
            error("Timed out waiting for $label; root=${root?.packageName}/${root?.windowId}; fixture UI=$ui")
        }

        private fun nodes(label: String, window: Int?, otherThan: Int? = null, substring: Boolean = false): Sequence<AccessibilityNodeInfo> {
            val root = root() ?: return emptySequence()
            if (root.packageName?.toString() != appPackage || (window != null && root.windowId != window) ||
                root.windowId == otherThan
            ) return emptySequence()
            return descendants(root).filter { n ->
                n.isVisibleToUser && listOfNotNull(n.text, n.contentDescription).any { text ->
                    if (substring) text.contains(label) else text.toString() == label
                }
            }
        }

        fun visible(label: String, otherThan: Int? = null, window: Int? = null, substring: Boolean = false): AccessibilityNodeInfo =
            find(label) { nodes(label, window, otherThan, substring).singleOrNull() }

        data class ActionTarget(val window: Int, val ancestorDepth: Int, val className: String)

        private fun actionable(label: String, window: Int?): IndexedValue<AccessibilityNodeInfo>? =
            nodes(label, window).mapNotNull { target ->
                generateSequence(target) { it.parent }.withIndex().take(7)
                    .firstOrNull { (_, node) -> node.isClickable && node.isEnabled &&
                        node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK } }
            }.distinctBy { it.value }.singleOrNull()

        fun click(label: String, window: Int? = null, scroll: Boolean = false): ActionTarget {
            val (depth, node) = if (scroll) scrollTo("$label enabled, actionable") { actionable(label, window) }
                else find("$label enabled, actionable") { actionable(label, window) }
            assertTrue("Android rejected action: $label", node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            return ActionTarget(node.windowId, depth, node.className.toString())
        }

        private fun appRoot(): AccessibilityNodeInfo? = root()?.takeIf { it.packageName?.toString() == appPackage }

        private fun <T : Any> scrollTo(
            label: String,
            direction: Int = AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,
            query: () -> T?
        ): T {
            // A scroll can land on the page before the target is composed (a tab that is still
            // switching), carrying the target past the viewport. Sweep back the other way once.
            val reverse = if (direction == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            for (sweep in listOf(direction, reverse)) {
                for (step in 0 until 8) {
                    query()?.let { return it }
                    val scroller = appRoot()?.let { root -> descendants(root).filter { n ->
                        n.isVisibleToUser && n.isScrollable && n.actionList.any { it.id == sweep }
                    }.singleOrNull() } ?: break
                    if (!scroller.performAction(sweep)) break
                    SystemClock.sleep(420)
                }
            }
            return find(label, query)
        }

        fun waitForWindow(window: Int) {
            find("Library window after dialog dismissal") { appRoot()?.takeIf { it.windowId == window } }
        }

        fun filterNotebook(value: String, fromBelow: Boolean = false) {
            val window = find("Library window") { appRoot() }.windowId
            fun editor() = appRoot()?.takeIf { it.windowId == window }?.let { root -> descendants(root).filter {
                it.isVisibleToUser && it.isEnabled && it.isEditable &&
                    it.actionList.any { action -> action.id == AccessibilityNodeInfo.ACTION_SET_TEXT }
            }.singleOrNull() }
            val direction = if (fromBelow) AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                            else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            scrollTo("notebook filter visible", direction) { editor() }
            val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value) }
            var rejected = 0
            // A lazy row can detach between traversal and delivery. Reacquire only after a
            // rejected idempotent set; after acceptance, read back rather than submitting again.
            find("notebook filter accepted (rejected action count is in log)") {
                val field = editor() ?: return@find null
                if (field.text?.toString() == value) Unit
                else if (field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) Unit
                else {
                    Log.i("OLT-Library", "filterSetRejected=${++rejected}")
                    null
                }
            }
            find("notebook filter text reflected") { editor()?.takeIf { it.text?.toString() == value } }
            Log.i("OLT-Library", "filterTextReflected=true filterSetRejections=$rejected")
        }

        /** Waits until [label] is no longer in [before]'s window at all, visible or scrolled away. */
        fun assertActionGone(label: String, before: ActionTarget) {
            find("$label removed after the database changes") {
                appRoot()?.takeIf { it.windowId == before.window }?.takeIf { root ->
                    descendants(root).none { n -> listOfNotNull(n.text, n.contentDescription).any { it.toString() == label } }
                }
            }
        }

        fun assertActionDisabled(label: String, before: ActionTarget) {
            find("$label disabled after the database changes") {
                nodes(label, before.window).mapNotNull { target ->
                    generateSequence(target) { it.parent }.drop(before.ancestorDepth).firstOrNull()
                }.filter { it.className.toString() == before.className && !it.isEnabled }
                    .distinct().singleOrNull()
            }
        }
    }
    @Test fun deleteOne() {
        val cleared=resume("historyCleared");assertTrue(cleared.rows("Lesson").isEmpty())
        // Separate sentinel history row: later deletions must preserve *non-empty* history.
        runBlocking {dao.visit(Lesson("lib-sentinel","Fixture history after clear",2345,102))}
        val before = snapshot()
        val id = before.rows("Card").single{it[5]==A}[0]
        val expected = before.transform("Card"){it.filter{r->r[0]!=id}}
            .transform("ReviewState"){it.filter{r->r[0]!=id}}.transform("ReviewEvent"){it.filter{r->r[1]!=id}}
        ActivityScenario.launch(MainActivity::class.java).use {
            val native = NativeLibraryUi(ctx.packageName)
            native.click("Sổ từ")
            native.filterNotebook("platform")
            val library = native.click("Xóa thẻ", scroll = true)
            val dialog = native.visible(A, otherThan = library.window, substring = true).windowId
            native.visible("At the station · 0:00", window = dialog, substring = true)
            native.visible("các lượt ôn", window = dialog, substring = true)
            native.click("Xóa", window = dialog)
            native.waitFor("selected card and only its review data deleted") { snapshot() == expected }
            assertEquals(B, expected.rows("Card").single()[5])
            assertEquals(1, expected.rows("ReviewEvent").size)
            checkpoint("oneDeleted", expected)
        }
    }
    @Test fun clearNotebook() {
        val before = resume("oneDeleted")
        val expected = listOf("Card", "ReviewState", "ReviewEvent").fold(before) { s, table ->
            s.transform(table) { emptyList() }
        }
        // Independently observe an already-subscribed Room Flow. A fresh query can see an
        // empty database even if invalidation has not reached a collector. App UI is still
        // checked separately in its real Android window.
        val observedCount = AtomicInteger(-1)
        val observer = CoroutineScope(Dispatchers.Default).launch {
            dao.cards().collect { observedCount.set(it.size) }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val native = NativeLibraryUi(ctx.packageName)
                native.click("Sổ từ")
                native.waitFor("Room observer saw the original card") {
                    observedCount.get() == before.rows("Card").size
                }
                native.filterNotebook("concert")
                val edit = native.click("Sửa", scroll = true)
                val editDialog = native.visible(B, otherThan = edit.window, substring = true).windowId
                native.visible("At the station · 0:03", window = editDialog, substring = true)
                native.click("Hủy", window = editDialog)
                native.waitForWindow(edit.window)
                // Bulk means all, even with no visible matching card.
                native.filterNotebook("no-fixture-matches", fromBelow = true)
                val bulk = native.click(BULK_ACTION, scroll = true)
                val dialog = native.visible(BULK, otherThan = bulk.window, substring = true).windowId
                native.click("Xóa", window = dialog)
                native.waitFor("bulk deletion committed while history and pack stayed intact") { snapshot() == expected }
                Log.i("OLT-Library", "bulkDbCommitted=true")
                native.waitFor("Room observer emitted no cards after the commit") { observedCount.get() == 0 }
                Log.i("OLT-Library", "bulkRoomObservedEmpty=true")
                // With no card left the reset has nothing to clear, so the notebook drops it and shows its empty state.
                native.assertActionGone(BULK_ACTION, bulk)
                native.visible("Sổ từ đang trống.", window = bulk.window)
                Log.i("OLT-Library", "bulkActionGone=true")
                checkpoint("allDeleted", expected)
            }
        } finally {
            runBlocking { observer.cancelAndJoin() }
        }
    }
    @Test fun coldFinal(){
        val s=resume("allDeleted");library()
        val history = hasText("Fixture history after clear") and hasText("Dừng ở 0:02")
        locate(history)
        ui.onNode(history).assertIsDisplayed()

        // Validation starts only for viewport rows. On a compact screen the heading
        // can be visible while the actual pack row is still outside the viewport.
        val open = hasTestTag("offline-pack-open-audio-" + Sample.read(ctx).id)
        locate(open)
        val packAction = ui.onNode(open)
        packAction.performScrollTo().assertIsDisplayed()
        Log.i("OLT-Library", "coldFinalPackActionInViewport=true")
        until {
            ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size == 1 &&
                ui.onAllNodesWithText("Sẵn sàng học offline").fetchSemanticsNodes().size == 1
        }
        packAction.assertIsEnabled().assertIsDisplayed()
        Log.i("OLT-Library", "coldFinalPackReady=true")
        ui.openTab("Hôm nay")
        // Today shows its empty state for a notebook without cards; the counters appear once a card exists.
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Sổ từ đang trống. Mở một bài, chạm vào một từ trong phụ đề rồi lưu từ đầu tiên.").fetchSemanticsNodes().size == 1 }
        checkpoint("coldFinal",s)
    }
}
