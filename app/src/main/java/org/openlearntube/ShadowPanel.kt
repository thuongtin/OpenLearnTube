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

@Composable internal fun ShadowPanel(source:String?,cue:Line) {
    var expanded by remember { mutableStateOf(false) }
    StudyButton(if(expanded) "Đóng so giọng" else "So giọng theo câu"){ expanded=!expanded }
    if(!expanded) return
    if(source==null || !source.startsWith("file://")) {
        Text("Tải bài rồi mở bản đã tải để so giọng trên máy.")
        return
    }
    if(cue.start<0 || cue.end-cue.start !in 100L..20000L) {
        Text("Chọn câu dài từ 0,1 đến 20 giây.")
        return
    }
    val ctx=LocalContext.current
    var original by remember { mutableStateOf<List<VoiceFrame>?>(null) }
    var mine by remember { mutableStateOf(emptyList<VoiceFrame>()) }
    var message by remember { mutableStateOf("Đang đọc âm thanh…") }
    LaunchedEffect(source,cue) {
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
    val stop=remember { AtomicBoolean() }
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_PAUSE) { stop.set(true); job?.cancel() }
        }
        lifecycle.addObserver(observer)
        onDispose { stop.set(true); job?.cancel(); lifecycle.removeObserver(observer) }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        message=if(it) "Bấm ghi để bắt đầu." else "Cần quyền mic để ghi giọng."
    }
    val ref=original
    if(ref!=null) {
        Text("Biên độ và cao độ ước tính (70 tới 400 Hz), cùng thang thời gian. Nhạc nền và tiếng ồn có thể làm sai cao độ. Mic chỉ xử lý trong RAM, tối đa 20 giây.")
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
        StudyButton(if(job==null) "Ghi giọng của tôi" else "Dừng ghi") {
            if(job!=null) stop.set(true)
            else if(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)
                permission.launch(Manifest.permission.RECORD_AUDIO)
            else if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                stop.set(false)
                mine=emptyList()
                message=""
                job=scope.launch {
                    try {
                        mine=withContext(Dispatchers.IO) { capture(stop) }
                        if(mine.none { it.hz>0 }) message="Chưa nhận rõ giọng. Hãy thử lại."
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) { message="Không ghi được âm thanh." }
                    finally { job=null }
                }
            }
        }
    }
    if(message.isNotEmpty()) Text(message)
}

@androidx.annotation.RequiresPermission(Manifest.permission.RECORD_AUDIO)
private suspend fun capture(stop:AtomicBoolean):List<VoiceFrame> {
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
    } finally { recorder.release() }
    return voiceCurve(samples.copyOf(n))
}
