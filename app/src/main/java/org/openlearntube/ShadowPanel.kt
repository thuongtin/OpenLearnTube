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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/** The most microphone audio one shadowing take may hold, matching the longest supported sentence. */
internal const val SHADOW_RECORD_LIMIT_MS=20_000L

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ShadowPanel(source:String?,cue:Line,lesson:String?=source) {
    var expanded by remember { mutableStateOf(false) }
    StudyButton(if(expanded) "Đóng so giọng" else "So giọng theo câu"){ expanded=!expanded }
    if(!expanded) return
    val ctx=LocalContext.current
    var original by remember { mutableStateOf<List<VoiceFrame>?>(null) }
    var mine by remember { mutableStateOf(emptyList<VoiceFrame>()) }
    var message by remember { mutableStateOf("Đang đọc âm thanh…") }
    LaunchedEffect(source,cue) {
        if(source==null || !source.startsWith("file://")) {
            message="So giọng cần bản đã tải trên máy. Nếu bài có gói tải, chạm biểu tượng tải ở thanh trên cùng và chọn gói có âm thanh; sau đó mở gói đó trong Thư viện."
            return@LaunchedEffect
        }
        if(cue.start<0 || cue.end-cue.start !in 100L..SHADOW_RECORD_LIMIT_MS) {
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
    var clipsLoaded by remember(journal) { mutableStateOf(false) }
    var playing by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    fun silence() { playing?.release(); playing=null }
    val revision by VoiceJournal.changes.collectAsState()
    LaunchedEffect(journal,job,revision) {
        if(job==null) {
            clips=withContext(Dispatchers.IO) { journal.list() }
            clipsLoaded=true
        }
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
        Text("So sánh giọng của bạn với câu gốc bằng biên độ và cao độ ước tính (70–400 Hz), cùng thang thời gian. Nhạc nền và tiếng ồn có thể làm sai cao độ.")
        val colors=MaterialTheme.colorScheme
        Text("Mỗi lượt ghi tối đa 20 giây. Mặc định chỉ xử lý trong RAM và không gửi âm thanh micro đi.",
            style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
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
        var recording by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().heightIn(min=Dimens.touch),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Tự động lưu bản ghi mới trên máy",style=MaterialTheme.typography.titleSmall)
                Text("Tùy chọn này sẽ tự tắt khi bạn đóng bảng. Bản đã lưu vẫn nằm trên máy.",
                    style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
            }
            Switch(modifier=Modifier.semantics { contentDescription="Tự động lưu bản ghi mới trên máy" },
                checked=keep,onCheckedChange={ keep=it },enabled=job==null)
        }
        var recordingStartedAt by remember { mutableStateOf<Long?>(null) }
        var elapsedMs by remember { mutableLongStateOf(0L) }
        LaunchedEffect(recordingStartedAt) {
            val started=recordingStartedAt ?: return@LaunchedEffect
            while(true) {
                elapsedMs=(android.os.SystemClock.elapsedRealtime()-started).coerceIn(0L,SHADOW_RECORD_LIMIT_MS)
                delay(100)
            }
        }
        StudyButton(if(recording) "Dừng ghi" else "Ghi giọng của tôi",enabled=job==null || recording) {
            if(job!=null) stop.set(true)
            else if(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)
                permission.launch(Manifest.permission.RECORD_AUDIO)
            else if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                silence()
                recording=true
                val save=if(keep) journal.writer() else null
                stop.set(false)
                mine=emptyList()
                message=""
                elapsedMs=0L
                recordingStartedAt=android.os.SystemClock.elapsedRealtime()
                job=scope.launch {
                    try {
                        val samples=withContext(Dispatchers.IO) { capture(stop,save) }
                        recording=false
                        recordingStartedAt=null
                        elapsedMs=0L
                        message="Đang xử lý bản ghi…"
                        mine=withContext(Dispatchers.Default) { voiceCurve(samples) }
                        message=""
                        if(save!=null && samples.isNotEmpty()) {
                            message="Đã lưu trên máy."
                        }
                        if(mine.none { it.hz>0 }) {
                            message=(message+" Chưa nhận rõ giọng. Hãy thử lại.").trim()
                        }
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) { message="Không ghi được âm thanh." }
                    finally {
                        recording=false
                        recordingStartedAt=null
                        elapsedMs=0L
                        if(message=="Đang xử lý bản ghi…") message=""
                        job=null
                    }
                }
            }
        }
        if(recording) {
            val remaining=((SHADOW_RECORD_LIMIT_MS-elapsedMs)+999)/1000
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colors.error))
                    Text("Đang ghi · còn $remaining giây",style=MaterialTheme.typography.labelLarge,color=colors.error)
                }
                LinearProgressIndicator(progress={ (elapsedMs.toFloat()/SHADOW_RECORD_LIMIT_MS.toFloat()).coerceIn(0f,1f) },
                    modifier=Modifier.fillMaxWidth())
            }
        }
    }
    if(message.isNotEmpty()) Text(message,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    Text(if(!clipsLoaded) "Đang đọc bản ghi đã lưu…" else if(clips.isEmpty()) "Chưa có bản ghi nào được lưu cho câu này." else "Bản ghi đã lưu cho câu này: ${clips.size}",
        style=MaterialTheme.typography.titleSmall)
    if(playing!=null) StudyButton("Dừng nghe") { silence() }
    for(clip in clips) {
        val stamp=remember(clip) { practiceStamp(clip) }
        Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Bản ghi $stamp",style=MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    StudyButton("Nghe",AppIcons.Headphones,Emphasis.Tonal,enabled=job==null,semantic="Nghe bản ghi $stamp") {
                        silence()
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
                    StudyButton("Xóa",AppIcons.DeleteOutline,Emphasis.Text,enabled=job==null,danger=true,
                        semantic="Xóa bản ghi $stamp") { pendingDelete=clip }
                }
            }
        }
    }
    pendingDelete?.let { clip ->
        val stamp=remember(clip) { practiceStamp(clip) }
        ConfirmDialog("Xóa bản ghi này?","Bản ghi $stamp sẽ bị xóa khỏi máy.","Xóa",true,
            onConfirm={ remove(clip) },onDismiss={ pendingDelete=null },detail="Không thể hoàn tác.")
    }
    StudyButton("Xóa mọi bản ghi so giọng",AppIcons.DeleteOutline,Emphasis.Text,enabled=job==null,danger=true) { confirm=true }
    if(confirm) ConfirmDialog("Xóa mọi bản ghi so giọng?","Tất cả bản ghi so giọng của mọi bài đã lưu trên máy sẽ bị xóa.",
        "Xóa tất cả",true,onConfirm={ remove(null) },onDismiss={ confirm=false },detail="Không thể hoàn tác.")

}

