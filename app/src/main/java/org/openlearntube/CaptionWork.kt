package org.openlearntube

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** What to transcribe: the audio of [source], and the source's own English cues when it has them. */
data class CaptionRequest(val source:String,val title:String,val audio:String,val captions:List<Line>?)

/** How far a caption job is. [done] is 0 to 1 within the whole job. */
data class CaptionProgress(val source:String,val title:String,val stage:Stage,val done:Float,val cooling:Boolean=false) {
    enum class Stage { AUDIO, DECODE, LISTEN, SAVE }
}

/** How a caption job ended; [timed] counts the cues that got word timing. */
data class CaptionOutcome(val source:String,val ok:Boolean,val message:String,val timed:Int=0)

/**
 * Turns the audio of one video into word timing: fetches the audio (or reads it from an offline
 * pack), decodes it to 16 kHz mono, cuts it at quiet moments into windows of 15 to 30 seconds and
 * sends them to the recognizer a few at a time, so the model loads once per batch and the job can
 * pause between batches. The source's own captions get word timing aligned to what was heard;
 * a video without English captions gets captions built from the heard words. Temporary audio is
 * deleted whatever happens.
 */
internal class CaptionPipeline(
    private val work:File,
    private val store:ModelStore,
    private val runner:CrispAsr,
    private val dao:StudyDao,
    private val fetch:RangeFetch=HttpRangeFetch,
    private val freeBytes:(File)->Long={ it.usableSpace },
    /** True while the device is too warm to keep transcribing. */
    private val hot:()->Boolean={ false },
    private val now:()->Long=System::currentTimeMillis,
) {
    suspend fun run(r:CaptionRequest,report:(CaptionProgress)->Unit):CaptionOutcome = withContext(Dispatchers.IO) {
        val model=store.installed() ?: throw IOException("The caption model is not downloaded")
        work.deleteRecursively()
        check(work.mkdirs()) { "Cannot create $work" }
        try {
            fun progress(stage:CaptionProgress.Stage,done:Float,cooling:Boolean=false)=
                report(CaptionProgress(r.source,r.title,stage,done.coerceIn(0f,1f),cooling))
            progress(CaptionProgress.Stage.AUDIO,0f)
            val audio=audioFile(r.audio) { progress(CaptionProgress.Stage.AUDIO,it*AUDIO_SHARE) }
            val wav=File(work,"all.wav")
            val energy=try {
                decodeToWav(audio,wav) { progress(CaptionProgress.Stage.DECODE,AUDIO_SHARE+it*DECODE_SHARE) }
            } finally { if(audio.parentFile==work) audio.delete() }
            val windows=AudioWindows.split(energy).filterNot { AudioWindows.silent(energy,it) }
            val heard=ArrayList<HeardWord>()
            val listenFrom=AUDIO_SHARE+DECODE_SHARE
            val total=windows.sumOf { it.last-it.first+1 }.coerceAtLeast(1)
            var finished=0L
            for(batch in batches(windows)) {
                while(hot()) {
                    progress(CaptionProgress.Stage.LISTEN,listenFrom+finished.toFloat()/total*LISTEN_SHARE,cooling=true)
                    delay(COOL_POLL_MS)
                }
                progress(CaptionProgress.Stage.LISTEN,listenFrom+finished.toFloat()/total*LISTEN_SHARE)
                val parts=batch.mapIndexed { i,w ->
                    File(work,"w$i.wav").also { Pcm.slice(wav,w.first*Pcm.FRAME,(w.last+1)*Pcm.FRAME,it) }
                }
                try {
                    runner.transcribeAll(store.file(model),parts,batch.map { it.first*Pcm.FRAME_MS },work).forEach { heard+=it }
                } finally { parts.forEach { it.delete() } }
                finished+=batch.sumOf { it.last-it.first+1 }
            }
            wav.delete()
            progress(CaptionProgress.Stage.SAVE,listenFrom+LISTEN_SHARE)
            heard.sortBy { it.start }
            save(r,model,heard,windows.drop(1).map { it.first*Pcm.FRAME_MS })
        } finally {
            work.deleteRecursively()
        }
    }

    private suspend fun save(r:CaptionRequest,model:AsrModel,heard:List<HeardWord>,cuts:List<Long>):CaptionOutcome {
        if(heard.isEmpty()) return CaptionOutcome(r.source,false,"Không nghe thấy lời nói tiếng Anh trong video này.")
        val own=r.captions
        if(own!=null) {
            val aligned=WordAlign.align(own,heard)
            val timed=aligned.count { it.words.isNotEmpty() }
            if(timed==0) return CaptionOutcome(r.source,false,"Lời nghe được không khớp với phụ đề của video.")
            withContext(NonCancellable) {
                dao.timing(WordTiming(r.source,"en",ORIGIN_SOURCE,model.id,now(),TimedLines.fingerprint(own),TimedLines.encode(aligned)))
            }
            return CaptionOutcome(r.source,true,"Đã khớp thời gian từng từ cho $timed/${own.size} câu.",timed)
        }
        val lines=CaptionSentences.build(heard,cuts)
        if(lines.isEmpty()) return CaptionOutcome(r.source,false,"Không nghe thấy lời nói tiếng Anh trong video này.")
        withContext(NonCancellable) {
            dao.timing(WordTiming(r.source,"en",ORIGIN_DEVICE,model.id,now(),"",TimedLines.encode(lines)))
        }
        return CaptionOutcome(r.source,true,"Đã tạo ${lines.size} câu phụ đề trên máy.",lines.count { it.words.isNotEmpty() })
    }

    /** A local file as it is, a remote one copied into the work directory. */
    private suspend fun audioFile(audio:String,progress:(Float)->Unit):File {
        if(audio.startsWith("file:")) return File(requireNotNull(audio.toUri().path))
        require(audio.startsWith("https://")) { "Unsupported audio source" }
        return File(work,"audio").also { downloadAudio(fetch,audio,it,{ freeBytes(work)>=MIN_FREE },progress) }
    }

    companion object {
        const val ORIGIN_SOURCE="source"
        const val ORIGIN_DEVICE="device"
        /** About two minutes of audio per runner start: the model loads in a second or two. */
        const val BATCH_MS=120_000L
        private const val COOL_POLL_MS=15_000L
        private const val MIN_FREE=200L*1024*1024
        private const val AUDIO_SHARE=0.1f
        private const val DECODE_SHARE=0.1f
        private const val LISTEN_SHARE=0.78f

        fun batches(windows:List<LongRange>):List<List<LongRange>> {
            val out=ArrayList<List<LongRange>>()
            var cur=ArrayList<LongRange>(); var ms=0L
            for(w in windows) {
                val len=(w.last-w.first+1)*Pcm.FRAME_MS
                if(cur.isNotEmpty() && ms+len>BATCH_MS) { out+=cur; cur=ArrayList(); ms=0 }
                cur+=w; ms+=len
            }
            if(cur.isNotEmpty()) out+=cur
            return out
        }
    }
}

