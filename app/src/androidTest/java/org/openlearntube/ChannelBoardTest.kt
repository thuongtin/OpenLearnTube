package org.openlearntube

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Follow, import, refresh and caption checks against a real Room database and a fake source. */
class ChannelBoardTest {
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
    private val dao=db.channels()
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
    private val a="UCHaHD477h-FeBbVh9Sh7syA"
    private val b="UCz4tgANd4yy8Oe0iXCdSWfA"
    private val spoken=mutableListOf<String>()
    private val source=FakeChannels()
    private var network=true
    private val board=ChannelBoard(dao,scope,source,{ network },{ synchronized(spoken) { spoken+=it } },
        pacer=Pacer(gapMs=0),clock={ 1_000L },io=Dispatchers.Default)

    @After fun close() { scope.cancel(); db.close() }

    class FakeChannels:ChannelSource {
        val pages=mutableMapOf<String,ChannelPage>()
        val captions=mutableMapOf<String,CaptionState>()
        val failures=mutableMapOf<String,Exception>()
        val calls=AtomicInteger()
        var gate:CountDownLatch?=null
        override fun channel(ref:ChannelRef):ChannelPage {
            calls.incrementAndGet()
            gate?.await(10,TimeUnit.SECONDS)
            val page=when(ref) {
                is ChannelRef.Id -> pages[ref.id]
                is ChannelRef.Handle -> pages.values.firstOrNull { it.handle==ref.handle }
                is ChannelRef.Legacy -> null
            } ?: throw ContentNotAvailableException("missing")
            failures[page.id]?.let { throw it }
            return page
        }
        /** Uploads whose captions were asked for, in order. */
        val asked:MutableList<String> =java.util.Collections.synchronizedList(mutableListOf())
        var captionGate:CountDownLatch?=null
        var captionFailure:Exception?=null
        override fun captions(id:String):CaptionState {
            asked+=id
            captionGate?.await(10,TimeUnit.SECONDS)
            captionFailure?.let { throw it }
            return captions[id] ?: CaptionState.UNKNOWN
        }
    }

    private fun page(id:String,name:String,handle:String?=null,vararg videos:String)=
        ChannelPage(id,name,handle,videos.mapIndexed { i,v -> ListedVideo(v,"title $v",120,900L-i,false) })

    private fun settle() {
        val until=System.currentTimeMillis()+10_000
        while(board.busy && System.currentTimeMillis()<until) Thread.sleep(10)
        assertFalse("board still busy",board.busy)
    }

    /** Waits for any task, the background caption check included. */
    private fun idle() {
        val until=System.currentTimeMillis()+10_000
        while(board.work!=null && System.currentTimeMillis()<until) Thread.sleep(10)
        assertNull("board still working",board.work)
    }

    private fun uploads(n:Int)=(1..n).map { "vid%08d".format(it) }

    private suspend fun stored(ids:List<String>) {
        dao.follow(Channel(a,"A",added=1))
        dao.store(page(a,"A",null,*ids.toTypedArray()),now=1)
    }

    @Test fun backgroundCheckRunsOnlyWithTheFilterOnlineAndIdle() { runBlocking {
        val ids=uploads(12); stored(ids)
        ids.forEach { source.captions[it]=CaptionState.EN_MANUAL }
        assertFalse("the filter is off",board.autoProbe(ids))
        board.captionsOnly=true; network=false
        assertFalse("offline",board.autoProbe(ids))
        assertTrue(source.asked.isEmpty())
        network=true
        board.follow("not a channel")
        assertTrue(board.autoProbe(ids))
        assertFalse("the background check is not the learner's task",board.busy)
        idle()
        assertEquals(ids.take(AutoProbe.BATCH),source.asked.toList())
        assertEquals(CaptionState.EN_MANUAL.code,dao.video(ids[0])?.captions)
        // The learner's last message stays and nothing is spoken for the background check.
        assertEquals(ChannelBoard.NOT_A_CHANNEL,board.status?.text)
        assertTrue(synchronized(spoken) { spoken.none { it.startsWith("Đã kiểm tra") } })
        assertTrue(board.probing.isEmpty())
        // Each upload is asked about once: the next pass takes only the two left, then nothing.
        assertTrue(board.autoProbe(ids)); idle()
        assertEquals(ids,source.asked.toList())
        assertFalse(board.autoProbe(ids))
        assertEquals(ids.size,source.asked.size)
    } }

