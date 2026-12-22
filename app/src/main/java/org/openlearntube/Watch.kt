package org.openlearntube

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.openlearntube.ui.AppIcons

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Actions(content:@Composable ()->Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),) { content() }
}

/**
 * The running transfer. It stays in the page frame, outside every destination, so the
 * learner can cancel it from any page (PRD F5, ACCEPTANCE G4).
 */
@Composable internal fun DownloadProgress(download:ActiveDownload,onCancel:()->Unit) {
    val progress=download.progress
    val label=if(download.kind=="audio") "âm thanh" else "video có tiếng"
    val scheme=MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(vertical=4.dp),shape=MaterialTheme.shapes.medium,color=scheme.surfaceContainerHigh) {
        Column(Modifier.padding(start=12.dp,end=4.dp,top=4.dp,bottom=10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                TextIcon(AppIcons.Download,20.dp,tint=scheme.primary)
                Column(Modifier.weight(1f).padding(vertical=6.dp)) {
                    Text("Gói đang tải: ${download.title} · $label",style=MaterialTheme.typography.titleSmall,
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(
                        if(progress.finalizing) "Đang hoàn tất gói đã tải…"
                        else "Đang tải: ${byteSize(progress.bytes)}" + (progress.total?.let {" / ${byteSize(it)}"} ?: ""),
                        style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant,
                    )
                }
                if(!progress.finalizing) StudyButton("Hủy tải",null,Emphasis.Text,onClick=onCancel)
            }
            val total=progress.total?.takeIf { it>0 }
            val bar=Modifier.fillMaxWidth().padding(end=8.dp)
            if(total!=null && !progress.finalizing) LinearProgressIndicator(progress={ (progress.bytes.toFloat()/total).coerceIn(0f,1f) },bar)
            else LinearProgressIndicator(bar)
        }
    }
}
private fun Player.bufferingMediaId():String? =
    currentMediaItem?.mediaId?.takeIf {
        playbackState==Player.STATE_BUFFERING && playWhenReady &&
            playbackSuppressionReason==Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
            playerError==null
    }

/**
 * How often the spoken word is sampled while the player runs: about one frame, so the highlight
 * moves within a frame of the word starting. A paused player is sampled at [SPOKEN_IDLE_MS].
 * A delay rather than a frame callback, so a playing player never keeps Compose from going idle.
 */
private const val SPOKEN_SAMPLE_MS=16L
private const val SPOKEN_IDLE_MS=100L

internal data class TranscriptSample(val active:Line?,val around:Pair<Line?,Line?>,val shown:Line?)

// Read the service-owned player on the Android main looper, not the composition's effect dispatcher.
// One position feeds both values, so every player read in the sampling loop stays on that looper.
internal suspend fun Player.sampleTranscript(lines:List<Line>):TranscriptSample =
    withContext(Dispatchers.Main.immediate) {
        val time=currentPosition
        TranscriptSample(Transcript.active(lines,time),Transcript.around(lines,time),Transcript.shown(lines,time))
    }

