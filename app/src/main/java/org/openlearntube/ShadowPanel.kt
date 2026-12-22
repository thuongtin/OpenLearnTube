package org.openlearntube

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/** [blocked] is true while something else holds the microphone; the panel then neither plays nor records. */
@Composable internal fun ShadowPanel(source:String?,cue:Line,lesson:String?=source,blocked:Boolean=false) {
    var expanded by remember { mutableStateOf(false) }
    StudyButton(if(expanded) "Đóng so giọng" else "So giọng theo câu"){ expanded=!expanded }
    if(!expanded) return
    val ctx=LocalContext.current
    var original by remember { mutableStateOf<List<VoiceFrame>?>(null) }
    var mine by remember { mutableStateOf(emptyList<VoiceFrame>()) }
    var message by remember { mutableStateOf("Đang đọc âm thanh…") }
    LaunchedEffect(source,cue) {
        if(source==null || !source.startsWith("file://")) {
            message="Tải bài rồi mở bản đã tải để so giọng trên máy."
            return@LaunchedEffect
        }
        if(cue.start<0 || cue.end-cue.start !in 100L..20000L) {
            message="Chọn câu dài từ 0,1 đến 20 giây."
            return@LaunchedEffect
        }
        try {
            original=withContext(Dispatchers.IO) {
                val wav=File.createTempFile("reference",".wav",ctx.cacheDir)
                try {
                    decodeToWav(File(requireNotNull(source.toUri().path)),wav,cue.start until cue.end)
                    require(wav.length() in 46L..640100L)
                    val buffer=ByteBuffer.wrap(wav.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
                    buffer.position(Pcm.HEADER)
                    voiceCurve(ShortArray(buffer.remaining()/2){buffer.short})
                } finally { wav.delete() }
            }
            message=""
        } catch(e:CancellationException) { throw e }
        catch(_:Exception) { message="Không đọc được câu gốc." }
    }
    val scope=rememberCoroutineScope()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var job by remember { mutableStateOf<Job?>(null) }
    val journal=remember(lesson,cue) { VoiceJournal(File(ctx.noBackupFilesDir,"practice"),lesson.orEmpty(),cue) }
    var keep by remember(journal) { mutableStateOf(false) }
    var clips by remember(journal) { mutableStateOf(emptyList<File>()) }
    var playing by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var confirm by remember { mutableStateOf(false) }
    fun silence() { playing?.release(); playing=null }
    val held by rememberUpdatedState(blocked)
    fun play(clip:File) {
        silence()
        if(held) return
        try {
            val player=android.media.MediaPlayer()
            playing=player
            player.setOnCompletionListener { if(playing===it) silence() }
            player.setOnErrorListener { failed,_,_ ->
                if(playing===failed) { silence(); message="Không phát được bản ghi." }
                true
            }
            player.setOnPreparedListener { if(playing===it) it.start() }
            player.setDataSource(clip.absolutePath)
            player.prepareAsync()
        } catch(_:Exception) { silence(); message="Không phát được bản ghi." }
    }
    var take by remember(cue) { mutableStateOf<ShortArray?>(null) }
    var recording by remember { mutableStateOf(false) }
    val revision by VoiceJournal.changes.collectAsState()
    LaunchedEffect(journal,job,revision) {
        if(job==null) clips=withContext(Dispatchers.IO) { journal.list() }
    }
    fun remove(clip:File?) {
        silence()
        job=scope.launch {
            try {
                if(!withContext(Dispatchers.IO) { journal.remove(clip) }) message="Chưa xóa được hết bản ghi."
                else message="Đã xóa."
            } finally { job=null }
        }
    }
    val stop=remember { AtomicBoolean() }
    LaunchedEffect(blocked) { if(blocked) { silence(); job?.cancel() } }
    DisposableEffect(lifecycle,ctx) {
        val noisy=object:android.content.BroadcastReceiver() {
            override fun onReceive(context:android.content.Context,intent:android.content.Intent) {
                if(intent.action==android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY) silence()
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(ctx,noisy,
            android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_PAUSE) { silence(); job?.cancel() }
        }
        lifecycle.addObserver(observer)
        onDispose { silence(); job?.cancel(); lifecycle.removeObserver(observer); ctx.unregisterReceiver(noisy) }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        message=if(it) "Bấm ghi để bắt đầu." else "Cần quyền mic để ghi giọng."
    }
    val ref=original
    if(ref!=null) {
        Text("Biên độ và cao độ ước tính (70 tới 400 Hz), cùng thang thời gian. Nhạc nền và tiếng ồn có thể làm sai cao độ. Tối đa 20 giây. Phần này không gửi mic ra ngoài. Mặc định chỉ xử lý trong RAM.")
        val colors=MaterialTheme.colorScheme
        Text("Gốc: ${ref.size*20} ms",color=colors.primary)
        if(mine.isNotEmpty()) Text("Bạn: ${mine.size*20} ms",color=colors.tertiary)
        Canvas(Modifier.fillMaxWidth().height(144.dp)) {
            val step=size.width/maxOf(ref.size,mine.size)
            for((data,color) in listOf(ref to colors.primary,mine to colors.tertiary)) {
                var previous:Offset?=null
                data.forEachIndexed { i,f ->
                    val x=i*step
                    val h=size.height*.23f
                    drawLine(color.copy(alpha=.55f),Offset(x,h*(1-f.peak)),Offset(x,h*(1+f.peak)),step.coerceAtLeast(1f))
                    val point=if(f.hz>0) Offset(x,size.height*(1f-f.hz/850f)) else null
                    if(point!=null) {
                        drawCircle(color,1.5.dp.toPx(),point)
                        previous?.let { drawLine(color,it,point,2.dp.toPx()) }
                    }
                    previous=point
                }
            }
        }
        Text("Lưu bản ghi mới trên máy đến khi đóng bảng")
        Switch(modifier=Modifier.semantics { contentDescription="Lưu bản ghi mới trên máy" },checked=keep,onCheckedChange={ keep=it },enabled=job==null)
        StudyButton(if(recording) "Dừng ghi" else "Ghi giọng của tôi",enabled=!blocked && (job==null || recording)) {
            if(job!=null) stop.set(true)
            else if(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)
                permission.launch(Manifest.permission.RECORD_AUDIO)
            else if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                silence()
                recording=true
                val save=if(keep) journal.writer() else null
                stop.set(false)
                mine=emptyList()
                take=null
                message=""
                job=scope.launch {
                    try {
                        val samples=withContext(Dispatchers.IO) { capture(stop,save) }
                        mine=withContext(Dispatchers.Default) { voiceCurve(samples) }
                        if(mine.any { it.hz>0 }) take=samples
                        if(save!=null && samples.isNotEmpty()) {
                            message="Đã lưu trên máy."
                        }
                        if(mine.none { it.hz>0 }) message=(message+" Chưa nhận rõ giọng. Hãy thử lại.").trim()
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) { message="Không ghi được âm thanh." }
                    finally { recording=false; job=null }
                }
            }
        }
    }
    if(message.isNotEmpty()) Text(message)
    // A sample can arrive after recording has started or the screen was left; it then only stays cached.
    GeminiVoice(cue.text,take,recording || blocked) { if(!recording && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) play(it) }
    Text("Nhật ký câu này: ${clips.size}")
    if(playing!=null) StudyButton("Dừng nghe") { silence() }
    for(clip in clips) {
        val stamp=remember(clip) { java.text.DateFormat.getDateTimeInstance().format(java.util.Date(clip.lastModified())) }
        StudyButton("Nghe $stamp",enabled=job==null && !blocked) { play(clip) }
        StudyButton("Xóa $stamp",enabled=job==null) { remove(clip) }
    }
    StudyButton("Xóa nhật ký mọi bài",enabled=job==null) { confirm=true }
    if(confirm) AlertDialog(onDismissRequest={ confirm=false },title={Text("Xóa bản ghi của tất cả bài?")},
        confirmButton={TextButton(onClick={confirm=false; remove(null)}) {Text("Xóa tất cả")}},
        dismissButton={TextButton(onClick={confirm=false}) {Text("Hủy")}})

}

@androidx.annotation.RequiresPermission(Manifest.permission.RECORD_AUDIO)
private suspend fun capture(stop:AtomicBoolean,save:((ShortArray)->Unit)?):ShortArray {
    val format=AudioFormat.CHANNEL_IN_MONO
    val encoding=AudioFormat.ENCODING_PCM_16BIT
    val recorder=AudioRecord(MediaRecorder.AudioSource.MIC,16000,format,encoding,
        maxOf(8192,AudioRecord.getMinBufferSize(16000,format,encoding)))
    val samples=ShortArray(320000)
    var n=0
    try {
        recorder.startRecording()
        check(recorder.recordingState==AudioRecord.RECORDSTATE_RECORDING)
        val deadline=android.os.SystemClock.elapsedRealtime()+20000
        while(!stop.get() && n<samples.size && android.os.SystemClock.elapsedRealtime()<deadline) {
            currentCoroutineContext().ensureActive()
            val count=recorder.read(samples,n,minOf(640,samples.size-n),AudioRecord.READ_NON_BLOCKING)
            check(count>=0)
            if(count==0) delay(10) else n+=count
        }
    } catch(e:CancellationException) {
        // Only an explicit Stop commits a take interrupted by panel disposal.
        if(!stop.get()) throw e
    } finally { recorder.release() }
    if(n>0) save?.invoke(samples.copyOf(n))
    return samples.copyOf(n)
}

@Composable internal fun ClearPractice() {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    StudyButton("Xóa mọi bản ghi luyện nói") { confirm=true }
    if(confirm) ConfirmDialog("Xóa nhật ký luyện nói?","Xóa tất cả bản ghi trên máy.","Xóa",true,
        onConfirm={
            confirm=false
            scope.launch {
                val ok=withContext(Dispatchers.IO) { VoiceJournal.clear(File(ctx.noBackupFilesDir,"practice")) }
                result=if(ok) "Đã xóa nhật ký." else "Chưa xóa hết bản ghi."
            }
        },onDismiss={ confirm=false },detail="Không thể hoàn tác.")
    if(result.isNotEmpty()) Text(result)
}