/** Without a length, assume a ten-minute talk at 128 kbit/s for the progress bar. */
private const val AUDIO_GUESS=10_000_000L

/**
 * Copies the audio stream at [url] to [out]. A body that ends cleanly but early would decode as a
 * shorter recording and replace complete timing, so the file must fill the boxes or elements its
 * container declares, as an offline download must. [room] is checked every MiB.
 */
internal suspend fun downloadAudio(fetch:RangeFetch,url:String,out:File,room:()->Boolean,progress:(Float)->Unit) {
    fetch.request(url,0).use { body ->
        if(body.code!=200) throw IOException("Audio download failed: HTTP ${body.code}")
        coroutineScope {
            val watch=launch(Dispatchers.Default,start=CoroutineStart.UNDISPATCHED) {
                try { awaitCancellation() } finally { body.close() }
            }
            try {
                out.outputStream().use { o ->
                    val buf=ByteArray(64*1024); var count=0L
                    while(true) {
                        currentCoroutineContext().ensureActive()
                        val n=body.stream.read(buf)
                        if(n<0) break
                        o.write(buf,0,n); count+=n
                        if(count%(1L shl 20)<n) {
                            if(!room()) throw IOException("Not enough free space")
                            progress(minOf(0.95f,count/AUDIO_GUESS.toFloat()))
                        }
                    }
                }
            } catch(e:IOException) {
                currentCoroutineContext().ensureActive()
                throw e
            } finally { watch.cancel() }
        }
    }
    try { verifyContainerExtents(out) } catch(e:IllegalStateException) { throw IOException("Audio download ended early",e) }
    progress(1f)
}

