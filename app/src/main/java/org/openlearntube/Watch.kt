package org.openlearntube

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.openlearntube.ui.AppIcons
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Actions(content:@Composable ()->Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),) { content() }
}
/** Byte sizes with the Vietnamese decimal comma: whole KiB below one MiB, MiB with one decimal above. */
internal fun sizeLabel(bytes:Long,roundUp:Boolean=false):String =
    if(bytes<1024L*1024) "${(if(roundUp) bytes+1023 else bytes)/1024} KiB"
    else String.format(Locale.forLanguageTag("vi"),"%.1f MiB",bytes/1048576.0)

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
                Icon(AppIcons.Download,null,Modifier.size(20.dp),tint=scheme.primary)
                Column(Modifier.weight(1f).padding(vertical=6.dp)) {
                    Text("Gói đang tải: ${download.title} · $label",style=MaterialTheme.typography.titleSmall,
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(
                        if(progress.finalizing) "Đang hoàn tất gói đã tải…"
                        else "Đang tải: ${sizeLabel(progress.bytes)}" + (progress.total?.let {" / ${sizeLabel(it)}"} ?: ""),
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
    LaunchedEffect(v,m.learning) { if(m.learning) m.prepareCaptions(v) }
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
        returnTo=closed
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
    val cue=service?.studied ?: shown
    val index=cue?.let(lines::indexOf) ?: -1
    // Between captions or after the last one, step relative to the playhead instead of the first line.
    val previous=if(index>=0) lines.getOrNull(index-1) else around.first
    val next=if(index>=0) lines.getOrNull(index+1) else around.second
    val looping=service?.cuePlayback?.mode==CueMode.LOOP
    val continuous=service?.cuePlayback==null && service?.studied==null
    // Continuous play stops at the end of the sentence playing or, in a gap, the next one. The closing
    // sentence kept on the card past its end is for lookup only: stopping there would pause the outro.
    val stopAt=service?.studied ?: current ?: around.second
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
    )
    LessonWithLookup(m,s,closeLookup) { width,height ->
        val expanded=studying && width>=840.dp
        val compact=compactStudyControls(height,expanded)
        val player=@Composable { playerWidth:Dp ->
            // Reserve space for learning controls in landscape and short split-screen windows.
            val playerHeight=minOf(220.dp,playerWidth * (9f/16f),height * .45f)
            AndroidView(factory={c-> PlayerView(c.inAppLanguage()).apply { player=pl; contentDescription="Trình phát video" }},update={it.player=pl;it.useController=problem==null},onRelease={it.player=null},modifier=Modifier.fillMaxWidth().height(playerHeight))
            // Keep buffering feedback next to the player even deep in the transcript.
            if(problem==null && waitingMediaId==v.id) {
                Text("Đang đệm video…",Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp)
                    .testTag("playback-buffering-status")
                    .semantics { liveRegion=LiveRegionMode.Polite })
            }
        }
        val card=@Composable {
            StudyCard(m,v,cue,lines,showBadge=m.hidden,large=expanded,returnTo=returnTo,returning=returning)
            if(compact) PlaybackModes(actions,inline=true)
        }
        val lesson=@Composable { modifier:Modifier,withCard:Boolean ->
            LazyColumn(modifier,contentPadding=PaddingValues(vertical=12.dp)) {
                item {
                    Column(Modifier.padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        if(!m.learning) LessonIdentity(m,v)
                        if(problem!=null) {
                            InlineBanner(problem.message,error=true)
                            if(!m.refreshDenied(pl.currentMediaItem)) Actions {
                                if(problem.canRetry) StudyButton("Thử phát lại",AppIcons.Replay,Emphasis.Tonal,!m.busy) {
                                    // Retry only the current MediaSource at its retained position.
                                    if(!m.busy && shownError!=null && pl.playerError===shownError && service?.source===v &&
                                        !m.refreshDenied(pl.currentMediaItem)) {
                                        pl.prepare();pl.play()
                                    }
                                }
                                if(problem.canRefreshLink && shownError!=null) StudyButton("Lấy liên kết phát mới",AppIcons.Autorenew,Emphasis.Outlined,!m.busy) {
                                    m.refreshFailedLink(v,shownError)
                                }
                            }
                        }
                        if(m.learning) {
                            if("en" in v.savedCaptions) InlineBanner("Lời EN đã lưu trên máy (nguồn giới hạn HTTP 429).",AppIcons.WifiOff)
                            if("vi" in v.savedCaptions) InlineBanner("Lời VI đã lưu trên máy (nguồn giới hạn HTTP 429).",AppIcons.WifiOff)
                            if("vi" in v.unloadedCaptions && "vi" !in v.savedCaptions &&
                                ("en" !in v.rateLimitedCaptions || "en" in v.savedCaptions)) {
                                InlineBanner(if("vi" in v.rateLimitedCaptions) "Nguồn đang giới hạn tải lời VI (HTTP 429)." else "Chưa tải được lời VI.",
                                    AppIcons.WarningAmber)
                            }
                            if(v.pendingCaptions.isNotEmpty()) Text("Đang nạp lời bài học…")
                            else if(lines.isEmpty()) InlineBanner(
                                enFailure ?: "Video không có lời EN khả dụng. Bạn vẫn có thể xem và tìm lại trong lịch sử.",
                                AppIcons.WarningAmber,
                            )
                        }
                        Actions {
                            StudyButton(if(m.learning)"Tắt chế độ Học" else "Bật chế độ Học",AppIcons.MenuBook,
                                if(m.learning) Emphasis.Outlined else Emphasis.Tonal) {
                                m.toggleLearning()
                                // A card's sentence owns its cue end independently of the study display mode.
                                if(service?.cardSample==null) service?.continuous()
                            }
                        }
                        if(!m.learning) Text("Học từng câu: nghe lại, chạm từ để tra và lưu vào sổ từ.",
                            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(withCard) card()
                        if(!m.learning) {
                            if(v.pendingCaptions.any { it.language=="en" }) {
                                Action(if(m.captionLoading) "Đang nạp lời bài học…" else "Nạp lời để tải bài",!m.captionLoading){m.prepareCaptions(v)}
                            } else if(lines.isEmpty() && enFailure!=null) Text(enFailure)
                        }
                        if(showTranscript) TranscriptHeader(v.en?.auto==true)
                        else {
                            if(m.learning) LessonIdentity(m,v)
                            LessonDownloads(m,v,pl)
                        }
                    }
                }
                if(showTranscript) itemsIndexed(lines) { i,line ->
                    // PRD F2: a caption tap seeks, then the learner picks once or loop. With touch
                    // exploration, continuous play would move the cue and word chips on before a
                    // screen reader user reaches them, so the caption plays once and stops.
                    val choose={
                        if(screenReader) service?.listen(line,false)
                        else { service?.continuous();pl.seekTo(line.start);pl.play() }
                        Unit
                    }
                    TranscriptRow(line,i+1,line==current,if(screenReader) "Nghe câu này một lần" else "Phát từ câu này",choose)
                }
                if(showTranscript) item {
                    // Hiding lyrics also collapses a long transcript without changing the cue or loop.
                    Column(Modifier.padding(horizontal=16.dp).padding(top=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        LessonIdentity(m,v)
                        LessonDownloads(m,v,pl)
                    }
                }
            }
        }
        if(expanded) Row(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.weight(.58f).fillMaxHeight()) {
                player(width*.58f)
                lesson(Modifier.weight(1f),false)
            }
            VerticalDivider()
            Column(Modifier.weight(.42f).fillMaxHeight()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) { card() }
                StudyControls(actions,compact)
            }
        } else {
            player(width)
            lesson(Modifier.weight(1f),studying)
            if(studying) StudyControls(actions,compact)
        }
    }
}

