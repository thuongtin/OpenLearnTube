package org.openlearntube

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteException
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.compose.runtime.*
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A denial from the media server is terminal, unlike an unavailable optional caption. */
@OptIn(UnstableApi::class)
internal class SourceLoadPolicy:DefaultLoadErrorHandlingPolicy() {
    private fun terminalUrl(info:LoadErrorHandlingPolicy.LoadErrorInfo)=
        generateSequence<Throwable>(info.exception){it.cause}.filterIsInstance<InvalidResponseCodeException>()
            // 410 ends attempts at this URL. The user can still retry or resolve a new URL.
            .any { it.responseCode==410 || SourceGate.http(it.responseCode)!=null }
    override fun getRetryDelayMsFor(loadErrorInfo:LoadErrorHandlingPolicy.LoadErrorInfo)=
        if(terminalUrl(loadErrorInfo)) C.TIME_UNSET else super.getRetryDelayMsFor(loadErrorInfo)
    override fun getFallbackSelectionFor(fallbackOptions:LoadErrorHandlingPolicy.FallbackOptions,loadErrorInfo:LoadErrorHandlingPolicy.LoadErrorInfo)=
        if(terminalUrl(loadErrorInfo)) null else super.getFallbackSelectionFor(fallbackOptions,loadErrorInfo)
}

/** How far short of a sentence's stop the playhead may be when its stop message runs; a seek since then moves it further. */
private const val STOP_SLACK_MS=100L

internal enum class CueMode { ONCE, LOOP, CARD }
/** A sentence heard on its own; [stop] is where its speech ends, at or before [Line.end] (see [CueStop]). */
internal data class CuePlayback(val line:Line,val mode:CueMode,val stop:Long=line.end)