private fun practiceStamp(clip:File):String =
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,APP_LOCALE)
        .format(java.util.Date(clip.lastModified()))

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
        val deadline=android.os.SystemClock.elapsedRealtime()+SHADOW_RECORD_LIMIT_MS
        while(!stop.get() && n<samples.size && android.os.SystemClock.elapsedRealtime()<deadline) {
            currentCoroutineContext().ensureActive()
            val count=recorder.read(samples,n,minOf(640,samples.size-n),AudioRecord.READ_NON_BLOCKING)
            check(count>=0)
            if(count==0) {
                delay(10)
            } else n+=count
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
    StudyButton("Xóa mọi bản ghi so giọng",AppIcons.DeleteOutline,Emphasis.Text,danger=true) { confirm=true }
    if(confirm) ConfirmDialog("Xóa mọi bản ghi so giọng?","Tất cả bản ghi so giọng của mọi bài đã lưu trên máy sẽ bị xóa.","Xóa",true,
        onConfirm={
            confirm=false
            scope.launch {
                val ok=withContext(Dispatchers.IO) { VoiceJournal.clear(File(ctx.noBackupFilesDir,"practice")) }
                result=if(ok) "Đã xóa mọi bản ghi so giọng." else "Chưa xóa hết bản ghi."
            }
        },onDismiss={ confirm=false },detail="Không thể hoàn tác.")
    if(result.isNotEmpty()) Text(result)
}
