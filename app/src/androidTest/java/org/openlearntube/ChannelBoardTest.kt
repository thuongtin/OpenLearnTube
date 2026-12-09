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
        override fun captions(id:String)=captions[id] ?: CaptionState.UNKNOWN
    }

    private fun page(id:String,name:String,handle:String?=null,vararg videos:String)=
        ChannelPage(id,name,handle,videos.mapIndexed { i,v -> ListedVideo(v,"title $v",120,900L-i,false) })

    private fun settle() {
        val until=System.currentTimeMillis()+10_000
        while(board.busy && System.currentTimeMillis()<until) Thread.sleep(10)
        assertFalse("board still busy",board.busy)
    }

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
