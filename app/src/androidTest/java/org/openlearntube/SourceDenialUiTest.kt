package org.openlearntube

import android.app.Application
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** Uses the real app UI; only the external search and resolve calls are replaced. */
class SourceDenialUiTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private lateinit var desk:Desk
    private val retry="Thử lại"
    private val start="Tìm hoặc mở"
    private val field="Từ khóa hoặc liên kết YouTube"
    private val limits="Nguồn đang giới hạn lượt truy cập (HTTP 429). Hãy quay lại sau."

    private fun show(search:(String)->List<Hit>,resolve:(String)->Video={error("Unexpected fixture resolve")}) {
        ui.runOnUiThread {
            desk=Desk(ui.activity.application as Application,searchSource=search,resolveSource=resolve) { _,_->emptyList() }
            desk.page="search"
        }
        ui.setContent { App(desk) }
    }

    private fun click(label:String)=ui.onNode(hasText(label) and hasClickAction()).performClick()
    private fun replaceQuery(value:String) {
        val fieldMatcher=hasText(field) and hasSetTextAction()
        var missingRoot=0
        // The first Activity may get a semantics root before the window finishes taking focus.
        // A disappearing root fails before SetText dispatch; do not retry Submit or provider calls.
        ui.waitUntil(10_000) {
            if(!ui.runOnUiThread { ui.activity.hasWindowFocus() }) return@waitUntil false
            val fields=ui.onAllNodes(fieldMatcher).fetchSemanticsNodes(atLeastOneRootRequired=false)
            if(fields.size!=1) return@waitUntil false
            try {
                ui.onNode(fieldMatcher).performTextReplacement(value)
                true
            } catch(e:IllegalStateException) {
                if(e.message?.startsWith("No compose hierarchies found in the app.")!=true) throw e
                missingRoot++
                false
            }
        }
        ui.onNode(fieldMatcher).assertTextContains(value)
        Log.i("OLT-F1Search","queryFieldFocused=true rootDisappearedBeforeSetText=$missingRoot")
    }

    private fun query(value:String) {
        replaceQuery(value)
        click(start)
    }

    private fun waitForResponse() {
        ui.waitUntil(10000) { ui.onAllNodes(hasText("Đóng") and hasClickAction()).fetchSemanticsNodes().size==1 }
    }

    private fun denial(expected:String,calls:AtomicInteger) {
        waitForResponse()
        assertEquals("A denial must not offer immediate retry",0,
            ui.onAllNodes(hasText(retry) and hasClickAction()).fetchSemanticsNodes().size)
        ui.onNodeWithText(expected).assertIsDisplayed()
        assertEquals("Only the user-initiated operation expected",1,calls.get())
    }

    @After fun close() {
        if(::desk.isInitialized)ui.runOnUiThread { desk.viewModelScope.cancel() }
    }

    @Test fun failedReplacementSearchDoesNotDisplayHitsFromPreviousQuery() {
        val calls=AtomicInteger()
        show(search={ term ->
            calls.incrementAndGet()
            when(term) {
                "first fixture" -> listOf(Hit("FixtureOL03","Previous query result"))
                "next fixture" -> throw UnknownHostException("Fixture network unavailable")
                else -> error("Unexpected fixture search")
            }
        })
        query("first fixture")
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Previous query result").fetchSemanticsNodes().size==1 }
        ui.onNodeWithText("Previous query result").assertIsDisplayed()
        query("next fixture")
        waitForResponse()
        ui.onNodeWithText("Không có kết nối hoặc mạng hết thời gian chờ.").assertIsDisplayed()
        assertEquals("Hits must belong to the latest submission",0,
            ui.onAllNodesWithText("Previous query result").fetchSemanticsNodes().size)
        ui.onNodeWithText(retry).assertIsDisplayed()
        assertEquals(2,calls.get())
        Log.i("OLT-F1Search","previousHitsRemoved=true networkFailureRetryVisible=true providerCalls=2")
    }

    @Test fun invalidTypedLinkDoesNotKeepRetryFromPreviousSearch() {
        val calls=AtomicInteger()
        show(search={
            calls.incrementAndGet()
            throw UnknownHostException("Fixture network unavailable")
        })
        query("offline fixture")
        waitForResponse()
        ui.onNodeWithText(retry).assertIsDisplayed()
        query("https://example.invalid/watch?v=FixtureOL03")
        ui.onNodeWithText("Hãy dùng liên kết video hoặc kênh YouTube.").assertIsDisplayed()
        assertEquals("Invalid typed links must retire the old retry",0,
            ui.onAllNodesWithText(retry).fetchSemanticsNodes().size)
        assertEquals(1,calls.get())
        Log.i("OLT-F1Search","invalidLinkVisible=true previousRetryRemoved=true providerCalls=1")
    }
    @Test fun searchRateLimitDoesNotOfferImmediateRetry() {
        val calls=AtomicInteger()
        show(search={ calls.incrementAndGet();throw SourceDenied(429) })
        query("fixture search")
        denial(limits,calls)
        Log.i("OLT-F1Source","route=search HTTP=429 calls=1 retry=false")
    }

    @Test fun resolutionRateLimitLeavesNoHistory() {
        val calls=AtomicInteger()
        val id="FixtureOL01"
        val release=CountDownLatch(1)
        show(search={error("Unexpected fixture search")},resolve={
            assertEquals(id,it)
            calls.incrementAndGet()
            check(release.await(15,TimeUnit.SECONDS))
            throw SourceDenied(429)
        })
        try {
            query(id)
            ui.waitUntil(10000) { ui.onAllNodesWithText(Opening.STREAM.progress).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText(Opening.STREAM.progress).assertIsDisplayed()
        } finally { release.countDown() }
        denial(limits,calls)
        ui.onNodeWithText(Opening.STREAM.failure).assertIsDisplayed()
        ui.onNodeWithText(Opening.STREAM.progress).assertDoesNotExist()
        assertNull(runBlocking { desk.dao.lesson(id) })
        Log.i("OLT-F1Source","route=resolve HTTP=429 calls=1 retry=false history=false")
    }

    @Test fun accessDenialIsNotPresentedAsARateLimit() {
        val calls=AtomicInteger()
        show(search={ calls.incrementAndGet();throw SourceDenied(403) })
        query("denied fixture")
        denial("Nguồn từ chối truy cập. Không yêu cầu đăng nhập.",calls)
        Log.i("OLT-F1Source","route=search HTTP=403 calls=1 retry=false")
    }

    @Test fun editingTheDraftDoesNotAuthorizeRetryToSendIt() {
        val calls=CopyOnWriteArrayList<String>()
        show(search={ text ->
            calls.add(text)
            if(text=="submitted fixture") throw UnknownHostException("Fixture network unavailable")
            listOf(Hit("FixtureOL04","Explicitly submitted result"))
        })
        query("submitted fixture")
        waitForResponse()
        ui.onNodeWithText(retry).assertIsDisplayed()
        var previousAction: (() -> Unit)? = null
        ui.runOnIdle { previousAction=checkNotNull(desk.retry) }
        replaceQuery("unsent draft")
        // A bound click may already be queued before the edited TextField recomposes.
        ui.runOnIdle { checkNotNull(previousAction).invoke() }
        ui.waitUntil(10000) { !desk.busy }
        assertEquals("Retry must never submit text only edited in the field",listOf("submitted fixture"),calls.toList())
        ui.onNodeWithText(retry).assertDoesNotExist()
        ui.onNode(hasText(field) and hasSetTextAction()).assertTextContains("unsent draft")

        click(start)
        ui.waitUntil(10000) { ui.onAllNodesWithText("Explicitly submitted result").fetchSemanticsNodes().size==1 }
        assertEquals(listOf("submitted fixture","unsent draft"),calls.toList())
        Log.i("OLT-F1Search","editedDraftHiddenRetry=true staleActionNoCall=true explicitSubmitCalls=2")
    }

    @Test fun searchWithoutRouteShowsConnectionMessageAndRetriesSubmittedQuery() {
        val calls=AtomicInteger()
        show(search={ text ->
            assertEquals("route fixture",text)
            if(calls.incrementAndGet()==1)
                throw IOException("wrapped transport failure",NoRouteToHostException("fixture route unavailable"))
            listOf(Hit("FixtureOL05","Route recovered"))
        })

        query("route fixture")
        waitForResponse()
        ui.onNodeWithText("Không kết nối được tới nguồn. Kiểm tra đường truyền rồi thử lại.").assertIsDisplayed()
        ui.onNodeWithText(retry).assertIsDisplayed()
        assertEquals(1,calls.get())
        click(retry)
        ui.waitUntil(10000) { ui.onAllNodesWithText("Route recovered").fetchSemanticsNodes().size==1 }
        ui.onNodeWithText("Route recovered").assertIsDisplayed()
        assertEquals(2,calls.get())
    }

    @Test fun resolveWithConnectionRefusedShowsConnectionMessageWithoutSavingHistory() {
        val calls=AtomicInteger()
        val id="FixtureOL06"
        show(search={error("Unexpected fixture search")},resolve={ requested ->
            assertEquals(id,requested)
            if(calls.incrementAndGet()==1) throw ConnectException("fixture endpoint refused connection")
            throw SourceDenied(429)
        })

        query(id)
        waitForResponse()
        ui.onNodeWithText("Không kết nối được tới nguồn. Kiểm tra đường truyền rồi thử lại.").assertIsDisplayed()
        assertEquals(1,calls.get())
        assertNull(runBlocking { desk.dao.lesson(id) })
        click(retry)
        ui.waitUntil(10000) { ui.onAllNodesWithText(limits).fetchSemanticsNodes().size==1 }
        ui.onNodeWithText(limits).assertIsDisplayed()
        ui.onNodeWithText(retry).assertDoesNotExist()
        assertEquals(2,calls.get())
        assertNull(runBlocking { desk.dao.lesson(id) })
    }

    @Test fun networkFailureKeepsExplicitRetry() {
        val calls=AtomicInteger()
        show(search={
            assertEquals("retry fixture",it)
            if(calls.incrementAndGet()==1)throw UnknownHostException("Fixture network unavailable")
            listOf(Hit("FixtureOL02","Recovered fixture"))
        })
        query("retry fixture")
        waitForResponse()
        ui.onNodeWithText("Không có kết nối hoặc mạng hết thời gian chờ.").assertIsDisplayed()
        assertEquals(1,calls.get())
        click(retry)
        ui.waitUntil(10000) { ui.onAllNodesWithText("Recovered fixture").fetchSemanticsNodes().size==1 }
        ui.onNodeWithText("Recovered fixture").assertIsDisplayed()
        assertEquals(2,calls.get())
        Log.i("OLT-F1Source","route=search offline then explicit retry calls=2 recovered=true")
    }
}
