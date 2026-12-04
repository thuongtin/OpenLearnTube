package org.openlearntube

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class Playback:MediaSessionService() {
    private lateinit var session:MediaSession
    lateinit var engine:ExoPlayer; private set
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val dao by lazy { StudyDb.get(this).dao() }
    var source:Video?=null; private set
    var segment:Line?=null; private set
    private var loop=false
    companion object { val running=MutableStateFlow<Playback?>(null) }
    override fun onCreate() {
        super.onCreate()
        engine=ExoPlayer.Builder(this).setAudioAttributes(AudioAttributes.DEFAULT,true).setHandleAudioBecomingNoisy(true).build()
        engine.setWakeMode(C.WAKE_MODE_LOCAL)
        val intent=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
        session=MediaSession.Builder(this,engine).setSessionActivity(intent).build()
        running.value=this
        scope.launch {
            var tick=0
            while(isActive) {
                delay(50)
                val pos=engine.currentPosition
                segment?.let { if(engine.isPlaying && pos>=it.end) { if(loop) engine.seekTo(it.start) else { engine.pause(); segment=null } } }
                if(++tick==15) { tick=0; checkpoint() }
            }
        }
    }
    private suspend fun checkpoint() { source?.id?.let { dao.position(it,engine.currentPosition.coerceAtLeast(0)) } }
    fun open(video:Video,position:Long) {
        val factory=DefaultMediaSourceFactory(this)
        fun item(uri:String)=MediaItem.Builder().setUri(uri).setMediaId(video.id).setMediaMetadata(MediaMetadata.Builder().setTitle(video.title).build()).build()
        val base=factory.createMediaSource(item(video.video ?: requireNotNull(video.audio)))
        val src=if(video.split) MergingMediaSource(base,factory.createMediaSource(item(requireNotNull(video.audio)))) else base
        source=video; segment=null
        engine.setMediaSource(src,position.coerceAtLeast(0)); engine.prepare(); engine.play()
    }
    fun listen(cue:Line,repeat:Boolean) { segment=cue; loop=repeat; engine.seekTo(cue.start); engine.play() }
    fun continuous() { segment=null }
    override fun onGetSession(controllerInfo:MediaSession.ControllerInfo)=session
    override fun onDestroy() { running.value=null; scope.cancel(); session.release(); engine.release(); super.onDestroy() }
}