/**
 * Stored word timing applied to a video: captions made on the device, or timing for its own
 * captions. A stored result is the newest one, so it wins over what an offline pack carries; the
 * pack's copy stays when nothing usable is stored.
 */
internal suspend fun StudyDao.withHeard(v:Video):Video {
    val en=v.en
    if(en==null || en.model!=null) {
        val row=timing(v.id,"en",CaptionPipeline.ORIGIN_DEVICE) ?: return v
        val lines=TimedLines.decode(row.body) ?: return v
        return v.copy(en=Track("en",true,lines,row.model))
    }
    val row=timing(v.id,"en",CaptionPipeline.ORIGIN_SOURCE)?.takeIf { it.cues==TimedLines.fingerprint(en.lines) } ?: return v
    val timed=TimedLines.decode(row.body) ?: return v
    val plain=en.lines.map { it.copy(words=emptyList()) }
    val attached=TimedLines.attach(plain,timed)
    return if(attached===plain) v else v.copy(en=en.copy(lines=attached))
}

/** True while the device is too warm for a long transcription; it waits between batches. */
internal fun deviceHot(ctx:Context):Boolean {
    if(Build.VERSION.SDK_INT<Build.VERSION_CODES.Q) return false
    val power=ctx.getSystemService(PowerManager::class.java) ?: return false
    if(power.currentThermalStatus>=PowerManager.THERMAL_STATUS_MODERATE) return true
    if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.R) {
        val headroom=power.getThermalHeadroom(10)
        if(!headroom.isNaN() && headroom>=0.9f) return true
    }
    return false
}

/**
 * Runs [block] holding a partial wake lock, so a caption job goes on with the screen off and nothing
 * playing: a foreground service keeps the process, not the CPU. The lock lapses by itself after
 * [limit] (Android 15 ends the service after six hours anyway) and is released when [block] ends,
 * fails or is cancelled. [block] gets the lock, or null when the device offers none.
 */
internal suspend fun <T> awake(ctx:Context,limit:Long=WAKE_LIMIT_MS,block:suspend (PowerManager.WakeLock?)->T):T {
    val lock=ctx.getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"OpenLearnTube:captions")
    lock?.setReferenceCounted(false)
    lock?.acquire(limit)
    try { return block(lock) } finally { if(lock?.isHeld==true) lock.release() }
}
private const val WAKE_LIMIT_MS=6*60*60*1000L

/** The one caption job of the process: its progress, its outcome, and the service that keeps it alive. */
object CaptionJobs {
    private val _progress=MutableStateFlow<CaptionProgress?>(null)
    val progress=_progress.asStateFlow()
    private val _outcomes=MutableSharedFlow<CaptionOutcome>(replay=1,extraBufferCapacity=4)
    val outcomes=_outcomes.asSharedFlow()
    @Volatile private var pending:CaptionRequest?=null
    @Volatile internal var job:Job?=null

    val running get()=_progress.value!=null

    /** Starts a job unless one is running; false when another job holds the runner. */
    @Synchronized fun start(ctx:Context,r:CaptionRequest):Boolean {
        if(running || pending!=null) return false
        pending=r
        _progress.value=CaptionProgress(r.source,r.title,CaptionProgress.Stage.AUDIO,0f)
        ContextCompat.startForegroundService(ctx,Intent(ctx,CaptionService::class.java))
        return true
    }

    fun cancel(ctx:Context) {
        job?.cancel()
        if(pending!=null) ctx.startService(Intent(ctx,CaptionService::class.java).setAction(CaptionService.CANCEL))
    }

    @Synchronized internal fun take():CaptionRequest? = pending.also { pending=null }
    internal fun report(p:CaptionProgress) { if(_progress.value!=null) _progress.value=p }
    internal fun finish(o:CaptionOutcome?) {
        _progress.value=null
        if(o!=null) _outcomes.tryEmit(o)
    }
}

/**
 * Keeps a caption job running while the app is in the background, with a notification that shows
 * progress and can cancel it. One job at a time; the service stops itself when the job ends.
 */