@Composable private fun LessonIdentity(m:Desk,v:Video) {
    Text(v.title,Modifier.padding(top=4.dp).semantics { heading() },style=MaterialTheme.typography.titleLarge)
    VideoChannel(m,v)
    val marks by remember(m) {m.dao.bookmarks()}.collectAsState(emptyList())
    val marked=marks.any{it.id==v.id}
    StudyButton(if(marked)"Bỏ đánh dấu bài" else "Đánh dấu bài",if(marked) AppIcons.Bookmark else AppIcons.BookmarkBorder,Emphasis.Outlined) {
        m.work {if(marked)m.dao.unmark(v.id) else m.dao.bookmark(Bookmark(v.id,v.title))}
    }
}

@Composable private fun LessonDownloads(m:Desk,v:Video,pl:Player) {
    val inPack=(v.video ?: v.audio)?.startsWith("file:")==true
    val savedEn="en" in v.savedCaptions
    // A running transfer is shown, with its cancel button, in the page frame instead.
    val offer=m.activeDownload==null && !v.en?.lines.isNullOrEmpty() && !savedEn && !inPack
    if(!inPack && !savedEn && !offer) return
    val scheme=MaterialTheme.colorScheme
    SectionCard(padding=0.dp) {
        Column(Modifier.padding(start=16.dp,end=16.dp,top=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            SectionTitle("Tải về để học offline")
            if(inPack) StudyButton(if(v.id==Sample.id)"Mở lại bài mẫu gốc" else "Mở nguồn trực tuyến để chọn gói khác",AppIcons.Autorenew,
                Emphasis.Outlined) { m.open(v.id,pl.currentPosition,fresh=true) }
            if(savedEn) Text("Chưa thể tải gói mới bằng bản lời EN đã lưu.",style=MaterialTheme.typography.bodyMedium)
            if(offer && "vi" in v.savedCaptions && m.showVi) Text("Gói mới không gồm bản lời VI đã lưu.",style=MaterialTheme.typography.bodyMedium)
        }
        if(offer) {
            val vb=if(!v.split)v.videoBytes else v.videoBytes?.let {size->v.audioBytes?.plus(size)}
            fun estimate(n:Long?)=n?.let { "Ước tính ${sizeLabel(it,roundUp=true)}" } ?: "Chưa rõ dung lượng"
            Column {
                ListRow("Tải chỉ âm thanh",if(v.audio!=null) estimate(v.audioBytes) else "Nguồn không có luồng âm thanh riêng",
                    AppIcons.Headphones,v.audio!=null,AppIcons.Download) { m.download("audio") }
                ListRow("Tải video có tiếng",if(v.video!=null) estimate(vb) else "Nguồn không có luồng video",
                    AppIcons.Videocam,v.video!=null,AppIcons.Download) { m.download("video") }
            }
            Text("Gói tải kèm lời EN để học khi không có mạng.",Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp),
                style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
        } else Spacer(Modifier.height(4.dp))
    }
}