class Playback:MediaSessionService() {
    private lateinit var session:MediaSession
    lateinit var engine:ExoPlayer; private set
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val dao by lazy { StudyDb.get(this).dao() }
    private val checkpointGate=Mutex()
    private var checkpointFailed=false
    val source:Video? get()=activeSource.value
    internal var cuePlayback by mutableStateOf<CuePlayback?>(null); private set
    val segment get()=cuePlayback?.line
    var studied by mutableStateOf<Line?>(null); private set
    internal val cardSample get()=cuePlayback?.takeIf { it.mode==CueMode.CARD }?.line
    /**
     * The loaded media is only a saved card's sentence, heard from Vocabulary, Review or Quiz. It is
     * not a lesson session: its position is not the learner's place in the lesson, so it is neither
     * saved as one nor offered to resume. It stays true after the sentence ends, until the media
     * plays on outside a card's sentence or a lesson replaces it.
     */
    var sample by mutableStateOf(false); private set
    private var historyResume:Pair<String,Long>?=null
    companion object { val running=MutableStateFlow<Playback?>(null); val activeSource=MutableStateFlow<Video?>(null) }
    // Strings the service and its session look up follow the app language, like the in-app player.
    override fun attachBaseContext(base:Context)=super.attachBaseContext(base.withAppLanguage())
    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        // Media3 builds its default notification provider from the application context, which keeps the
        // device language, so the notification's Play and Pause actions need a provider of their own.
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(applicationContext.withAppLanguage()).build())
        engine=ExoPlayer.Builder(this).setAudioAttributes(AudioAttributes.DEFAULT,true).setHandleAudioBecomingNoisy(true).build()
        engine.setWakeMode(C.WAKE_MODE_LOCAL)
        engine.addListener(object:Player.Listener {
            override fun onPlayerError(error:PlaybackException) {
                val http=generateSequence<Throwable>(error){it.cause}
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()?.responseCode
                android.util.Log.i("OLT-Player","error code=${error.errorCode} http=${http ?: 0}")
            }
            override fun onPlaybackStateChanged(state:Int) {
                if(state==Player.STATE_ENDED && engine.playWhenReady && segment!=null) finishSegment()
            }
            override fun onPositionDiscontinuity(old:Player.PositionInfo,new:Player.PositionInfo,reason:Int) {
                if(reason==Player.DISCONTINUITY_REASON_SEEK) {
                    historyResume=null
                    // Past the stop is the next sentence's speech, even while this caption is still up.
                    val cue=cuePlayback
                    if(cue==null || new.positionMs !in cue.line.start until cue.stop) {
                        continuous()
                        // A seek out of a card's sentence that keeps playing never pauses, so the
                        // lesson takes over here rather than on the next start of playback.
                        if(engine.isPlaying) leaveSample()
                    }
                }
            }
            override fun onEvents(player:Player,events:Player.Events) {
                val (id,position)=historyResume ?:return
                if(player.currentMediaItem?.mediaId!=id) { historyResume=null; return }
                val timeline=player.currentTimeline
                if(timeline.isEmpty)return
                val window=timeline.getWindow(player.currentMediaItemIndex,Timeline.Window())
                if(window.isPlaceholder || window.durationMs<=0) {
                    if(player.isPlaying)historyResume=null
                    return
                }
                // A persisted EOF is not a resumable position. Do this once, only when the
                // new finite timeline confirms EOF, and leave the user's play/pause state alone.
                historyResume=null
                if(window.isSeekable && !window.isDynamic && !window.isLive && position>=window.durationMs)
                    player.seekTo(0)
            }
            override fun onIsPlayingChanged(isPlaying:Boolean) {
                if(isPlaying) {
                    val groups=engine.currentTracks.groups
                    android.util.Log.i("OLT-Player","playing audio=${groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}} video=${groups.any{it.type==C.TRACK_TYPE_VIDEO && it.isSelected}}")
                }
                if(isPlaying && segment==null) { studied=null; leaveSample() }
            }
        })
        val intent=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
        session=MediaSession.Builder(this,engine).setSessionActivity(intent).build()
        running.value=this
        // The stop message ends a sentence on time; this check is the fallback for a stop the
        // message cannot see, such as a sentence chosen while the playhead is already past its stop.
        scope.launch {
            while(isActive) {
                delay(50)
                val pos=engine.currentPosition
                cuePlayback?.let { if(engine.isPlaying && pos>=it.stop) finishSegment() }
            }
        }
        // A queued Room write must never suspend the playback boundary checks.
        scope.launch {
            while(isActive) {
                delay(750)
                checkpoint()
            }
        }
    }
    // A reopen saves its new position before replacing the engine's previous media.
    // Wait for earlier writes and skip periodic writes until that transition is complete.
    internal suspend fun <T> withCheckpointBarrier(block:suspend ()->T):T =
        checkpointGate.withLock {
            opens++
            opening=true
            try { block() } finally { opening=false }
        }
    // Lesson opens (and reopens) that ran or run under the barrier; each records its own visit or rolls it back.
    private var opens=0L
    private var opening=false

    private suspend fun checkpoint() {
        if(!checkpointGate.tryLock())return
        try {
            val id=source?.id ?: return
            // A card's sentence is not where the learner stopped in the lesson.
            if(sample) return
            dao.position(id,engine.currentPosition.coerceAtLeast(0))
            checkpointFailed=false
        } catch(e:SQLiteException) {
            // A rejected history write must not stop playback or the cue timer.
            // The next checkpoint uses the then-current source and position.
            if(!checkpointFailed) android.util.Log.w("OLT-Player","history checkpoint rejected: ${e.javaClass.simpleName}")
            checkpointFailed=true
        } finally { checkpointGate.unlock() }
    }
    /**
     * The card's media now plays on as the lesson, from system controls or a seek out of the sentence.
     * From here it is a lesson session, so it gets the visit a lesson open records, and with it a stop
     * Today can offer, once earlier writes are done and only if the same media still plays.
     */
    private fun leaveSample() {
        if(!sample) return
        sample=false
        // A lesson open under way records the visit itself, or rejects it with the open.
        if(opening) return
        val video=source ?: return
        val item=engine.currentMediaItem
        val seen=opens
        scope.launch {
            checkpointGate.withLock {
                if(sample || opens!=seen || source?.id!=video.id || engine.currentMediaItem!==item) return@withLock
                try { dao.visit(Lesson(video.id,video.title,engine.currentPosition.coerceAtLeast(0),System.currentTimeMillis())) }
                catch(e:SQLiteException) { android.util.Log.w("OLT-Player","lesson visit rejected: ${e.javaClass.simpleName}") }
            }
        }
    }
    internal fun canReplayCompleted(id:String):Boolean=engine.run {
        playbackState==Player.STATE_ENDED && currentMediaItem?.mediaId==id &&
            duration>0 && isCurrentMediaItemSeekable && !isCurrentMediaItemLive && !isCurrentMediaItemDynamic
    }

    @OptIn(UnstableApi::class)
    internal fun open(video:Video,position:Long,resumeFromHistory:Boolean=false,cue:CuePlayback?=null,
        sample:Boolean=cue?.mode==CueMode.CARD) {
        val factory=DefaultMediaSourceFactory(this).setLoadErrorHandlingPolicy(SourceLoadPolicy())
        fun item(uri:String)=MediaItem.Builder().setUri(uri).setMediaId(video.id).setMediaMetadata(MediaMetadata.Builder().setTitle(video.title).build()).build()
        val base=factory.createMediaSource(item(video.video ?: requireNotNull(video.audio)))
        val src=if(video.split) MergingMediaSource(base,factory.createMediaSource(item(requireNotNull(video.audio)))) else base
        activeSource.value=video; continuous(); this.sample=sample
        historyResume=null
        engine.setMediaSource(src,position.coerceAtLeast(0))
        if(resumeFromHistory && position>0)historyResume=video.id to position
        if(cue!=null) configureSegment(cue)
        engine.prepare(); engine.play()
    }
    private fun finishSegment() {
        val active=cuePlayback ?:return
        if(active.mode==CueMode.LOOP){ engine.seekTo(active.line.start);engine.play() }
        else { engine.pause();setCue(null);studied=active.line }
    }
    private fun configureSegment(cue:CuePlayback) {
        studied=cue.line; setCue(cue)
    }
    @OptIn(UnstableApi::class) private var stopMessage:PlayerMessage?=null
    /**
     * Every change of [cuePlayback] goes through here, so the stop message always matches it. The
     * message is delivered by the playback thread when the audio reaches [CuePlayback.stop], within
     * about 10 ms, where polling the position from the main thread overshot by up to a frame of UI
     * work plus the poll interval. It stays armed, so a loop meets it again on every pass.
     */
    @OptIn(UnstableApi::class)
    private fun setCue(cue:CuePlayback?) {
        val armed=cuePlayback
        cuePlayback=cue
        if(cue!=null && armed!=null && cue.stop==armed.stop && cue.line.start==armed.line.start && stopMessage?.isCanceled==false) return
        stopMessage?.cancel(); stopMessage=null
        if(cue==null) return
        val stop=cue.stop
        stopMessage=engine.createMessage { _,_ ->
            // A seek on the main thread may have moved the playhead since the message left.
            if(cuePlayback?.stop==stop && engine.currentPosition>=stop-STOP_SLACK_MS) finishSegment()
        }.setPosition(engine.currentMediaItemIndex,stop).setLooper(mainLooper).setDeleteAfterDelivery(false).send()
    }
    internal fun listenCue(cue:CuePlayback) {
        configureSegment(cue)
        if(cue.mode==CueMode.CARD) sample=true else leaveSample()
        engine.seekTo(cue.line.start); engine.play()
    }
    fun listen(cue:Line,repeat:Boolean) = listenCue(cueOf(cue,if(repeat) CueMode.LOOP else CueMode.ONCE))
    /** [line] of the open lesson heard on its own, stopping where its speech ends rather than where its caption does. */
    private fun cueOf(line:Line,mode:CueMode)=CuePlayback(line,mode,CueStop.of(source?.en?.lines.orEmpty(),line))
    fun continuous() { setCue(null);studied=null }
    /** Points the sentence being studied at [lines], the same cues with new word timing. */
    fun retime(lines:List<Line>) {
        cuePlayback?.let { c -> lines.sameCue(c.line)?.let { setCue(c.copy(line=it)) } }
        studied?.let { s -> lines.sameCue(s)?.let { studied=it } }
    }
    // Turning the loop off lets the current sentence finish once instead of jumping away.
    internal fun stopLoop() {
        val active=cuePlayback ?:return
        if(active.mode==CueMode.LOOP) setCue(active.copy(mode=CueMode.ONCE))
    }
    // Leaving continuous playback pauses at the end of the sentence that is playing.
    internal fun stopAfter(line:Line) {
        if(cuePlayback==null) configureSegment(cueOf(line,CueMode.ONCE))
    }
    override fun onGetSession(controllerInfo:MediaSession.ControllerInfo)=session
    /** The platform session system controls and the notification read, for checking what they are told. */
    @get:OptIn(UnstableApi::class)
    internal val platformToken get()=session.platformToken
    override fun onDestroy() { running.value=null; activeSource.value=null; scope.cancel(); session.release(); engine.release(); super.onDestroy() }
}
