package org.openlearntube

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** The device side of a session. Needs the microphone permission. */
@android.annotation.SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
private class DeviceLiveAudio(ctx:Context,lost:()->Unit):LiveAudio {
    private val manager=ctx.getSystemService(AudioManager::class.java)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    // The request without AudioFocusRequest works on every supported API level.
    private val focus=AudioManager.OnAudioFocusChangeListener { if(it<0) lost() }
    private val recorder:AudioRecord
    private val track:AudioTrack
    private val echo:AcousticEchoCanceler?
    // Release waits for a read or write in progress on another thread.
    private val input=Any()
    private val output=Any()
    @Volatile private var closed=false

    init {
        check(manager.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            ==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        var record:AudioRecord?=null
        var player:AudioTrack?=null
        try {
            record=AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,LIVE_INPUT_RATE,AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,maxOf(4*LIVE_CHUNK,
                    AudioRecord.getMinBufferSize(LIVE_INPUT_RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)))
            record.startRecording()
            check(record.recordingState==AudioRecord.RECORDSTATE_RECORDING)
            player=AudioTrack.Builder().setAudioAttributes(attributes)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(LIVE_OUTPUT_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(maxOf(LIVE_OUTPUT_RATE,AudioTrack.getMinBufferSize(LIVE_OUTPUT_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT)))
                .build()
            player.play()
        } catch(e:Exception) {
            record?.release(); player?.release(); manager.abandonAudioFocus(focus)
            throw e
        }
        recorder=record
        track=player
        echo=if(AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(recorder.audioSessionId)
            ?.also { it.enabled=true } else null
    }

    override fun read(buffer:ByteArray)=synchronized(input) {
        if(closed) 0 else recorder.read(buffer,0,buffer.size,AudioRecord.READ_BLOCKING)
    }
    // Non-blocking writes, so closing never has to wait for a stalled speaker.
    override fun play(pcm:ByteArray) {
        var sent=0
        while(sent<pcm.size && !closed) {
            val written=synchronized(output) { if(closed) -1 else track.write(pcm,sent,pcm.size-sent,AudioTrack.WRITE_NON_BLOCKING) }
            if(written<0) return
            sent+=written
            if(written==0) Thread.sleep(10)
        }
    }
    override fun flush() { if(!closed) { track.pause(); track.flush(); track.play() } }
    override fun close() {
        closed=true
        // Stopping unblocks a pending write or read before the release.
        runCatching { track.pause(); track.flush() }
        runCatching { recorder.stop() }
        synchronized(input) { echo?.release(); recorder.release() }
        synchronized(output) { track.release() }
        manager.abandonAudioFocus(focus)
    }
}

/**
 * A spoken conversation about one sentence, closed until asked for. [onActive] tells the caller while
 * a session holds the microphone, so nothing else plays or records into it.
 */
@Composable internal fun GeminiLive(sentence:String,onActive:(Boolean)->Unit={}) {
    var open by remember { mutableStateOf(false) }
    StudyButton(if(open) "Đóng luyện nói trực tiếp" else "Luyện nói trực tiếp (Gemini)") { open=!open }
    if(!open) return
    if(sentence.isBlank() || sentence.length>SPEECH_MAX_CHARS) { Text("Câu này quá dài để gửi."); return }
    val ctx=LocalContext.current
    val view=LocalView.current
    val scope=rememberCoroutineScope()
    val session=remember { TutorSession(scope) }
    var agreed by remember { mutableStateOf(false) }
    var lines by remember { mutableStateOf(emptyList<LiveLine>()) }
    var listening by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted=it }
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle,session) {
        // Leaving the screen or unplugging headphones ends the session: the microphone never stays on unseen.
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_PAUSE) session.cancel() }
        val noisy=object:BroadcastReceiver() {
            override fun onReceive(context:Context,intent:Intent) {
                if(intent.action==AudioManager.ACTION_AUDIO_BECOMING_NOISY) session.cancel()
            }
        }
        lifecycle.addObserver(observer)
        ContextCompat.registerReceiver(ctx,noisy,IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { session.cancel(); lifecycle.removeObserver(observer); ctx.unregisterReceiver(noisy) }
    }
    DisposableEffect(session.loading) {
        if(session.loading) { view.keepScreenOn=true; onActive(true) }
        onDispose { view.keepScreenOn=false; onActive(false) }
    }
    Text("Tới $GEMINI_HOST: tiếng từ micro trong suốt phiên và câu đang học. Phiên tự kết thúc sau 5 phút. Ước tính khoảng 0,02 đến 0,05 USD mỗi phút, phiên dài tốn hơn mỗi phút. Nói khi Gemini đã dừng. $GEMINI_DATA_USE")
    Text(sentence)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
        Switch(agreed,{ agreed=it; if(!it) session.cancel() },
            Modifier.semantics { contentDescription="Đồng ý gửi giọng nói trực tiếp của tôi" })
        Text("Đồng ý gửi giọng nói trực tiếp của tôi")
    }
    if(!granted) StudyButton("Cho phép dùng micro") { permission.launch(Manifest.permission.RECORD_AUDIO) }
    AiConsent(GEMINI_HOST,"Bắt đầu nói chuyện",agreed && granted,session,cancelLabel="Kết thúc phiên nói",purpose="bắt đầu luyện nói",
        busyLabel=if(listening) "Đang trò chuyện, hãy nói tiếng Anh." else "Đang kết nối…") { key ->
        lines=emptyList()
        try {
            liveTalk(key,sentence,aiClient.newBuilder().callTimeout(0,java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(0,java.util.concurrent.TimeUnit.SECONDS)
                // Pings notice a dead network while neither side is talking.
                .pingInterval(20,java.util.concurrent.TimeUnit.SECONDS).build(),
                { DeviceLiveAudio(ctx.applicationContext) { session.cancel() } },
                { listening=true },{ lines=appendLine(lines,it) })
        } finally { listening=false }
        "Đã kết thúc phiên."
    }
    Column(Modifier.semantics { liveRegion=LiveRegionMode.Polite },verticalArrangement=Arrangement.spacedBy(4.dp)) {
        for(line in lines) Text("${if(line.mine) "Bạn" else "Gemini"}: ${line.text}")
    }
}
