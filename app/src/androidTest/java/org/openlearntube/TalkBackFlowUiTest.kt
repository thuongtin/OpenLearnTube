package org.openlearntube

import android.util.Log
import androidx.compose.ui.semantics.Role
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

/**
 * Regressions for the Pad TalkBack session on e2b8f35 (pad-talkback-e2b8f35-20261208):
 * phrase changes, saves and closing the lookup were silent or only said "Cleared text",
 * tabs had no selected state, caption rows had no role, and a caption tap started continuous
 * playback that moved the cue on before a screen reader user reached the word chips.
 */
class TalkBackFlowUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val dao get()=StudyDb.get(ui.activity).dao()
    private val desk:Desk by lazy { ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] } }
    private val sentence="They have really long trunks."
    private val line=Line(3000,6000,sentence)
    private val owned=mutableListOf<Long>()
    private val SAVED="Đã lưu vào sổ từ."

    @After fun clean() {
        ScreenReader.touchExplorationOverride=null
        runBlocking { owned.forEach { dao.delete(it) } }
        Playback.running.value?.let { service -> ui.runOnIdle { service.continuous(); service.engine.pause() } }
    }

    private fun button(label:String)=hasText(label) and hasClickAction() and !hasSetTextAction()
    private fun click(label:String) {
        val node=ui.onNode(button(label))
        // The lookup footer is fixed below its scrolling body.
        if(ui.onAllNodes(button(label) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) node.performScrollTo()
        node.performClick()
    }
    private fun await(matcher:SemanticsMatcher,timeout:Long=20_000)=
        ui.waitUntil(timeout) { ui.onAllNodes(matcher).fetchSemanticsNodes().size==1 }
    private fun lookupSettled():Boolean { val d=desk; return ui.runOnIdle { d.selection!=null && !d.lookupBusy } }

    private fun openLesson() {
        click("Học thử bài mẫu")
        await(button("Tắt chế độ Học"))
        ui.runOnIdle {
            val player=checkNotNull(Playback.running.value).engine
            player.pause()
            player.seekTo(3300)
            val sample=checkNotNull(Playback.activeSource.value).also { check(it.id==Sample.id) }
            Playback.activeSource.value=sample.copy(en=Track("en",false,listOf(line)),vi=null)
        }
        await(button("long"))
    }

    // Poll through the compose clock: effects that announce only run while the test advances frames.
    private fun awaitAnnouncement(probe:A11yProbe,text:String,from:Int,message:String) {
        try { ui.waitUntil(10_000) { probe.announced(text,from) } }
        catch(e:ComposeTimeoutException) { throw AssertionError(message,e) }
    }

    private fun expectedPhrase():String { val d=desk; return ui.runOnIdle { phraseAnnouncement(d.selection!!.term,d.entries.firstOrNull()?.gloss) } }

    @Test fun lookupChangesAreSpokenAndFocusReturnsToTheWord() {
        assertEquals(0,runBlocking { dao.cards().first().size })
        ScreenReader.touchExplorationOverride=true
        openLesson()
        A11yProbe().use { probe ->
            click("long")
            ui.waitUntil(20_000) { lookupSettled() }
            // The dialog pane is titled so TalkBack names it as it opens.
            assertTrue(ui.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle,"Bảng tra từ"))
                .fetchSemanticsNodes().isNotEmpty())

            // Widening the phrase speaks the new phrase and its first result.
            var from=probe.announcements.size
            click("Thêm từ sau")
            ui.waitUntil(20_000) { lookupSettled() && desk.let { d -> ui.runOnIdle { d.selection!!.term=="long trunks" } } }
            val widened=expectedPhrase()
            awaitAnnouncement(probe,widened,from,"Missing '$widened' in ${probe.announcements}")

            // Narrowing it again does the same.
            from=probe.announcements.size
            click("Bỏ từ cuối")
            ui.waitUntil(20_000) { lookupSettled() && desk.let { d -> ui.runOnIdle { d.selection!!.term=="long" } } }
            val narrowed=expectedPhrase()
            awaitAnnouncement(probe,narrowed,from,"Missing '$narrowed' in ${probe.announcements}")

            // Widening before the word moves the phrase start off the chip that opened the lookup.
            from=probe.announcements.size
            click("Thêm từ trước")
            ui.waitUntil(20_000) { lookupSettled() && desk.let { d -> ui.runOnIdle { d.selection!!.term=="really long" } } }
            val earlier=expectedPhrase()
            awaitAnnouncement(probe,earlier,from,"Missing '$earlier' in ${probe.announcements}")

            // An explicit close is spoken and gives input focus back to the word that opened it.
            from=probe.announcements.size
            click("Đóng bảng tra")
            ui.waitUntil(10_000) { desk.let { d -> ui.runOnIdle { d.selection==null } } }
            awaitAnnouncement(probe,LOOKUP_CLOSED,from,"Missing close in ${probe.announcements}")
            ui.waitUntil(5_000) {
                ui.onNode(button("long")).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused)==true
            }
            val focused=probe.nodes { it.isFocused && it.label()=="long" }
            Log.i("OLT-A11y","returnFocus=${focused.map { it.describe() }}")
            assertEquals("The word chip holds input focus for TalkBack",1,focused.size)

            // Each save is spoken, including a second identical banner.
            for(word in listOf("long","trunks")) {
                from=probe.announcements.size
                val sentFrom=probe.sentByApp.size
                click(word)
                ui.waitUntil(20_000) { lookupSettled() }
                click("Lưu từ và câu")
                ui.waitUntil(10_000) { runBlocking { dao.cards().first().size }==owned.size+1 }
                owned+=runBlocking { dao.cards().first().first().id }
                // The app side is exact: the banner text goes to the platform once per save.
                try { ui.waitUntil(10_000) { probe.sentByApp(SAVED,sentFrom) } }
                catch(e:ComposeTimeoutException) {
                    throw AssertionError("App did not announce the save for $word; sent ${probe.sentByApp}",e)
                }
                awaitAnnouncement(probe,SAVED,from,"Platform did not deliver the save for $word; heard ${probe.announcements}")
            }
        }
    }

    @Test fun tabsExposeSelectionAndCaptionRowsAreButtons() {
        val tab=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Tab)
        ui.onNode(hasText("Hôm nay") and tab).assertIsSelected()
        ui.onNode(hasText("Thư viện") and tab).assertIsNotSelected().performClick()
        ui.onNode(hasText("Thư viện") and tab).assertIsSelected()
        ui.onNode(hasText("Hôm nay") and tab).assertIsNotSelected().performClick()
        ui.onNode(hasText("Hôm nay") and tab).assertIsSelected()

        openLesson()
        val row=hasText(sentence) and hasClickAction() and SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)
        ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(row)
        await(row)
        val label=ui.onNode(row).fetchSemanticsNode().config[SemanticsActions.OnClick].label
        assertEquals("Nghe câu này một lần",label)
        // Android exposes only the first entry of a Text list, so the real node must carry the sentence.
        A11yProbe().use { probe ->
            val nodes=probe.nodes { it.isClickable && it.label()==sentence }
            Log.i("OLT-A11y","captionRow=${nodes.map { it.describe() }}")
            assertEquals("One caption button speaks its sentence",1,nodes.size)
            assertEquals("android.widget.Button",nodes.single().className)
            // AccessibilityNodeInfo.stateDescription exists from API 30.
            if(android.os.Build.VERSION.SDK_INT>=30) assertTrue("The row also speaks its time",
                nodes.single().stateDescription?.toString()?.matches(Regex("0:03( · Câu hiện tại)?"))==true)
        }

        // A plain tap stops on the row. Continuous play is a separate explicit action.
        ui.onNode(row).performClick()
        ui.waitUntil(15_000) {
            ui.runOnIdle { Playback.running.value!!.let { it.cuePlayback==null && it.studied==line && !it.engine.playWhenReady } }
        }
        val continuous=hasText("Liên tục") and isToggleable()
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        var menu=ui.openPlaybackModes()
        await(continuous)
        ui.onNode(continuous).assertIsOff().performClick()
        ui.waitUntil(5000) {
            ui.runOnIdle { Playback.running.value!!.let { it.cuePlayback==null && it.studied==null && it.engine.playWhenReady } }
        }
        menu=ui.openPlaybackModes()
        ui.onNode(continuous).assertIsOn()
        ui.closePlaybackModes(menu)
        ui.runOnIdle { Playback.running.value!!.engine.pause() }

        // Touch exploration follows exactly the same single-sentence path.
        ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(row)
        ScreenReader.touchExplorationOverride=true
        await(row and hasClickActionLabel("Nghe câu này một lần"))
        ui.onNode(row).performClick()
        ui.runOnIdle { assertEquals(CuePlayback(line,CueMode.ONCE),Playback.running.value!!.cuePlayback) }
        ui.waitUntil(15_000) {
            ui.runOnIdle { Playback.running.value!!.let { it.cuePlayback==null && it.studied==line && !it.engine.playWhenReady } }
        }
    }

    /** Devin #169: a second wrong quiz answer left the same text in place and nothing was spoken. */
    @Test fun everyQuizCheckSpeaksItsVerdict() {
        val text="Keep your ticket safe."
        owned+=runBlocking { dao.save(Card(source=Sample.id,title="Local quiz sample",start=3000,end=6000,
            sentence=text,lo=10,hi=16,gloss="Vé",createdDay=today())) }
        val card=runBlocking { checkNotNull(dao.card(owned.single())) }
        click("Quiz từ sổ từ")
        await(hasText(card.cloze()))
        val input=hasText("Điền từ hoặc cụm") and hasSetTextAction()
        val wrong="Chưa đúng. Hãy thử lại."
        A11yProbe().use { probe ->
            for(answer in listOf("train","bus")) {
                val from=probe.announcements.size
                ui.onNode(input).performTextReplacement(answer)
                click("Kiểm tra")
                awaitAnnouncement(probe,wrong,from,"Missing verdict for '$answer' in ${probe.announcements}")
            }
            val from=probe.announcements.size
            ui.onNode(input).performTextReplacement("ticket")
            click("Kiểm tra")
            awaitAnnouncement(probe,"Đúng!",from,"Missing correct verdict in ${probe.announcements}")
            // One check, one announcement: recomposition does not repeat the verdict.
            ui.waitForIdle()
            assertEquals(1,probe.announcements.drop(from).count { it=="Đúng!" })
        }
        ui.onNodeWithText("Đúng!").assertExists()
    }

    private fun hasClickActionLabel(label:String)=SemanticsMatcher("onClick label '$label'") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label==label
    }
}
