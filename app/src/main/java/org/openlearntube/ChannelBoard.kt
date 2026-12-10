package org.openlearntube

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger

/** What the channel pages report under the top bar, in the shared status banner style. */
internal data class BoardStatus(val text:String,val error:Boolean=false,val offline:Boolean=false,val retry:(()->Unit)?=null)

/** The one source task the channel pages run at a time. */
internal enum class BoardWork { FOLLOW, IMPORT, REFRESH, PROBE }

class SubscriptionFileTooLarge:Exception("Subscription file too large")

/**
 * Follows channels and keeps their recent uploads on this device. Every source request goes
 * through one [Pacer] and one task runs at a time. Nothing runs unless the learner asks, except the
 * bounded caption check of new uploads while the caption filter is on, which any task the learner
 * starts replaces.
 */
internal class ChannelBoard(
    val dao:ChannelDao,
    private val scope:CoroutineScope,
    private val source:ChannelSource,
    private val hasNetwork:()->Boolean,
    /** Speaks each status for screen readers. */
    private val announce:(String)->Unit,
    private val pacer:Pacer=Pacer(),
    private val clock:()->Long=System::currentTimeMillis,
    private val io:CoroutineDispatcher=Dispatchers.IO,
) {
    var work by mutableStateOf<BoardWork?>(null); private set
    /** The running task is the caption filter's own check, which the learner never has to wait for. */
    var background by mutableStateOf(false); private set
    /** A task the learner started is running; the background caption check does not count. */
    val busy get()=work!=null && !background
    val refreshing get()=work==BoardWork.REFRESH
    var status by mutableStateOf<BoardStatus?>(null); private set
    private var filter by mutableStateOf(false)
    /** Show only uploads known to have English captions. Turning it off stops the background check. */
    var captionsOnly:Boolean
        get()=filter
        set(on) { filter=on; if(!on && background) job?.cancel() }
    /** Uploads whose caption check has not finished yet. */
    var probing by mutableStateOf(emptySet<String>()); private set
    private var job:Job?=null
    /** Uploads the background check has asked about since the app started. */
    private val autoTried=HashSet<String>()
    /** A background check failed once; only the learner's own check asks the source again. */
    private var autoHalted=false

    fun dismiss() { status=null }

    private fun show(text:String,error:Boolean=false,offline:Boolean=false,retry:(()->Unit)?=null) {
        status=BoardStatus(text,error,offline,retry)
        announce(text)
    }

    /**
     * Runs [block] as the one task. A [quiet] task is the background caption check: it leaves the
     * status alone, never reports BUSY, and gives way to a task the learner starts.
     */
    private fun start(kind:BoardWork,retry:(()->Unit)?,quiet:Boolean=false,block:suspend ()->Unit):Boolean {
        if(work!=null) {
            if(quiet) return false
            if(!background) { show(BUSY); return false }
            job?.cancel()
        }
        work=kind; background=quiet
        if(!quiet) status=null
        val task=scope.launch(start=CoroutineStart.LAZY) {
            try { block() }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) { fail(e,retry) }
            finally {
                // A replaced task may finish after its successor started; only the current one clears the state.
                // [work] is cleared after [probing], so a reader that sees the board free sees no marks
                // left, and before [background], so [busy] never flips on for a background check.
                if(job===coroutineContext[Job]) { probing=emptySet(); work=null; background=false }
            }
        }
        job=task
        task.start()
        return true
    }

    /** A source that refused the learner's own request is not asked again without being asked. */
    private fun denied(e:Throwable?) { if(e is SourceDenied) autoHalted=true }

    private fun fail(e:Exception,retry:(()->Unit)?) {
        denied(e)
        val network=SourceFailure.network(e)
        // Retrying cannot help a denial, a missing channel or a file that is not a subscription list.
        val final=e is SourceDenied || SourceFailure.unavailable(e) || e is ImportFormatException || e is SubscriptionFileTooLarge
        show(failureText(e),error=true,offline=network && !hasNetwork(),retry=retry.takeUnless { final })
    }

    private suspend fun fetch(ref:ChannelRef):ChannelPage =
        checkNotNull(pacer.run { withContext(io) { source.channel(ref) } })

    /** Follows the channel named by a link, `@handle` or UC ID, then lists its uploads. */
    fun follow(input:String,then:(String)->Unit={}):Boolean {
        val ref=ChannelRef.parse(input)
        if(ref==null) { show(NOT_A_CHANNEL,error=true); return false }
        return start(BoardWork.FOLLOW,{ follow(input,then) }) {
            val page=fetch(ref)
            val now=clock()
            val fresh=dao.follow(Channel(page.id,page.name,page.handle,now))
            dao.store(page,now)
            show(if(fresh) "Đã theo dõi ${page.name}." else "Bạn đã theo dõi ${page.name} từ trước. Danh sách video vừa được làm mới.")
            then(page.id)
        }
    }

    /** Follows a channel whose ID and name are already known, such as a search result or the open video's channel. */
    fun follow(id:String,name:String,then:(String)->Unit={}):Boolean {
        if(!ChannelRef.id.matches(id)) return false
        val shown=name.trim().ifEmpty { id }
        return start(BoardWork.FOLLOW,null) {
            dao.follow(Channel(id,shown,null,clock()))
            then(id)
            val page=try { fetch(ChannelRef.Id(id)) }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) {
                show("Đã theo dõi $shown. Chưa tải được danh sách video. ${failureText(e)}",error=true,
                    offline=SourceFailure.network(e) && !hasNetwork(),retry=if(e is SourceDenied) null else ({ refresh(listOf(id)) }))
                return@start
            }
            dao.store(page,clock())
            show("Đã theo dõi ${page.name}.")
        }
    }

    fun unfollow(channel:Channel) = scope.launch {
        dao.unfollow(channel.id)
        show("Đã bỏ theo dõi ${channel.name}. Dữ liệu học không thay đổi.")
    }

    /** Adds every channel of a Google Takeout or NewPipe export. Uploads are listed on the next refresh. */
    fun import(read:()->InputStream?):Boolean = start(BoardWork.IMPORT,null) {
        val text=withContext(io) { checkNotNull(read()).use(::readLimited) }
        val list=SubscriptionImport.parse(text)
        val now=clock()
        val added=dao.followAll(list.channels.map { Channel(it.id,it.name.trim().ifEmpty { it.id },null,now) })
        show(importText(list,added))
    }

    /** Lists the uploads of [only], or of every followed channel, least recently refreshed first. */
    fun refresh(only:List<String>?=null):Boolean = start(BoardWork.REFRESH,{ refresh(only) }) {
        val ids=only ?: dao.refreshOrder().map { it.id }
        if(ids.isEmpty()) { show("Chưa theo dõi kênh nào để làm mới."); return@start }
        val added=AtomicInteger()
        val summary=refreshChannels(ids,pacer,{ id -> withContext(io) { source.channel(ChannelRef.Id(id)) } }) { outcome ->
            when(outcome) {
                is ChannelOutcome.Listed -> added.addAndGet(dao.store(outcome.page,clock()))
                is ChannelOutcome.Unavailable -> dao.problem(outcome.id,ChannelProblem.UNAVAILABLE,clock())
                is ChannelOutcome.Failed -> Unit
            }
        }
        val stop=summary.stoppedBy
        denied(stop)
        show(refreshText(summary,added.get()),error=stop!=null || (summary.listed==0 && summary.attempted>0),
            offline=stop!=null && SourceFailure.network(stop) && !hasNetwork(),
            retry=if(stop is SourceDenied) null else if(stop!=null || summary.failed>0) ({ refresh(only) }) else null)
    }

    /** Opens the watch page of each upload once to learn its English captions; stops on the first denial. */
    fun probe(ids:List<String>):Boolean {
        val wanted=ids.distinct()
        if(wanted.isEmpty()) return false
        return start(BoardWork.PROBE,{ probe(wanted) }) {
            probing=wanted.toSet()
            val found=mutableListOf<CaptionState>()
            for(id in wanted) {
                val state=checkNotNull(pacer.run { withContext(io) { source.captions(id) } })
                dao.learnCaptions(id,state)
                found+=state
                probing=probing-id
            }
            show(probeText(found))
        }
    }

    /**
     * With the caption filter on, checks the newest uploads of [unknown] captions (newest first) without
     * being asked, within [AutoProbe]'s limits, only while online and idle, and quietly: the rows update,
     * the status stays. A failure stops background checks until the app restarts; the learner's own
     * check still reports why.
     */
    fun autoProbe(unknown:List<String>):Boolean {
        if(!captionsOnly || autoHalted || work!=null || !hasNetwork()) return false
        val batch=AutoProbe.next(unknown,autoTried)
        if(batch.isEmpty()) return false
        return start(BoardWork.PROBE,null,quiet=true) {
            probing=batch.toSet()
            try {
                for(id in batch) {
                    if(!captionsOnly || !hasNetwork()) break
                    // Only an upload actually asked about counts against the session's limit.
                    autoTried+=id
                    val state=checkNotNull(pacer.run { withContext(io) { source.captions(id) } })
                    dao.learnCaptions(id,state)
                    probing=probing-id
                }
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { autoHalted=true }
        }
    }

    /** Keeps what an opened video revealed about its captions. This costs no request. */
    fun learn(v:Video) {
        if(v.englishCaptions==CaptionState.UNKNOWN) return
        scope.launch {
            try { dao.learnCaptions(v.id,v.englishCaptions) }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { /* A missed note only leaves the mark unknown. */ }
        }
    }

    companion object {
        const val BUSY="Đang có một việc khác với danh sách kênh. Đợi việc đó xong rồi thử lại."
        const val NOT_A_CHANNEL="Chưa nhận ra kênh. Dán liên kết kênh YouTube, @handle hoặc mã kênh bắt đầu bằng UC."

        /** Reads a picked file as UTF-8, refusing anything larger than a real subscription export. */
        fun readLimited(input:InputStream):String {
            // InputStream.readNBytes needs API 33; this loop stops one byte past the limit on every version.
            val out=java.io.ByteArrayOutputStream()
            val chunk=ByteArray(64*1024)
            while(out.size()<=SubscriptionImport.MAX_BYTES) {
                val n=input.read(chunk,0,minOf(chunk.size,SubscriptionImport.MAX_BYTES+1-out.size()))
                if(n<0) break
                out.write(chunk,0,n)
            }
            if(out.size()>SubscriptionImport.MAX_BYTES) throw SubscriptionFileTooLarge()
            return out.toString(Charsets.UTF_8.name())
        }

        /** The shared source wording, with what stays available on this device. */
        fun failureText(e:Exception):String = when(e) {
            is ImportFormatException -> "Tệp không phải danh sách kênh từ Google Takeout (subscriptions.csv) hoặc NewPipe (JSON)."
            is SubscriptionFileTooLarge -> "Tệp lớn hơn 5 MB nên không phải danh sách kênh."
            else -> SourceFailure.text(e,unavailable="Kênh hoặc video này không khả dụng.",other="Lỗi nguồn. Danh sách đã lưu vẫn còn.")
        }

        fun importText(list:ImportedList,added:Int):String {
            val kept=list.channels.size-added
            val parts=mutableListOf("Đã thêm $added kênh mới")
            if(kept>0) parts+="$kept kênh đã theo dõi từ trước"
            if(list.skipped>0) parts+="bỏ qua ${list.skipped} dòng không phải kênh YouTube"
            return parts.joinToString(", ")+"."+if(added>0) " Bấm Làm mới để tải video mới." else ""
        }

        fun refreshText(s:RefreshSummary,added:Int):String {
            val stop=s.stoppedBy
            val done="${s.listed}/${s.total} kênh"
            val head=when {
                stop!=null -> "Đã dừng sau $done. ${SourceFailure.text(stop)} Video đã lưu vẫn còn."
                else -> "Đã làm mới $done, có $added video mới."
            }
            val extra=listOfNotNull(
                s.unavailable.takeIf { it>0 }?.let { "$it kênh không khả dụng." },
                s.failed.takeIf { it>0 }?.let { "$it kênh gặp lỗi nguồn." },
            )
            return (listOf(head)+extra).joinToString(" ")
        }

        fun probeText(found:List<CaptionState>):String {
            if(found.size==1) return when(found.single()) {
                CaptionState.EN_MANUAL -> "Video có phụ đề tiếng Anh thủ công."
                CaptionState.EN_AUTO -> "Video chỉ có phụ đề tiếng Anh tự sinh."
                CaptionState.NO_EN -> "Video không có phụ đề tiếng Anh."
                CaptionState.UNKNOWN -> "Chưa xác định được phụ đề của video."
            }
            val english=found.count { it.hasEnglish }
            val unknown=found.count { it==CaptionState.UNKNOWN }
            return "Đã kiểm tra ${found.size} video: $english video có phụ đề tiếng Anh." +
                if(unknown>0) " $unknown video chưa xác định được." else ""
        }
    }
}
