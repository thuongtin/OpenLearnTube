package org.openlearntube

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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

    @Test fun offlineSearchKeepsRetryAndOffersTheLibrary() {
        show("search",network=false) { throw UnknownHostException("fixture") }
        submit("cats")
        ui.waitUntil(10_000) { present("Thiết bị không có kết nối mạng.") }
        ui.onAllNodes(hasText("Thử lại") and hasClickAction()).assertCountEquals(1)
        ui.onAllNodes(hasText("Đóng") and hasClickAction()).assertCountEquals(1)
        button("Mở Thư viện").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
            .assertHeightIsAtLeast(48.dp).performScrollTo().performClick()
        ui.waitUntil(5_000) { ui.runOnIdle { desk.page=="library" } }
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
