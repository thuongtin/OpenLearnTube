package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import java.io.ByteArrayInputStream
import java.net.UnknownHostException

/** The words the channel pages show for dates, captions and the outcome of each task. */
class ChannelTextTest {
    private val hour=3_600_000L
    private val day=24*hour
    private val now=1_000*day

    @Test fun agoUsesTheListingWords() {
        assertNull(ago(FeedMerge.MISSING,true,now))
        assertEquals("vừa xong",ago(now-10*60_000,false,now))
        assertEquals("vừa xong",ago(now+hour,false,now))
        assertEquals("3 giờ trước",ago(now-3*hour,false,now))
        assertEquals("hôm qua",ago(now-30*hour,false,now))
        assertEquals("khoảng 1 ngày trước",ago(now-30*hour,true,now))
        assertEquals("4 ngày trước",ago(now-4*day,false,now))
        assertEquals("khoảng 2 tuần trước",ago(now-15*day,true,now))
        assertEquals("3 tháng trước",ago(now-95*day,false,now))
        assertEquals("khoảng 2 năm trước",ago(now-800*day,true,now))
    }

    @Test fun agoNeverGetsNewerForOlderUploads() { runBlocking {
        // "Newer" ranks the units; an older upload never reads as more recent than a newer one.
        fun rank(text:String):Long {
            val n=Regex("\\d+").find(text)?.value?.toLong() ?: 1
            return when {
                text=="vừa xong" -> 0
                "giờ" in text -> n
                text=="hôm qua" || "ngày" in text -> 24*n
                "tuần" in text -> 24*7*n
                "tháng" in text -> 24*30*n
                else -> 24*365*n
            }
        }
        checkAll(PropTestConfig(seed=20261209,iterations=1000),Arb.long(1L..now),Arb.long(1L..now),Arb.boolean()) { a,b,approx ->
            val (newer,older)=if(a>=b) a to b else b to a
            val x=checkNotNull(ago(newer,approx,now)); val y=checkNotNull(ago(older,approx,now))
            assertTrue("$x vs $y",rank(x)<=rank(y))
            assertEquals(approx && x!="vừa xong",x.startsWith("khoảng "))
        }
    } }

    @Test fun captionLabelsNameManualAndAutomaticTracks() {
        assertEquals("Phụ đề gốc",captionLabel(CaptionState.EN_MANUAL))
        assertEquals("Phụ đề tự động",captionLabel(CaptionState.EN_AUTO))
        assertEquals("Không có phụ đề EN",captionLabel(CaptionState.NO_EN))
        assertNull(captionLabel(CaptionState.UNKNOWN))
    }

    @Test fun importTextCountsNewKnownAndSkippedRows() {
        val list=ImportedList(List(5) { ImportedChannel("UC$it","c$it") },skipped=2)
        assertEquals("Đã thêm 3 kênh mới, 2 kênh đã theo dõi từ trước, bỏ qua 2 dòng không phải kênh YouTube. Bấm Làm mới để tải video mới.",
            ChannelBoard.importText(list,3))
        assertEquals("Đã thêm 0 kênh mới, 5 kênh đã theo dõi từ trước.",ChannelBoard.importText(list.copy(skipped=0),0))
    }

    @Test fun refreshTextSaysWhatStoppedAndWhatStays() {
        assertEquals("Đã làm mới 3/3 kênh, có 7 video mới.",ChannelBoard.refreshText(RefreshSummary(3,3,3,0,0,null),7))
        assertEquals("Đã làm mới 1/3 kênh, có 0 video mới. 1 kênh không khả dụng. 1 kênh gặp lỗi nguồn.",
            ChannelBoard.refreshText(RefreshSummary(3,3,1,1,1,null),0))
        val denied=ChannelBoard.refreshText(RefreshSummary(2,5,1,0,0,SourceDenied(429)),2)
        assertEquals("Đã dừng sau 1/5 kênh. Nguồn đang giới hạn lượt truy cập (HTTP 429). Hãy quay lại sau. Video đã lưu vẫn còn.",denied)
        val offline=ChannelBoard.refreshText(RefreshSummary(1,4,0,0,0,UnknownHostException()),0)
        assertTrue(offline.startsWith("Đã dừng sau 0/4 kênh. Không có kết nối"))
    }

    @Test fun probeTextNamesOneResultOrCountsMany() {
        assertEquals("Video có phụ đề tiếng Anh gốc.",ChannelBoard.probeText(listOf(CaptionState.EN_MANUAL)))
        assertEquals("Video không có phụ đề tiếng Anh.",ChannelBoard.probeText(listOf(CaptionState.NO_EN)))
        assertEquals("Đã kiểm tra 3 video: 2 video có phụ đề tiếng Anh. 1 video chưa xác định được.",
            ChannelBoard.probeText(listOf(CaptionState.EN_AUTO,CaptionState.EN_MANUAL,CaptionState.UNKNOWN)))
    }

    @Test fun failureTextCoversFilesAndTheSource() {
        assertTrue(ChannelBoard.failureText(ImportFormatException()).contains("subscriptions.csv"))
        assertTrue(ChannelBoard.failureText(SubscriptionFileTooLarge()).contains("5 MB"))
        assertEquals("Kênh hoặc video này không khả dụng.",ChannelBoard.failureText(ContentNotAvailableException("gone")))
        assertEquals("Lỗi nguồn. Danh sách đã lưu vẫn còn.",ChannelBoard.failureText(IllegalStateException()))
        assertEquals("Nguồn từ chối truy cập. Không yêu cầu đăng nhập.",ChannelBoard.failureText(SourceDenied(403)))
    }

    @Test fun readLimitedRefusesFilesOverTheLimit() {
        val fits=ByteArray(SubscriptionImport.MAX_BYTES) { 'a'.code.toByte() }
        assertEquals(SubscriptionImport.MAX_BYTES,ChannelBoard.readLimited(ByteArrayInputStream(fits)).length)
        assertThrows(SubscriptionFileTooLarge::class.java) { ChannelBoard.readLimited(ByteArrayInputStream(fits+1)) }
        assertNotNull(ChannelBoard.readLimited(ByteArrayInputStream("Channel Id,Channel Url,Channel Title\n".toByteArray())))
    }

    /** Content providers may hand out a few bytes per read; the limit and multi-byte text still hold. */
    @Test fun readLimitedHandlesShortReads() {
        class Trickle(bytes:ByteArray):ByteArrayInputStream(bytes) {
            override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,7))
        }
        val text="Kênh tiếng Anh,Tiếng Việt có dấu\n".repeat(3)
        assertEquals(text,ChannelBoard.readLimited(Trickle(text.toByteArray())))
        val over=ByteArray(SubscriptionImport.MAX_BYTES+1) { 'a'.code.toByte() }
        assertThrows(SubscriptionFileTooLarge::class.java) { ChannelBoard.readLimited(Trickle(over)) }
        assertEquals("",ChannelBoard.readLimited(Trickle(ByteArray(0))))
    }
}
