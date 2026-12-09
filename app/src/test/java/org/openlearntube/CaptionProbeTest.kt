package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Test
import org.schabi.newpipe.extractor.ServiceList.YouTube
import org.schabi.newpipe.extractor.localization.DateWrapper
import org.schabi.newpipe.extractor.stream.ContentAvailability
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.time.OffsetDateTime

class CaptionProbeTest {
    private fun page(player:String,prefix:String="var ytInitialPlayerResponse = ")=
        "<html><script>var other = {\"captionTracks\":[]};</script><script>$prefix$player;var meta = {};</script></html>"
    private fun player(status:String,tracks:String?)=
        """{"playabilityStatus":{"status":"$status"}""" + (tracks?.let { ""","captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[$it]}}""" } ?: "") + "}"

    @Test fun watchPageCaptionTracks() {
        val manual="""{"languageCode":"en","vssId":".en","name":{"simpleText":"English"}}"""
        val auto="""{"languageCode":"en","kind":"asr","vssId":"a.en"}"""
        val british="""{"languageCode":"en-GB","vssId":".en-GB"}"""
        val german="""{"languageCode":"de","vssId":".de"}"""
        assertEquals(CaptionState.EN_MANUAL,CaptionProbe.read(page(player("OK","$german,$manual"))))
        assertEquals(CaptionState.EN_MANUAL,CaptionProbe.read(page(player("OK","$auto,$british"),"window[\"ytInitialPlayerResponse\"] = ")))
        assertEquals(CaptionState.EN_AUTO,CaptionProbe.read(page(player("OK","$auto,$german"))))
        assertEquals(CaptionState.NO_EN,CaptionProbe.read(page(player("OK",german))))
        assertEquals(CaptionState.NO_EN,CaptionProbe.read(page(player("OK",null))))
    }

    @Test fun anythingButAPlayableAnswerStaysUnknown() {
        assertEquals(CaptionState.UNKNOWN,CaptionProbe.read(page(player("LOGIN_REQUIRED",null))))
        assertEquals(CaptionState.UNKNOWN,CaptionProbe.read(page(player("UNPLAYABLE","""{"languageCode":"en"}"""))))
        assertEquals(CaptionState.UNKNOWN,CaptionProbe.read("<html>consent page</html>"))
        assertEquals(CaptionState.UNKNOWN,CaptionProbe.read(page("{broken")))
        assertEquals(CaptionState.UNKNOWN,CaptionProbe.read(""))
    }

    @Test fun resolvedCaptionList() {
        assertEquals(CaptionState.EN_MANUAL,CaptionProbe.listed(listOf("en" to true,"en" to false)))
        assertEquals(CaptionState.EN_AUTO,CaptionProbe.listed(listOf("en" to true,"vi" to false)))
        assertEquals(CaptionState.NO_EN,CaptionProbe.listed(listOf("vi" to false)))
        assertEquals(CaptionState.NO_EN,CaptionProbe.listed(emptyList()))
    }

    @Test fun listingKeepsOnlyFinishedPlayableUploads() {
        val at=OffsetDateTime.parse("2026-12-07T17:00Z")
        fun item(type:StreamType=StreamType.VIDEO_STREAM,availability:ContentAvailability=ContentAvailability.AVAILABLE,
                 url:String="https://www.youtube.com/watch?v=nymoLQzsrsA",date:DateWrapper?=DateWrapper(at,true))=
            StreamInfoItem(YouTube.serviceId,url,"  Weather words ",type).apply {
                duration=244; uploadDate=date; contentAvailability=availability
            }
        assertEquals(ListedVideo("nymoLQzsrsA","Weather words",244,at.toInstant().toEpochMilli(),true),YoutubeChannels.listed(item()))
        assertEquals(false,YoutubeChannels.listed(item(date=DateWrapper(at,false)))?.approximate)
        assertEquals(ListedVideo("nymoLQzsrsA","Weather words",244,0,true),YoutubeChannels.listed(item(date=null)))
        for(bad in listOf(item(type=StreamType.LIVE_STREAM),item(type=StreamType.AUDIO_LIVE_STREAM),
            item(availability=ContentAvailability.UPCOMING),item(availability=ContentAvailability.MEMBERSHIP),
            item(availability=ContentAvailability.PAID),item(url="https://www.youtube.com/playlist?list=PL1"))) {
            assertEquals(null,YoutubeChannels.listed(bad))
        }
        assertEquals("nymoLQzsrsA",YoutubeChannels.listed(item(type=StreamType.POST_LIVE_STREAM,availability=ContentAvailability.UNKNOWN))?.id)
    }
}