@Composable fun Watch(m:Desk) {
    val service by Playback.running.collectAsState()
    val pl=service?.engine
    val v=m.video
    if(pl==null || v==null) {Text("Chưa có video đang mở.");return}
    val ctx=LocalContext.current.applicationContext
    var error by remember(pl){mutableStateOf<PlaybackException?>(pl.playerError)}
    var waitingMediaId by remember(pl){mutableStateOf(pl.bufferingMediaId())}
    var speed by remember(pl){mutableFloatStateOf(pl.playbackParameters.speed)}
    DisposableEffect(pl){
        val listener=object:Player.Listener {
            override fun onEvents(player:Player,events:Player.Events) {
                error=player.playerError
                waitingMediaId=player.bufferingMediaId()
                speed=player.playbackParameters.speed
            }
        }
        pl.addListener(listener)
        error=pl.playerError
        waitingMediaId=pl.bufferingMediaId()
        speed=pl.playbackParameters.speed
        onDispose {pl.removeListener(listener)}
    }
    val shownError=error
    val problem=remember(v,shownError){shownError?.let{playerProblem(ctx,v,it)}}
    var requestedCaptions by remember(v,m.learning) { mutableStateOf(false) }
    LaunchedEffect(v,m.learning) {
        if(m.learning) {
            m.prepareCaptions(v)
            requestedCaptions=true
        }
    }
    val lines=v.en?.lines.orEmpty()
    val enFailure=when {
        "en" in v.rateLimitedCaptions -> "Nguồn đang giới hạn tải lời EN (HTTP 429). Bạn vẫn có thể xem và đánh dấu bài."
        "en" in v.unloadedCaptions -> "Chưa tải được lời EN. Bạn vẫn có thể xem và đánh dấu bài."
        else -> null
    }
    val trackedLines=if(m.learning) lines else emptyList()
    var current by remember(pl,trackedLines) { mutableStateOf(Transcript.active(trackedLines,pl.currentPosition)) }
    // Neighbours of the playhead when no sentence covers it. Equal pairs do not recompose.
    var around by remember(pl,trackedLines) { mutableStateOf(Transcript.around(trackedLines,pl.currentPosition)) }
    // The card keeps the closing sentence once the playhead passes it; the transcript only marks what is playing.
    var shown by remember(pl,trackedLines) { mutableStateOf(Transcript.shown(trackedLines,pl.currentPosition)) }
    LaunchedEffect(pl,trackedLines) {
        if(trackedLines.isEmpty())return@LaunchedEffect
        while(true) {
            val sample=pl.sampleTranscript(trackedLines)
            current=sample.active
            around=sample.around
            shown=sample.shown
            delay(100)
        }
    }
    // The word being said in the sentence the learner hears: the one chosen for a replay or a loop,
    // which can outlast the start of the next one, or else the one under the playhead. It changes
    // several times a second, so only the chip and the transcript row that show it read it, through
    // lambdas, and nothing else recomposes. spokenWord stays quiet outside the sentence's own time.
    val heard=Transcript.marked(service?.studied,current)
    var spoken by remember(heard) { mutableIntStateOf(-1) }
    LaunchedEffect(pl,heard) {
        val line=heard
        if(line==null || line.words.isEmpty())return@LaunchedEffect
        while(true) {
            val playing=withContext(Dispatchers.Main.immediate) {
                spoken=spokenWord(line,pl.currentPosition)
                pl.isPlaying
            }
            delay(if(playing) SPOKEN_SAMPLE_MS else SPOKEN_IDLE_MS)
        }
    }
    val s=m.selection
    val view=LocalView.current
    val screenReader=touchExplorationEnabled()
    // Return input focus to the word chip that opened the lookup once it closes.
    val returnFocus=remember { FocusRequester() }
    var returnTo by remember { mutableStateOf<Selection?>(null) }
    var openLookup by remember { mutableStateOf<Selection?>(null) }
    LaunchedEffect(s) {
        // Keep the selection the lookup opened with: widening or narrowing the phrase moves its
        // first index off the chip that the learner tapped.
        if(s!=null) { if(openLookup==null) openLookup=s; return@LaunchedEffect }
        val closed=openLookup ?: return@LaunchedEffect
        openLookup=null
        // Word timing may have arrived while the lookup was open; the chip belongs to the new cue.
        returnTo=closed.copy(cue=lines.sameCue(closed.cue) ?: closed.cue)
        withFrameNanos {}
        // The chip is gone when playback has already moved to another cue.
        try { returnFocus.requestFocus() } catch(_:IllegalStateException) {}
    }
    val closeLookup={
        m.closeLookup()
        view.announce(LOOKUP_CLOSED)
    }
    // Buttons only take input focus outside touch mode. TalkBack explores by touch,
    // so let the returning chip take it there too for TalkBack to follow.
    val returning={ target:Boolean ->
        if(target) Modifier.focusProperties { if(screenReader) canFocus=true }.focusRequester(returnFocus) else Modifier
    }
    val studying=m.learning && v.pendingCaptions.isEmpty() && lines.isNotEmpty()
    val showTranscript=m.learning && !m.hidden && lines.isNotEmpty()
    val cue=Transcript.card(service?.studied,shown)
    val index=cue?.let(lines::indexOf) ?: -1
    // Between captions or after the last one, step relative to the playhead instead of the first line.
    val previous=if(index>=0) lines.getOrNull(index-1) else around.first
    val next=if(index>=0) lines.getOrNull(index+1) else around.second
    val looping=service?.cuePlayback?.mode==CueMode.LOOP
    val continuous=service?.cuePlayback==null && service?.studied==null
    // Continuous play stops at the end of the sentence playing or, in a gap, the next one. The closing
    // sentence kept on the card past its end is for lookup only: stopping there would pause the outro.
    val stopAt=service?.studied ?: current ?: around.second
    val offersPause=rememberOffersPause(pl)
    val canPlay=rememberCanTogglePlay(m,pl)
    val actions=StudyActions(
        cue=cue,
        previous=previous,
        next=next,
        looping=looping,
        continuous=continuous,
        stopAt=stopAt,
        speed=speed,
        listen={ cue?.let { service?.listen(it,false) } },
        loop={ on -> cue?.let { if(on) service?.listen(it,true) else service?.stopLoop() } },
        go={ target ->
            // Moving keeps the mode: a loop loops the new sentence and continuous play keeps going.
            when {
                looping -> service?.listen(target,true)
                continuous -> { pl.seekTo(target.start);pl.play() }
                else -> service?.listen(target,false)
            }
        },
        // PlaybackModes disables the switch when no sentence is left to finish.
        setContinuous={ on -> if(on) { service?.continuous();pl.play() } else stopAt?.let { service?.stopAfter(it) } },
        setSpeed={ pl.setPlaybackSpeed(it) },
        playing=offersPause,
        togglePlay={ m.togglePlay(pl) },
        canPlay=canPlay,
    )
    // Caption taps always play one guarded sentence; continuous playback is explicit.
    val choose:(Line)->Unit={ line -> service?.listen(line,false) }
    // Another lesson starts at its first line, also after leaving Watch and coming back.
    val listState=rememberLessonListState(v.id)
    LessonWithLookup(m,s,closeLookup) { width,height ->
        val expanded=studying && width>=840.dp
        val compact=compactStudyControls(height,expanded)
        val waiting=waitingMediaId==v.id
        val card=@Composable {
            StudyCard(m,v,cue,lines,showBadge=m.hidden,large=expanded,returnTo=returnTo,returning=returning,
                spoken={ if(cue!=null && cue==heard) spoken else -1 })
            if(compact) PlaybackModes(actions,inline=true)
        }
        // Right under the player, never in the transcript's header: that scrolls away with the
        // playing sentence, and a failed player would only show a black frame and a dimmed Play.
        val playerNotice=@Composable {
            if(problem!=null) Column(Modifier.fillMaxWidth().padding(horizontal=SIDE,vertical=6.dp)
                .testTag("player-problem").semantics { liveRegion=LiveRegionMode.Polite },
                verticalArrangement=Arrangement.spacedBy(6.dp)) {
                if(problem.refreshesOnItsOwn && m.refreshingLink) InlineBanner(REFRESHING_LINK,AppIcons.Autorenew)
                else {
                    InlineBanner(problem.message,error=true)
                    if(!m.refreshDenied(pl.currentMediaItem)) Actions {
                        if(problem.canRetry) StudyButton("Thử phát lại",AppIcons.Replay,Emphasis.Tonal,!m.busy) {
                            // Retry only the current MediaSource at its retained position.
                            if(!m.busy && shownError!=null && pl.playerError===shownError && service?.source===v &&
                                !m.refreshDenied(pl.currentMediaItem)) {
                                pl.prepare();pl.play()
                            }
                        }
                        // A denied link: retrying asks the source for a fresh one, as the automatic attempts did.
                        if(problem.refreshesOnItsOwn && shownError!=null) StudyButton("Thử lại",AppIcons.Replay,Emphasis.Tonal,!m.busy) {
                            m.retryDeniedLink(v,shownError)
                        }
                        else if(problem.canRefreshLink && shownError!=null) StudyButton("Lấy liên kết phát mới",AppIcons.Autorenew,Emphasis.Outlined,!m.busy) {
                            m.refreshFailedLink(v,shownError)
                        }
                    }
                }
            }
        }
        val notices=@Composable {
            if(m.learning) {
                if("en" in v.savedCaptions) InlineBanner("Lời EN đã lưu trên máy (nguồn giới hạn HTTP 429).",AppIcons.WifiOff)
                if("vi" in v.savedCaptions) InlineBanner("Lời VI đã lưu trên máy (nguồn giới hạn HTTP 429).",AppIcons.WifiOff)
                if("vi" in v.unloadedCaptions && "vi" !in v.savedCaptions &&
                    ("en" !in v.rateLimitedCaptions || "en" in v.savedCaptions)) {
                    InlineBanner(if("vi" in v.rateLimitedCaptions) "Nguồn đang giới hạn tải lời VI (HTTP 429)." else "Chưa tải được lời VI.",
                        AppIcons.WarningAmber)
                }
                if(v.pendingCaptions.isNotEmpty()) {
                    if(!requestedCaptions || m.captionLoading) Text("Đang tải phụ đề " + v.pendingCaptions.joinToString(" và ") {
                        if(it.language=="vi") "tiếng Việt" else "tiếng Anh"
                    } + "…",Modifier.semantics { liveRegion=LiveRegionMode.Polite })
                    else Action("Thử tải lại phụ đề"){ m.prepareCaptions(v) }
                }
                else if(lines.isEmpty()) InlineBanner(
                    enFailure ?: "Video không có lời EN khả dụng. Bạn vẫn có thể xem và tìm lại trong lịch sử.",
                    AppIcons.WarningAmber,
                )
                if(v.unloadedCaptions.any { it !in v.savedCaptions })
                    Text("Mở lại video sau để thử tải lại phụ đề.",style=MaterialTheme.typography.bodySmall)
                if(v.pendingCaptions.isEmpty()) HeardCaptions(m,v,lines)
            } else {
                // The app bar names the channel; following it is a watching action, kept out of study.
                VideoChannel(m,v)
                Text("Bật Học từng câu trên thanh trên cùng để nghe lại, chạm từ để tra và lưu vào sổ từ.",
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(v.pendingCaptions.any { it.language=="en" }) {
                    Action(if(m.captionLoading) "Đang nạp lời bài học…" else "Nạp lời để tải bài",!m.captionLoading){m.prepareCaptions(v)}
                } else if(lines.isEmpty() && enFailure!=null) Text(enFailure)
                // Watching only: the pack offer sits right under the video. While studying it is
                // in the app bar so it never waits below the transcript.
                PackChoices(m,v,pl)
            }
        }
        val header=@Composable { withCard:Boolean ->
            Column(Modifier.padding(horizontal=SIDE,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                notices()
                if(withCard) card()
                if(showTranscript) TranscriptHeader(v.en?.auto==true,device=v.en?.model!=null,gemini=geminiCaptions(v.en?.model),
                    translated=geminiCaptions(v.vi?.model))
            }
        }
        val transcript=@Composable { modifier:Modifier,withCard:Boolean,follow:Boolean ->
            val marked=Transcript.marked(service?.studied,current)
            TranscriptList(listState,lines,marked,showTranscript,follow,screenReader,choose,modifier,
                spoken={ if(marked!=null && marked==heard) spoken else -1 }) {
                header(withCard)
            }
        }
        val pinnedCard=@Composable { modifier:Modifier,scroll:ScrollState ->
            Column(modifier.verticalScroll(scroll).padding(horizontal=SIDE,vertical=6.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) { card() }
        }
        // Every layout keeps the player as the first child of the same start column, so the Study
        // switch and the two-pane switch only resize it. Composing it anywhere else re-attaches its
        // SurfaceView, and a paused or finished player has no new frame to draw there: the picture
        // stays black until playback resumes.
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.weight(if(expanded) .58f else 1f).fillMaxHeight()) {
                // One unconditional call: a call inside an if or a when branch is its own group.
                // A short wide window, such as a small tablet on its side, gives the sentence card the room.
                val share=when { expanded && height>=TALL_WIDE_LESSON -> .5f; studying -> STUDY_PLAYER_SHARE; else -> WATCH_PLAYER_SHARE }
                PlayerFrame(pl,v,problem!=null,waiting,if(expanded) width*.58f else width,height*share,studying)
                playerNotice()
                when {
                    // Enjoy's wide layout: the video, the sentence and its controls on the start
                    // side, the transcript beside them.
                    expanded -> {
                        pinnedCard(Modifier.weight(1f),rememberScrollState())
                        StudyControls(actions,compact)
                    }
                    studying -> {
                        // What is left under the player and above the footer decides the layout: a
                        // tall window keeps the sentence card in place, so the transcript scrolls alone
                        // and can follow playback. When pinning would squeeze the transcript, the card
                        // scrolls with it instead.
                        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                            // Body text scale: Android scales large sp values less than body text.
                            val text=with(LocalDensity.current) { 16.sp.toDp() }/16.dp
                            // A pinned card that has to scroll inside itself hides what is below its
                            // fold, such as the playback modes with large text. Once the card overflows,
                            // it scrolls with the transcript for the rest of this lesson and window, so
                            // the layout does not switch back and forth between sentences.
                            val cardScroll=rememberScrollState()
                            var overflowed by remember(v.id,maxHeight,text) { mutableStateOf(false) }
                            LaunchedEffect(cardScroll.maxValue) { if(cardScroll.maxValue>0) overflowed=true }
                            val cardMax=pinnedCardMax(height,maxHeight,MIN_TRANSCRIPT_SPACE*text,MIN_PINNED_CARD*text)
                                ?.takeUnless { overflowed }
                            Column(Modifier.fillMaxSize()) {
                                if(cardMax!=null) pinnedCard(Modifier.heightIn(max=cardMax),cardScroll)
                                transcript(Modifier.fillMaxWidth().weight(1f),cardMax==null,cardMax!=null)
                            }
                        }
                        StudyControls(actions,compact)
                    }
                    else -> transcript(Modifier.fillMaxWidth().weight(1f),false,false)
                }
            }
            if(expanded) {
                VerticalDivider()
                transcript(Modifier.weight(.42f).fillMaxHeight(),false,true)
            }
        }
    }
}