class CaptionService:Service() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var last=0L

    override fun onBind(intent:Intent?):IBinder?=null

    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val request=CaptionJobs.take()
        promote(request?.title.orEmpty())
        if(intent?.action==CANCEL || request==null) {
            if(CaptionJobs.job==null) { CaptionJobs.finish(null); stop() }
            else CaptionJobs.job?.cancel()
            return START_NOT_STICKY
        }
        if(CaptionJobs.job!=null) return START_NOT_STICKY
        val captions=OnDeviceCaptions.store(this)
        val pipeline=CaptionPipeline(File(cacheDir,"asr-job"),captions,CrispAsr(File(applicationInfo.nativeLibraryDir)),
            StudyDb.get(this).dao(),hot={ deviceHot(this) })
        CaptionJobs.job=scope.launch {
            val outcome=try {
                awake(this@CaptionService) { pipeline.run(request) { p ->
                    CaptionJobs.report(p)
                    val t=System.currentTimeMillis()
                    if(t-last>=NOTIFY_MS) { last=t; scope.launch { notify(p) } }
                } }
            } catch(e:CancellationException) {
                CaptionOutcome(request.source,false,"Đã hủy tạo phụ đề.")
            } catch(e:OutOfMemoryError) {
                CaptionOutcome(request.source,false,"Máy không đủ bộ nhớ để nghe video này.")
            } catch(e:Exception) {
                CaptionOutcome(request.source,false,failureText(e))
            }
            CaptionJobs.job=null
            CaptionJobs.finish(outcome)
            stop()
        }
        return START_NOT_STICKY
    }

    private fun failureText(e:Exception)=when {
        e is AsrFailure -> "Bộ nhận dạng giọng nói gặp lỗi. Hãy thử lại."
        e.message?.contains("space",true)==true -> "Không đủ dung lượng trống để xử lý âm thanh."
        e.message?.contains("model",true)==true -> "Chưa tải model phụ đề."
        else -> "Không đọc được âm thanh của video."
    }

    private fun channel() {
        if(Build.VERSION.SDK_INT<Build.VERSION_CODES.O) return
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL,"Phụ đề trên máy",NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
    }

    private fun notification(title:String,p:CaptionProgress?):Notification {
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val cancel=PendingIntent.getService(this,1,Intent(this,CaptionService::class.java).setAction(CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val text=when {
            p==null -> "Đang chuẩn bị…"
            p.cooling -> "Máy đang nóng, tạm dừng cho máy nguội…"
            p.stage==CaptionProgress.Stage.AUDIO -> "Đang lấy âm thanh…"
            p.stage==CaptionProgress.Stage.DECODE -> "Đang đọc âm thanh…"
            p.stage==CaptionProgress.Stage.LISTEN -> "Đang nghe lời nói…"
            else -> "Đang lưu…"
        }
        return NotificationCompat.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_captions)
            .setContentTitle(title.ifBlank { "Tạo phụ đề trên máy" })
            .setContentText(text)
            .setProgress(100,((p?.done ?: 0f)*100).toInt(),p==null)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setContentIntent(open)
            .addAction(0,"Hủy",cancel)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun promote(title:String) {
        channel()
        val type=when {
            Build.VERSION.SDK_INT>=35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            else -> 0
        }
        val shown=notification(title,null)
        // Not ServiceCompat.startForeground: through androidx.core 1.19 it keeps only the types
        // API 34 knew, so mediaProcessing became "none" and Android 15 killed the app on start.
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) startForeground(NOTIFICATION,shown,type)
        else startForeground(NOTIFICATION,shown)
    }

    private fun notify(p:CaptionProgress) {
        if(CaptionJobs.job==null) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION,notification(p.title,p))
    }

    private fun stop() {
        ServiceCompat.stopForeground(this,ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Android 15 ends a media processing service after six hours in total; the job stops cleanly. */
    override fun onTimeout(startId:Int,fgsType:Int) { CaptionJobs.job?.cancel() ?: stop() }

    override fun onDestroy() {
        CaptionJobs.job?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CANCEL="org.openlearntube.captions.CANCEL"
        private const val CHANNEL="captions"
        private const val NOTIFICATION=381
        private const val NOTIFY_MS=1_000L
    }
}
