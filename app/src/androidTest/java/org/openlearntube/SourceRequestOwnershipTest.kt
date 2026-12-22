package org.openlearntube

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class SourceRequestOwnershipTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val app get()=instrumentation.targetContext.applicationContext as Application

    private fun <T> main(block:()->T):T {
        var result:Result<T>?=null
        instrumentation.runOnMainSync { result=runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }
    private fun waitUntil(message:String,condition:()->Boolean) {
        val deadline=SystemClock.uptimeMillis()+5000
        while(!condition() && SystemClock.uptimeMillis()<deadline) Thread.sleep(10)
        assertTrue(message,condition())
    }

    @Test fun openingReportsStreamFailureAndResetsOnRetryAndCancellation() {
        val started=CountDownLatch(1)
        val release=CountDownLatch(1)
        val desk=main { Desk(app,resolveSource={
            started.countDown()
            check(release.await(10,TimeUnit.SECONDS))
            throw java.net.UnknownHostException()
        }) { _,_->emptyList() } }
        try {
            main { desk.open("TestLoad001") }
            assertTrue(started.await(5,TimeUnit.SECONDS))
            assertEquals(Opening.STREAM,main { desk.opening })
            release.countDown()
            waitUntil("Failed request ends") { main { !desk.busy } }
            main {
                assertNull(desk.opening)
                assertEquals(Opening.STREAM.failure,desk.failureHeading)
                checkNotNull(desk.retry).invoke()
                assertNull(desk.failureHeading)
                // The local lookup can finish before the retry call returns, so it may already be resolving.
                assertTrue("Retry reports its stage",desk.opening in setOf(Opening.LOCAL,Opening.STREAM))
                desk.receiveSharedText("https://example.invalid/watch")
                assertNull(desk.opening)
                assertNull(desk.failureHeading)
                assertNull(desk.retry)
            }
        } finally {
            release.countDown()
            main { desk.viewModelScope.cancel() }
        }
    }

    @Test fun lateCanceledSuccessCannotEndReplacement() = overlapSearches(false)

    @Test fun lateCanceledFailureCannotEndOrReplaceStatus() = overlapSearches(true)

    @Test fun invalidSharedTextRetiresAnInFlightRequest() {
        val started=CountDownLatch(1)
        val canFinish=CountDownLatch(1)
        val completed=CountDownLatch(1)
        val stale=Hit("StaleVideo1","Stale fixture")
        val desk=main { Desk(app,searchSource={
            started.countDown()
            check(canFinish.await(10,TimeUnit.SECONDS))
            throw java.net.UnknownHostException("Fixture query failed")
        }) { _,_->emptyList() } }
        val invalid="https://example.invalid/watch"
        fun assertShareOwnsRoute() {
            assertEquals("search",desk.page)
            assertEquals(invalid,desk.query)
            assertEquals("Liên kết chia sẻ không phải video YouTube.",desk.message)
            assertNull(desk.retry)
            assertTrue(desk.hits.isEmpty())
            assertFalse(desk.busy)
        }
        try {
            main {
                val scope=desk.viewModelScope.coroutineContext[kotlinx.coroutines.Job]!!
                val before=scope.children.toSet()
                desk.hits=listOf(stale)
                desk.query="first search";desk.search()
                scope.children.single{it !in before}.invokeOnCompletion{completed.countDown()}
            }
            assertTrue(started.await(5,TimeUnit.SECONDS))
            main {
                assertTrue(desk.busy)
                assertNotNull(desk.retry)
                desk.receiveSharedText(invalid)
                assertShareOwnsRoute()
            }
            canFinish.countDown()
            assertTrue("The old request completed",completed.await(5,TimeUnit.SECONDS))
            main { assertShareOwnsRoute() }
        } finally {
            canFinish.countDown()
            main { desk.viewModelScope.cancel() }
        }
    }

    private fun overlapSearches(firstFails:Boolean) {
        val firstStarted=CountDownLatch(1)
        val firstCanReturn=CountDownLatch(1)
        val firstCompleted=CountDownLatch(1)
        val secondStarted=CountDownLatch(1)
        val secondCanReturn=CountDownLatch(1)
        val stale=Hit("StaleVideo1","Stale fixture")
        val fresh=Hit("FreshVideo1","Fresh fixture")
        val desk=main { Desk(app,searchSource={ query->
            when(query) {
                "first search" -> {
                    firstStarted.countDown()
                    check(firstCanReturn.await(10,TimeUnit.SECONDS))
                    if(firstFails)throw java.net.UnknownHostException("Fixture query failed")
                    listOf(stale)
                }
                "second search" -> {
                    secondStarted.countDown()
                    check(secondCanReturn.await(10,TimeUnit.SECONDS))
                    listOf(fresh)
                }
                else -> error("Unexpected fixture query")
            }
        }) { _,_->emptyList() } }
        try {
            main {
                // Track this request, not the unrelated cleanup/active-source collectors.
                val before=desk.viewModelScope.coroutineContext[kotlinx.coroutines.Job]!!.children.toSet()
                desk.query="first search";desk.search()
                val request=desk.viewModelScope.coroutineContext[kotlinx.coroutines.Job]!!.children.single {it !in before}
                request.invokeOnCompletion {firstCompleted.countDown()}
            }
            assertTrue(firstStarted.await(5,TimeUnit.SECONDS))
            main {desk.query="second search";desk.search()}
            assertTrue(secondStarted.await(5,TimeUnit.SECONDS))
            firstCanReturn.countDown()
            assertTrue("The superseded search really completed",firstCompleted.await(5,TimeUnit.SECONDS))
            main {
                assertTrue("The replacement is still running; progress must remain visible",desk.busy)
                assertTrue(desk.hits.isEmpty())
                assertEquals("",desk.message)
            }
            secondCanReturn.countDown()
            waitUntil("The replacement publishes its result") { main {desk.hits==listOf(fresh) && !desk.busy} }
            assertNull(main {desk.retry})
        } finally {
            firstCanReturn.countDown();secondCanReturn.countDown()
            main {desk.viewModelScope.cancel()}
        }
    }
}