/** Below this lesson height the sentence card scrolls with the transcript instead of staying in place. */
internal val PIN_CARD_HEIGHT=600.dp
/** The transcript keeps at least this much room beside a pinned card, scaled with the body text. */
internal val MIN_TRANSCRIPT_SPACE=160.dp
/** A pinned card shorter than this, scaled with the body text, scrolls with the transcript instead. */
internal val MIN_PINNED_CARD=120.dp

/**
 * The most a pinned sentence card may take of [space], the room under the player and above the
 * footer, or null when the card should scroll with the transcript. Pinning never leaves the
 * transcript less than [minTranscript], so a tall player (an audio-only pack with its label, or a
 * wide video) cannot squeeze the list to nothing.
 */
internal fun pinnedCardMax(lesson:Dp,space:Dp,minTranscript:Dp,minCard:Dp):Dp? {
    if(lesson<PIN_CARD_HEIGHT) return null
    val card=minOf(lesson*.4f,space-minTranscript)
    return card.takeIf { it>=minCard }
}
/** The most of the lesson height the video takes while watching, leaving room for the notices below. */
internal const val WATCH_PLAYER_SHARE=.6f
/** The video's share of the lesson height while studying; a portrait tablet still fits 16:9 across its width. */
internal const val STUDY_PLAYER_SHARE=.4f
/** A two-pane lesson at least this tall can give the video half of its height. */
internal val TALL_WIDE_LESSON=700.dp
private val SIDE=12.dp
