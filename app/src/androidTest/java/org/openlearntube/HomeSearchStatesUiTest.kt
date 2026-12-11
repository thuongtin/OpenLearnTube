package org.openlearntube

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** The redesigned Today and Search states on the real app UI; only the search provider is replaced. */
class HomeSearchStatesUiTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private lateinit var desk:Desk
    private val field="Từ khóa hoặc liên kết YouTube"
    private val owned=mutableListOf<Long>()

    @After fun clean() { runBlocking { owned.forEach { desk.dao.delete(it) } } }

    private fun show(page:String,network:Boolean=true,search:(String)->List<Hit> = { error("Unexpected fixture search") }) {
        ui.runOnUiThread {
            desk=Desk(ui.activity.application as Application,searchSource=search,
                resolveSource={ error("Unexpected fixture resolve") },hasNetwork={ network }) { _,_->emptyList() }
            desk.page=page
        }
        ui.setContent { App(desk) }
    }

    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun present(label:String)=ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()

    private fun submit(query:String) {
        val input=hasText(field) and hasSetTextAction()
        ui.waitUntil(10_000) { ui.onAllNodes(input).fetchSemanticsNodes(atLeastOneRootRequired=false).size==1 }
        ui.onNode(input).performTextReplacement(query)
        button("Tìm hoặc mở").performClick()
    }

    @Test fun searchWithoutHitsShowsOneEmptyState() {
        show("search") { emptyList() }
        submit("zzqx")
        ui.waitUntil(10_000) { present(NO_HITS) }
        // The page owns this message, so the frame banner does not repeat it.
        ui.onAllNodesWithText(NO_HITS).assertCountEquals(1)
        ui.onNodeWithText("Thử từ khóa tiếng Anh ngắn hơn hoặc dán liên kết YouTube của bài.").assertExists()
        ui.onAllNodes(hasText("Kết quả")).assertCountEquals(0)
    }

    @Test fun searchStartsWithTipsAndATopicSearchesIt() {
        val asked=mutableListOf<String>()
        show("search") { asked+=it;emptyList() }
        val tips="Gõ một chủ đề hoặc dán liên kết"
        ui.waitUntil(10_000) { present(tips) }
        SEARCH_TOPICS.forEach { button(it).assertExists() }
        button("cooking").performScrollTo().performClick()
        ui.waitUntil(10_000) { present(NO_HITS) }
        assertEquals(listOf("cooking"),asked)
        assertEquals("cooking",ui.runOnIdle { desk.query })
        // The answer replaces the tips rather than sitting under them.
        ui.onAllNodesWithText(tips).assertCountEquals(0)
    }

    @Test fun offlineSearchKeepsRetryAndOffersTheLibrary() {
        show("search",network=false) { throw UnknownHostException("fixture") }
        submit("cats")
        ui.waitUntil(10_000) { present("Thiết bị không có kết nối mạng.") }
        ui.onAllNodes(hasText("Thử lại") and hasClickAction()).assertCountEquals(1)
        ui.onAllNodes(hasText("Đóng") and hasClickAction()).assertCountEquals(1)
        // Submitting closed the keyboard. Twice on the CI API 35 guest a touch here did not open the library
        // while the keyboard was still in the logs; until it is gone, the navigation bar is away and the page
        // can still move. Wait for the frame the learner sees.
        ui.waitUntil(10_000) { !keyboardShown() }
        button("Mở Thư viện").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
            .assertHeightIsAtLeast(48.dp).performScrollTo()
            // The click action itself, as TalkBack and Switch Access send it, so a late inset frame
            // cannot move the button between touch down and up.
            .performSemanticsAction(SemanticsActions.OnClick)
        try { ui.waitUntil(5_000) { ui.runOnIdle { desk.page=="library" } } }
        catch(e:ComposeTimeoutException) {
            throw AssertionError("Library not opened: page=${ui.runOnIdle { desk.page }}, keyboard=${keyboardShown()}",e)
        }
    }

    // The frame's own test (MainActivity): the keyboard counts while it rises above the navigation inset.
    // isVisible(ime) can read true with the keyboard closed below API 30.
    private fun keyboardShown()=ui.runOnIdle {
        val insets=ViewCompat.getRootWindowInsets(ui.activity.window.decorView) ?: return@runOnIdle false
        insets.getInsets(WindowInsetsCompat.Type.ime()).bottom>insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
    }

    @Test fun sourceTimeoutWithNetworkIsNotShownAsOffline() {
        show("search",network=true) { throw SocketTimeoutException("fixture") }
        submit("train")
        ui.waitUntil(10_000) { ui.runOnIdle { !desk.busy && desk.retry!=null } }
        // The provider did not answer, but the device has a network: keep the retry, not the offline panel.
        ui.onAllNodes(hasText("Thử lại") and hasClickAction()).assertCountEquals(1)
        ui.onAllNodesWithText("Thiết bị không có kết nối mạng.").assertCountEquals(0)
        ui.onAllNodes(hasText("Mở Thư viện")).assertCountEquals(0)
        assertEquals(false,ui.runOnIdle { desk.offline })
    }

    @Test fun resultRowsSpeakChannelAndDuration() {
        show("search") { listOf(Hit("fixtureH1","A short talk","Fixture Channel",125),Hit("fixtureH2","No metadata")) }
        submit("talk")
        ui.waitUntil(10_000) { present("A short talk") }
        ui.onNodeWithText("Kết quả").assertExists()
        button("A short talk").assert(hasText("Fixture Channel · 2:05"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
            .assertHeightIsAtLeast(48.dp)
        // A hit without channel or duration speaks its title only.
        val bare=ui.onNode(hasText("No metadata") and hasClickAction()).fetchSemanticsNode()
        assertEquals(listOf("No metadata"),bare.config[SemanticsProperties.Text].map { it.text })
    }

    @Test fun todayOffersDueCardsWithTheirCount() {
        show("home")
        val id=runBlocking {
            desk.dao.save(Card(source=Sample.id,title="Fixture lesson",start=0,end=2000,sentence="Fixture words here.",
                lo=0,hi=7,gloss="",createdDay=today()))
        }
        owned+=id
        ui.waitUntil(10_000) { ui.onAllNodes(hasText("Ôn thẻ đến hạn") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        // Other fixtures may leave cards, so compare the summary with the database count.
        val due=runBlocking { desk.dao.due(today()).first() }.size
        ui.waitUntil(5_000) { ui.onAllNodes(hasText("$due thẻ đến hạn · ",substring=true)).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText("Ôn thẻ đến hạn") and hasClickAction()).performScrollTo().performClick()
        ui.waitUntil(5_000) { ui.runOnIdle { desk.page=="review" } }
    }
}
