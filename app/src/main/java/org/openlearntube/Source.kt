package org.openlearntube

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList.YouTube
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.*
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A caption track; [model] names the on-device model that made it, or is null for the source's own captions. */
data class Track(val language: String, val auto: Boolean, val lines: List<Line>, val model: String? = null)
data class Video(val id: String, val title: String, val video: String?, val audio: String?, val split: Boolean,
                 val en: Track?, val vi: Track?, val unloadedCaptions: Set<String> = emptySet(), val videoBytes:Long?=null, val audioBytes:Long?=null, val pendingCaptions:List<CaptionRef> = emptyList(),
                 val rateLimitedCaptions:Set<String> = emptySet(), val savedCaptions:Set<String> = emptySet(),
                 /** The uploading channel as the source named it; in memory only. */
                 val channelId:String?=null, val channelName:String="",
                 /** What the resolved caption list says about English captions. */
                 val englishCaptions:CaptionState=CaptionState.UNKNOWN)
/** One search result. Channel and length come with the result page, so showing them needs no extra request. */
data class Hit(val id: String, val title: String, val channel: String = "", val seconds: Long = -1)
/** One channel search result; [id] is the stable UC channel ID, so following it needs no request. */
data class ChannelHit(val id:String,val name:String)
/** What one search request found: videos, and the channels the same result page listed. */
data class Found(val videos:List<Hit>,val channels:List<ChannelHit> = emptyList())
interface VideoSource { fun search(query: String): List<Hit>; fun resolve(id: String): Video }
class SourceDenied internal constructor(val httpStatus:Int): IOException("Source denied access")
private class SourceOp(val name:String) {
    companion object { private val next=java.util.concurrent.atomic.AtomicLong() }
    private val sequence=next.incrementAndGet()
    var stage=name
    var request=0
    var first:SourceDenied?=null
    fun event(text:String) { android.util.Log.i("OLT-Source","op=$name seq=$sequence stage=$stage req=$request $text") }
}
object YoutubeSource : VideoSource {
    val http = OkHttpClient.Builder().retryOnConnectionFailure(false).callTimeout(45, TimeUnit.SECONDS).build()
    @Volatile private var captionsRateLimited=false
    private val captionAdmission=Mutex()
    private val operationState = ThreadLocal<SourceOp>()
    init {
        NewPipe.init(object: Downloader() {
            override fun execute(r: Request): Response {
                val op = operationState.get() ?: SourceOp("DOWNLOADER").also(operationState::set)
                op.first?.let { throw it }
                op.request++
                val b = okhttp3.Request.Builder().url(r.url())
                r.headers().forEach { (k,vs) -> vs.forEach { b.addHeader(k,it) } }
                val req = b.method(r.httpMethod(), r.dataToSend()?.toRequestBody()).build()
                val route=when(req.url.encodedPath.substringAfterLast('/')) {
                    "player" -> "PLAYER"; "watch" -> "WATCH"; "timedtext" -> "CAPTION"
                    "search" -> "SEARCH"; "next" -> "NEXT"; "browse" -> "BROWSE"; else -> "OTHER"
                }
                fun stop(d:Decision,status:Int):Nothing {
                    val first=SourceDenied(status)
                    if(op.name=="CAPTIONS" && status==429) captionsRateLimited=true
                    op.first=first
                    op.event("first_denial route=$route http=$status gate=${d.gate} detail=${d.detail} shape=${d.shape} playerOk=${d.playerOk}")
                    throw first
                }
                return http.newCall(req).execute().use {
                    SourceGate.http(it.code)?.let { d -> stop(d,it.code) }
                    val body = it.body?.string().orEmpty()
                    SourceGate.classify(body,route=="PLAYER")?.let { d -> stop(d,it.code) }
                    Response(it.code,it.message,it.headers.toMultimap(),body,it.request.url.toString())
                }
            }
        })
    }
    private val key = Regex("[A-Za-z0-9_-]{11}")
    fun id(input: String): String? {
        val raw = input.trim()
        if (key.matches(raw)) return raw
        // Android Share can include unrelated links before the video link.
        return raw.splitToSequence(Regex("\\s+")).firstNotNullOfOrNull { token ->
            val url = sharedUrlToken(token).toHttpUrlOrNull() ?: return@firstNotNullOfOrNull null
            when(url.host) {
                "youtu.be" -> url.pathSegments.firstOrNull()
                "youtube.com","www.youtube.com","m.youtube.com" -> if(url.encodedPath=="/watch") url.queryParameter("v")
                    else url.pathSegments.takeIf { it.size==2 && it[0] in setOf("shorts","live","embed") }?.last()
                else -> null
            }?.takeIf(key::matches)
        }
    }
    /** Runs one source operation on this thread; the first denial inside it ends the whole operation. */
    internal fun <T> operation(name:String,block: () -> T): T {
        val op=SourceOp(name)
        operationState.set(op)
        try {
            val value=block()
            op.first?.let { throw it }
            return value
        } catch(e:Exception) {
            // Never log exception messages: extractor errors can embed URLs and response text.
            op.event("end result=${if(op.first!=null)"DENIED" else "FAILED"} caught=${e.javaClass.simpleName} cause=${e.cause?.javaClass?.simpleName ?: "NONE"}")
            throw op.first ?: e
        } finally { operationState.remove() }
    }
    override fun search(query: String) = operation("SEARCH") {
        val x = YouTube.getSearchExtractor(query,listOf("videos"),"")
        x.fetchPage()
        x.initialPage.items.filterIsInstance<StreamInfoItem>().mapNotNull { item -> id(item.url)?.let { Hit(it,item.name,item.uploaderName.orEmpty(),item.duration) } }
    }
    /** One unfiltered search request; its result page lists matching channels beside the videos. */
    fun find(query:String) = operation("SEARCH") {
        val x = YouTube.getSearchExtractor(query)
        x.fetchPage()
        val items=x.initialPage.items
        Found(
            items.filterIsInstance<StreamInfoItem>().mapNotNull { item -> id(item.url)?.let { Hit(it,item.name,item.uploaderName.orEmpty(),item.duration) } },
            items.filterIsInstance<ChannelInfoItem>().mapNotNull { item ->
                (ChannelRef.parse(item.url.orEmpty()) as? ChannelRef.Id)?.let { ChannelHit(it.id,item.name.orEmpty().trim().ifEmpty { it.id }) }
            }.distinctBy { it.id },
        )
    }
    override fun resolve(id: String) = operation("RESOLVE") {
        require(key.matches(id))
        val info = StreamInfo.getInfo(YouTube,"https://www.youtube.com/watch?v=$id")
        operationState.get()?.first?.let { throw it }
        fun Stream.usable() = isUrl && content.startsWith("https://") && deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
        val mux = info.videoStreams.filter { it.usable() && !it.isVideoOnly }.minByOrNull { kotlin.math.abs(it.height-480) }
        val a = info.audioStreams.filter { it.usable() }.maxByOrNull { it.averageBitrate }
        val v = mux ?: info.videoOnlyStreams.filter { it.usable() && a!=null }.minByOrNull { kotlin.math.abs(it.height-480) }
        require(v != null) { "No supported video with sound" }
        val refs=listOf("en","vi").mapNotNull { lang ->
            info.subtitles.filter { it.locale.language==lang && it.extension=="ttml" }
                .minByOrNull { if(it.isAutoGenerated) 1 else 0 }
                ?.let { CaptionRef(lang,it.isAutoGenerated,it.isUrl,it.content) }
        }
        Video(id, info.name, v.content, a?.content, mux==null, null,null,
            videoBytes=v.itagItem?.contentLength?.takeIf {it>0},audioBytes=a?.itagItem?.contentLength?.takeIf {it>0},pendingCaptions=refs,
            channelId=(info.uploaderUrl?.let(ChannelRef::parse) as? ChannelRef.Id)?.id,channelName=info.uploaderName.orEmpty().trim(),
            englishCaptions=CaptionProbe.listed(info.subtitles.map { it.locale.language to it.isAutoGenerated }))
    }
    // Only one optional-caption job can reach the provider before the first denial is known.
    suspend fun captions(v:Video):Video {
        if(v.pendingCaptions.isEmpty()) return v
        return captionAdmission.withLock {
            loadOptionalCaptions(v) { ref ->
                if(ref.isUrl && captionsRateLimited) throw SourceDenied(429)
                val xml=if(ref.isUrl) operation("CAPTIONS") {
                    operationState.get()?.stage=if(ref.language=="en") "CAPTION_EN" else "CAPTION_VI"
                    NewPipe.getDownloader().get(ref.content).ensureSuccessResponseCode().responseBody()
                } else ref.content
                Transcript.parse(xml).takeIf { it.isNotEmpty() }?.let { Track(ref.language,ref.auto,it) }
            }
        }
    }
}

