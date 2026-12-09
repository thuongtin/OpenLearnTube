package org.openlearntube

import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList.YouTube
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.stream.ContentAvailability
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.IOException

/** Channel listings and caption checks, without an account or an official API. */
interface ChannelSource {
    /**
     * The first page of a channel's uploads. A UC channel link costs one request; a handle or
     * legacy name costs one more to resolve. The videos tab comes with the channel response.
     */
    fun channel(ref:ChannelRef):ChannelPage
    /** One watch-page request; [CaptionState.UNKNOWN] unless the source answered with a playable video. */
    fun captions(id:String):CaptionState
}

object YoutubeChannels:ChannelSource {
    override fun channel(ref:ChannelRef):ChannelPage = YoutubeSource.operation("CHANNEL") {
        val info=ChannelInfo.getInfo(YouTube,ref.url)
        val id=info.id?.takeIf(ChannelRef.id::matches) ?: throw IOException("Channel without a channel ID")
        // YouTube builds the videos tab from the channel response, so reading it is not another request.
        val tab=info.tabs.firstOrNull { ChannelTabs.VIDEOS in it.contentFilters }
        val items=tab?.let { ChannelTabInfo.getInfo(YouTube,it).relatedItems }.orEmpty()
        ChannelPage(id,info.name.orEmpty().trim().ifEmpty { id },(ref as? ChannelRef.Handle)?.handle,
            items.filterIsInstance<StreamInfoItem>().mapNotNull(::listed))
    }

    override fun captions(id:String):CaptionState = YoutubeSource.operation("CAPTION_CHECK") {
        require(YoutubeSource.id(id)==id)
        CaptionProbe.read(NewPipe.getDownloader().get("https://www.youtube.com/watch?v=$id").ensureSuccessResponseCode().responseBody())
    }

    /** Lessons need a finished, playable upload: no live, upcoming, members-only or paid items. */
    internal fun listed(item:StreamInfoItem):ListedVideo? {
        if(item.streamType!=StreamType.VIDEO_STREAM && item.streamType!=StreamType.POST_LIVE_STREAM) return null
        if(item.contentAvailability!=ContentAvailability.AVAILABLE && item.contentAvailability!=ContentAvailability.UNKNOWN) return null
        val id=YoutubeSource.id(item.url.orEmpty()) ?: return null
        val date=item.uploadDate
        return ListedVideo(id,item.name.orEmpty().trim().ifEmpty { id },item.duration,
            date?.offsetDateTime()?.toInstant()?.toEpochMilli()?.takeIf { it>FeedMerge.MISSING } ?: FeedMerge.MISSING,date?.isApproximation ?: true)
    }
}

/** Reads the English caption tracks a watch page advertises. Nothing from the page is stored except the result. */
internal object CaptionProbe {
    private val start=Regex("""(?:var\s+ytInitialPlayerResponse|window\["ytInitialPlayerResponse"\])\s*=\s*(?=\{)""")

    fun read(html:String):CaptionState {
        val at=start.find(html)?.range?.last?.plus(1) ?: return CaptionState.UNKNOWN
        val player=try { JSONTokener(html.substring(at)).nextValue() as? JSONObject } catch(_:JSONException) { null }
        return player?.let(::player) ?: CaptionState.UNKNOWN
    }

    /** "No English" is only claimed for a playable answer; anything else stays unknown. */
    fun player(response:JSONObject):CaptionState {
        if(response.optJSONObject("playabilityStatus")?.optString("status")!="OK") return CaptionState.UNKNOWN
        val tracks=response.optJSONObject("captions")?.optJSONObject("playerCaptionsTracklistRenderer")?.optJSONArray("captionTracks")
        var auto=false
        for(i in 0 until (tracks?.length() ?: 0)) {
            val track=tracks?.optJSONObject(i) ?: continue
            val language=track.optString("languageCode")
            if(language!="en" && !language.startsWith("en-")) continue
            if(track.optString("kind")=="asr") auto=true else return CaptionState.EN_MANUAL
        }
        return if(auto) CaptionState.EN_AUTO else CaptionState.NO_EN
    }

    /** The same rule for the caption list of a video that was opened anyway. */
    fun listed(tracks:List<Pair<String,Boolean>>):CaptionState {
        val english=tracks.filter { (language,_) -> language=="en" || language.startsWith("en-") }
        return when {
            english.any { !it.second } -> CaptionState.EN_MANUAL
            english.isNotEmpty() -> CaptionState.EN_AUTO
            else -> CaptionState.NO_EN
        }
    }
}
