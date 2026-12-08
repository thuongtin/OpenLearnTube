package org.openlearntube

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.openlearntube.ui.AppIcons

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Actions(content:@Composable ()->Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),) { content() }
}
@Composable internal fun DownloadProgress(download:ActiveDownload,onCancel:()->Unit) {
    val progress=download.progress
    val label=if(download.kind=="audio") "âm thanh" else "video có tiếng"
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Gói đang tải: ${download.title} · $label",maxLines=1,overflow=TextOverflow.Ellipsis)
            if(progress.finalizing) Text("Đang hoàn tất gói đã tải…")
            else Text("Đang tải: ${progress.bytes/1024} KiB" + (progress.total?.let {" / ${it/1024} KiB"} ?: ""))
        }
        if(!progress.finalizing) Action("Hủy tải",click=onCancel)
    }
}
private fun Player.bufferingMediaId():String? =
    currentMediaItem?.mediaId?.takeIf {
        playbackState==Player.STATE_BUFFERING && playWhenReady &&
            playbackSuppressionReason==Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
            playerError==null
    }

// Read the service-owned player on the Android main looper, not the composition's effect dispatcher.
internal suspend fun Player.activeTranscriptLine(lines:List<Line>):Line? =
    withContext(Dispatchers.Main.immediate) { Transcript.active(lines,currentPosition) }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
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
    LaunchedEffect(pl,trackedLines) {
        if(trackedLines.isEmpty())return@LaunchedEffect
        while(true) {
            current=pl.activeTranscriptLine(trackedLines)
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
    val cue=service?.studied ?: current
    // Turning study mode on brings the sentence into view once, also on a short phone where the
    // card controls fill the list. Later cue changes leave the learner's scroll position alone.
    val sentenceView=remember { BringIntoViewRequester() }
    val showsSentence by rememberUpdatedState(cue!=null && !m.hidden)
    var sentenceShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(studying) {
        if(!studying) { sentenceShown=false; return@LaunchedEffect }
        if(sentenceShown)return@LaunchedEffect
        snapshotFlow { showsSentence }.first { it }
        withFrameNanos {}
        sentenceView.bringIntoView()
        sentenceShown=true
    }
    val index=cue?.let(lines::indexOf) ?: -1
    val looping=service?.cuePlayback?.mode==CueMode.LOOP
    val continuous=service?.cuePlayback==null && service?.studied==null
    val actions=StudyActions(
        cue=cue,
        previous=if(index>0) lines[index-1] else null,
        next=lines.getOrNull(index+1),
        looping=looping,
        continuous=continuous,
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
        setContinuous={ on -> if(on) { service?.continuous();pl.play() } else cue?.let { service?.stopAfter(it) } },
        setSpeed={ pl.setPlaybackSpeed(it) },
    )
    LessonWithLookup(m,s,closeLookup) { width,height ->
        val expanded=studying && width>=840.dp
        val compact=compactStudyControls(height,expanded)
        val player=@Composable { playerWidth:Dp ->
            // Reserve space for learning controls in landscape and short split-screen windows.
            val playerHeight=minOf(220.dp,playerWidth * (9f/16f),height * .45f)
            AndroidView(factory={c-> PlayerView(c).apply { player=pl; contentDescription="Trình phát video" }},update={it.player=pl;it.useController=problem==null},onRelease={it.player=null},modifier=Modifier.fillMaxWidth().height(playerHeight))
            // Keep buffering feedback next to the player even deep in the transcript.
            if(problem==null && waitingMediaId==v.id) {
                Text("Đang đệm video…",Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp)
                    .testTag("playback-buffering-status")
                    .semantics { liveRegion=LiveRegionMode.Polite })
            }
        }
        val card=@Composable {
            StudyCard(m,v,cue,lines,showBadge=m.hidden,large=expanded,returnTo=returnTo,returning=returning,
                sentence=Modifier.bringIntoViewRequester(sentenceView))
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
                                // The quiz owns its cue end independently of the study display mode.
                                if(service?.quizSample==null) service?.continuous()
                            }
                        }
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
    Heading(v.title)
    val marks by remember(m) {m.dao.bookmarks()}.collectAsState(emptyList())
    val marked=marks.any{it.id==v.id}
    Action(if(marked)"Bỏ đánh dấu bài" else "Đánh dấu bài"){m.work {if(marked)m.dao.unmark(v.id) else m.dao.bookmark(Bookmark(v.id,v.title))}}
}

@Composable private fun LessonDownloads(m:Desk,v:Video,pl:Player) {
    val inPack=(v.video ?: v.audio)?.startsWith("file:")==true
    if(inPack) Action(if(v.id==Sample.id)"Mở lại bài mẫu gốc" else "Mở nguồn trực tuyến để chọn gói khác"){ m.open(v.id,pl.currentPosition,fresh=true) }
    if("en" in v.savedCaptions) Text("Chưa thể tải gói mới bằng bản lời EN đã lưu.")
    if(m.activeDownload==null && !v.en?.lines.isNullOrEmpty() && "en" !in v.savedCaptions && !inPack) {
        if("vi" in v.savedCaptions && m.showVi) Text("Gói mới không gồm bản lời VI đã lưu.")
        val vb=if(!v.split)v.videoBytes else v.videoBytes?.let {size->v.audioBytes?.plus(size)}
        fun estimate(n:Long?)=n?.let {" (≈ ${(it+1023)/1024} KiB)"}.orEmpty()
        Actions {Action("Tải chỉ âm thanh"+estimate(v.audioBytes),v.audio!=null){m.download("audio")};Action("Tải video có tiếng"+estimate(vb),v.video!=null){m.download("video")} }
    }
}