    @Test fun aLearnerTaskReplacesTheBackgroundCheck() { runBlocking {
        val ids=uploads(3); stored(ids)
        source.pages[a]=page(a,"A",null,*ids.toTypedArray())
        board.captionsOnly=true
        val gate=CountDownLatch(1); source.captionGate=gate
        assertTrue(board.autoProbe(ids))
        val until=System.currentTimeMillis()+10_000
        while(source.asked.isEmpty() && System.currentTimeMillis()<until) Thread.sleep(10)
        assertEquals(listOf(ids[0]),source.asked.toList())
        // Refreshing is not refused as busy: the background check gives way.
        val listing=CountDownLatch(1); source.gate=listing
        assertTrue(board.refresh())
        assertTrue(board.busy)
        assertFalse("no second background check while the learner's task runs",board.autoProbe(ids))
        gate.countDown(); listing.countDown(); settle()
        assertTrue(board.status!!.text.startsWith("Đã làm mới 1/1 kênh"))
        assertEquals(listOf(ids[0]),source.asked.toList())
        assertNull(board.work)
        // Only the upload actually asked about was spent: the next pass picks up the two never asked.
        source.captionGate=null
        assertTrue(board.autoProbe(ids)); idle()
        assertEquals(ids,source.asked.toList())
    } }

    @Test fun turningTheFilterOffStopsTheBackgroundCheck() { runBlocking {
        val ids=uploads(5); stored(ids)
        board.captionsOnly=true
        val gate=CountDownLatch(1); source.captionGate=gate
        assertTrue(board.autoProbe(ids))
        val until=System.currentTimeMillis()+10_000
        while(source.asked.isEmpty() && System.currentTimeMillis()<until) Thread.sleep(10)
        board.captionsOnly=false
        gate.countDown(); idle()
        assertEquals("no request after the learner opted out",listOf(ids[0]),source.asked.toList())
        assertTrue(board.probing.isEmpty())
    } }

    @Test fun aRefusalOfTheLearnersOwnRequestStopsBackgroundChecks() { runBlocking {
        val ids=uploads(4); stored(ids)
        board.captionsOnly=true
        source.captionFailure=SourceDenied(403)
        assertTrue(board.probe(listOf(ids[0]))); settle()
        assertTrue(board.status!!.error)
        source.captionFailure=null
        assertFalse("a source that just refused is not asked again unprompted",board.autoProbe(ids))
        assertEquals(listOf(ids[0]),source.asked.toList())
    } }

    @Test fun aRefusedRefreshStopsBackgroundChecks() { runBlocking {
        val ids=uploads(4); stored(ids)
        source.pages[a]=page(a,"A",null,*ids.toTypedArray()); source.failures[a]=SourceDenied(429)
        board.captionsOnly=true
        assertTrue(board.refresh()); settle()
        assertTrue(board.status!!.text.contains("HTTP 429"))
        assertFalse(board.autoProbe(ids))
        assertTrue(source.asked.isEmpty())
    } }

    @Test fun aRefusedBackgroundCheckStopsFurtherBackgroundChecks() { runBlocking {
        val ids=uploads(4); stored(ids)
        board.captionsOnly=true
        source.captionFailure=SourceDenied(429)
        assertTrue(board.autoProbe(ids.take(2))); idle()
        assertEquals(listOf(ids[0]),source.asked.toList())
        assertNull("a background failure says nothing",board.status)
        source.captionFailure=null
        assertFalse(board.autoProbe(ids.drop(2)))
        assertEquals(1,source.asked.size)
        // The learner's own check still asks.
        assertTrue(board.probe(listOf(ids[3]))); settle()
        assertEquals(listOf(ids[0],ids[3]),source.asked.toList())
    } }

    @Test fun followByHandleStoresUploadsAndOpensTheChannel() { runBlocking {
        source.pages[a]=page(a,"BBC Learning English","bbclearningenglish","vid00000001","vid00000002")
        val opened=mutableListOf<String>()
        assertTrue(board.follow("https://www.youtube.com/@bbclearningenglish") { opened+=it })
        settle()
        assertEquals(listOf(a),opened)
        assertEquals("Đã theo dõi BBC Learning English.",board.status?.text)
        assertEquals(listOf("vid00000001","vid00000002"),dao.uploads(a).first().map { it.video.id })
        assertEquals("bbclearningenglish",dao.channel(a)?.handle)
        // Following again keeps one row and says the list was refreshed.
        board.follow("@bbclearningenglish"); settle()
        assertEquals("Bạn đã theo dõi BBC Learning English từ trước. Danh sách video vừa được làm mới.",board.status?.text)
        assertEquals(1,dao.channels().first().size)
        assertTrue(synchronized(spoken) { spoken.contains("Đã theo dõi BBC Learning English.") })
    } }