/** In-memory only; never persist or log the signed caption location. */
class CaptionRef(val language:String,val auto:Boolean,val isUrl:Boolean,val content:String)

internal fun loadOptionalCaptions(v:Video,read:(CaptionRef)->Track?):Video {
    if(v.pendingCaptions.isEmpty()) return v
    var en=v.en; var vi=v.vi
    val unloaded=v.unloadedCaptions.toMutableSet()
    val limited=v.rateLimitedCaptions.toMutableSet()
    for((index,ref) in v.pendingCaptions.withIndex()) {
        val t=try { read(ref) }
        catch(e:java.util.concurrent.CancellationException) { throw e }
        catch(e:SourceDenied) {
            // These advertised tracks were not obtained; do not request another one on denial.
            val omitted=v.pendingCaptions.drop(index).map { it.language }
            unloaded+=omitted
            limited.removeAll(omitted.toSet())
            if(e.httpStatus==429) limited+=omitted
            break
        }
        catch(e:Exception) { null }
        limited-=ref.language
        if(t==null) unloaded+=ref.language else unloaded-=ref.language
        if(ref.language=="en") en=t else if(ref.language=="vi") vi=t
    }
    return v.copy(en=en,vi=vi,unloadedCaptions=unloaded,pendingCaptions=emptyList(),rateLimitedCaptions=limited)
}