    @Test fun textThatIsNotAChannelStartsNothing() {
        assertFalse(board.follow("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(ChannelBoard.NOT_A_CHANNEL,board.status?.text)
        assertTrue(board.status!!.error)
        assertEquals(0,source.calls.get())
    }

    @Test fun followByIdKeepsTheChannelWhenListingFails() { runBlocking {
        source.pages[a]=page(a,"BBC")
        source.failures[a]=UnknownHostException("offline")
        network=false
        val opened=mutableListOf<String>()
        board.follow(a,"BBC Learning English") { opened+=it }; settle()
        assertEquals(listOf(a),opened)
        assertNotNull(dao.channel(a))
        val s=board.status!!
        assertTrue(s.error && s.offline)
        assertTrue(s.text.startsWith("Đã theo dõi BBC Learning English. Chưa tải được danh sách video."))
        assertNotNull("a network failure can be retried",s.retry)
        // A denial is final: no retry is offered.
        source.failures[b]=SourceDenied(429); source.pages[b]=page(b,"Rachel")
        board.follow(b,"Rachel's English"); settle()
        assertNull(board.status?.retry)
        assertTrue(board.status!!.text.contains("HTTP 429"))
    } }

    @Test fun refreshListsEveryChannelAndMarksUnavailableOnes() { runBlocking {
        dao.followAll(listOf(Channel(a,"A",added=1),Channel(b,"B",added=1)))
        source.pages[a]=page(a,"A",null,"vid00000001")
        source.failures[b]=ContentNotAvailableException("gone"); source.pages[b]=page(b,"B")
        assertTrue(board.refresh()); settle()
        assertEquals("Đã làm mới 1/2 kênh, có 1 video mới. 1 kênh không khả dụng.",board.status?.text)
        assertFalse(board.status!!.error)
        assertEquals(ChannelProblem.UNAVAILABLE,dao.channel(b)?.problem)
        assertEquals(1,dao.feed().first().size)
    } }

    @Test fun deniedRefreshStopsKeepsTheCacheAndOffersNoRetry() { runBlocking {
        dao.follow(Channel(a,"A",added=1))
        dao.store(page(a,"A",null,"vid00000001"),now=1)
        source.pages[a]=page(a,"A",null,"vid00000002")
        source.failures[a]=SourceDenied(403)
        board.refresh(); settle()
        val s=board.status!!
        assertTrue(s.error)
        assertNull(s.retry)
        assertTrue(s.text.startsWith("Đã dừng sau 0/1 kênh. Nguồn từ chối truy cập."))
        assertEquals(listOf("vid00000001"),dao.feed().first().map { it.video.id })
    } }

    @Test fun importAddsChannelsWithoutAnyRequest() { runBlocking {
        val csv="Channel Id,Channel Url,Channel Title\r\n$a,http://www.youtube.com/channel/$a,BBC\r\n$b,http://www.youtube.com/channel/$b,Rachel\r\n"
        board.import { csv.byteInputStream() }; settle()
        assertEquals("Đã thêm 2 kênh mới. Bấm Làm mới để tải video mới.",board.status?.text)
        assertEquals(0,source.calls.get())
        board.import { "not a list".byteInputStream() }; settle()
        assertTrue(board.status!!.error)
        assertNull(board.status!!.retry)
        assertEquals(2,dao.channels().first().size)
    } }

    @Test fun probeLearnsCaptionsAndOneTaskRunsAtATime() { runBlocking {
        dao.follow(Channel(a,"A",added=1))
        dao.store(page(a,"A",null,"vid00000001","vid00000002"),now=1)
        source.captions["vid00000001"]=CaptionState.EN_AUTO
        source.captions["vid00000002"]=CaptionState.NO_EN
        board.probe(listOf("vid00000001","vid00000002")); settle()
        assertEquals("Đã kiểm tra 2 video: 1 video có phụ đề tiếng Anh.",board.status?.text)
        assertEquals(CaptionState.EN_AUTO.code,dao.video("vid00000001")?.captions)
        assertEquals(CaptionState.NO_EN.code,dao.video("vid00000002")?.captions)
        assertTrue(board.probing.isEmpty())
        // While a refresh waits on the source, a second task is refused with the busy wording.
        source.pages[a]=page(a,"A")
        val gate=CountDownLatch(1); source.gate=gate
        assertTrue(board.refresh())
        assertFalse(board.probe(listOf("vid00000001")))
        assertEquals(ChannelBoard.BUSY,board.status?.text)
        gate.countDown(); settle()
        assertTrue(board.status!!.text.startsWith("Đã làm mới 1/1 kênh"))
    } }
}
