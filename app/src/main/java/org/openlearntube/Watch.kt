package org.openlearntube

import android.speech.tts.Voice
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlin.coroutines.EmptyCoroutineContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Actions(content:@Composable ()->Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),) { content() }
}
@Composable internal fun DownloadProgress(download:ActiveDownload,onCancel:()->Unit) {
    val progress=download.progress
    val label=if(download.kind=="audio") "âm thanh" else "video có tiếng"
    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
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

@Composable fun Watch(m:Desk) {
    val service by Playback.running.collectAsState()
    val pl=service?.engine
    val v=m.video
    if(pl==null || v==null) {Text("Chưa có video đang mở.");return}
    val ctx=LocalContext.current.applicationContext
    var error by remember(pl){mutableStateOf<PlaybackException?>(pl.playerError)}
    var waitingMediaId by remember(pl){mutableStateOf(pl.bufferingMediaId())}
    DisposableEffect(pl){
        val listener=object:Player.Listener {
            override fun onEvents(player:Player,events:Player.Events) {
                error=player.playerError
                waitingMediaId=player.bufferingMediaId()
            }
        }
        pl.addListener(listener)
        error=pl.playerError
        waitingMediaId=pl.bufferingMediaId()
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
    LessonWithLookup(m,s,closeLookup) { width,height ->
        // Reserve space for learning controls in landscape and short split-screen windows.
        val playerHeight=minOf(220.dp,width * (9f/16f),height * .45f)
        AndroidView(factory={c-> PlayerView(c).apply { player=pl; contentDescription="Trình phát video" }},update={it.player=pl;it.useController=problem==null},onRelease={it.player=null},modifier=Modifier.fillMaxWidth().height(playerHeight))
        // Keep buffering feedback next to the player even deep in the transcript.
        if(problem==null && waitingMediaId==v.id) {
            Text("Đang đệm video…",Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp)
                .testTag("playback-buffering-status")
                .semantics { liveRegion=LiveRegionMode.Polite })
        }
        val showTranscript=m.learning && !m.hidden && lines.isNotEmpty()
        LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            item {
                if(!m.learning) LessonIdentity(m,v)
                if(problem!=null) {
                    Text(problem.message)
                    if(!m.refreshDenied(pl.currentMediaItem)) {
                        if(problem.canRetry) Action("Thử phát lại",!m.busy) {
                            // Retry only the current MediaSource at its retained position.
                            if(!m.busy && shownError!=null && pl.playerError===shownError && service?.source===v &&
                                !m.refreshDenied(pl.currentMediaItem)) {
                                pl.prepare();pl.play()
                            }
                        }
                        if(problem.canRefreshLink && shownError!=null) Action("Lấy liên kết phát mới",!m.busy) {
                            m.refreshFailedLink(v,shownError)
                        }
                    }
                }
                if(m.learning) {
                    val cue=service?.studied ?: current
                    if("en" in v.savedCaptions) Text("Lời EN đã lưu trên máy (nguồn giới hạn HTTP 429).")
                    if("vi" in v.savedCaptions) Text("Lời VI đã lưu trên máy (nguồn giới hạn HTTP 429).")
                    if("vi" in v.unloadedCaptions && "vi" !in v.savedCaptions &&
                        ("en" !in v.rateLimitedCaptions || "en" in v.savedCaptions)) {
                        Text(if("vi" in v.rateLimitedCaptions) "Nguồn đang giới hạn tải lời VI (HTTP 429)." else "Chưa tải được lời VI.")
                    }
                    if(v.pendingCaptions.isNotEmpty()) Text("Đang nạp lời bài học…")
                    else if(lines.isEmpty()) Text(
                        enFailure ?: "Video không có lời EN khả dụng. Bạn vẫn có thể xem và tìm lại trong lịch sử."
                    )
                    else {
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(if(v.en?.auto==true)"EN · tự sinh" else "EN · thủ công",style=MaterialTheme.typography.caption)
                            cue?.let { Text("Câu %d:%02d".format(it.start/60000,it.start/1000%60),style=MaterialTheme.typography.caption) }
                        }
                        if(!m.hidden && cue!=null) {
                            Text(cue.text,style=MaterialTheme.typography.h6)
                            if(m.showVi) Transcript.translation(cue,v.vi?.lines.orEmpty())?.let {Text(it.text)}
                        }
                        if(cue!=null) Actions {Action("Nghe một lần"){service?.listen(cue,false)}; Action("Lặp câu"){service?.listen(cue,true)}}
                        if(!m.hidden && cue!=null) {
                            Text("Chạm từ để tra hoặc mở rộng thành cụm:")
                            val back=returnTo
                            Actions { tokens.findAll(cue.text).forEachIndexed { i,word->
                                val target=back!=null && back.cue==cue && back.first==i
                                // Buttons only take input focus outside touch mode. TalkBack explores by touch,
                                // so let the returning chip take it there too for TalkBack to follow.
                                val returning=if(target) Modifier.focusProperties { if(screenReader) canFocus=true }.focusRequester(returnFocus) else Modifier
                                Action(word.value,modifier=returning){m.pick(cue,i)}
                            } }
                        }
                        Actions { Action("Phát liên tục"){service?.continuous();pl.play()}; listOf(.75f,1f,1.25f).forEach { Action("${it}×"){pl.setPlaybackSpeed(it)} } }
                        if(v.vi!=null) Action(if(m.showVi)"Ẩn VI" else "Hiện VI"){m.showVi=!m.showVi}
                    }
                }
                Actions {
                    Action(if(m.learning)"Tắt chế độ Học" else "Bật chế độ Học"){
                        m.toggleLearning()
                        // The quiz owns its cue end independently of the study display mode.
                        if(service?.quizSample==null) service?.continuous()
                    }
                    if(m.learning && lines.isNotEmpty()) Action(if(m.hidden)"Hiện lời" else "Ẩn lời"){m.hidden=!m.hidden}
                }
                if(!m.learning) {
                    if(v.pendingCaptions.any { it.language=="en" }) {
                        Action(if(m.captionLoading) "Đang nạp lời bài học…" else "Nạp lời để tải bài",!m.captionLoading){m.prepareCaptions(v)}
                    } else if(lines.isEmpty() && enFailure!=null) Text(enFailure)
                }
                if(showTranscript) Heading("Lời theo thời gian")
                else {
                    if(m.learning) LessonIdentity(m,v)
                    LessonDownloads(m,v,pl)
                }
            }
            if(showTranscript) itemsIndexed(lines) { _,line ->
                val time="%d:%02d".format(line.start/60000,line.start/1000%60)
                val stamp=if(line==current) "$time · Câu hiện tại" else time
                // PRD F2: a caption tap seeks, then the learner picks once or loop. With touch
                // exploration, continuous play would move the cue and word chips on before a
                // screen reader user reaches them, so the caption plays once and stops.
                val choose={
                    if(screenReader) service?.listen(line,false)
                    else { service?.continuous();pl.seekTo(line.start);pl.play() }
                    Unit
                }
                val action=if(screenReader) "Nghe câu này một lần" else "Phát từ câu này"
                // Clear before the clickable so its merged role does not add an unlabelled child.
                // Android's node text takes only the first entry of a Text list, so the sentence is
                // the text and its time is the state that TalkBack reads after it.
                Column(Modifier.fillMaxWidth().clearAndSetSemantics {
                    role=Role.Button
                    text=AnnotatedString(line.text)
                    stateDescription=stamp
                    onClick(action) { choose(); true }
                }.clickable(onClick=choose).padding(vertical=8.dp)) {
                    Text(stamp,style=MaterialTheme.typography.caption)
                    Text(line.text,color=if(line==current)MaterialTheme.colors.primary else MaterialTheme.colors.onSurface)
                }
                Divider()
            }
            if(showTranscript) item {
                // Hiding lyrics also collapses a long transcript without changing the cue or loop.
                LessonIdentity(m,v)
                LessonDownloads(m,v,pl)
            }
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

@Composable private fun LessonWithLookup(m:Desk,s:Selection?,close:()->Unit,content:@Composable ColumnScope.(Dp,Dp)->Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lessonWidth=maxWidth
        val lessonHeight=maxHeight
        Column(Modifier.fillMaxSize()) { content(lessonWidth,lessonHeight) }
        if(s!=null) {
            // The dialog decor can report the entire display, including the clipped system-bar area.
            Dialog(onDismissRequest=close,properties=DialogProperties(dismissOnClickOutside=false,usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
                Surface(Modifier.heightIn(max=lessonHeight).fillMaxSize().semantics { paneTitle="Bảng tra từ" }) {
                    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        // A short keyboard-resized window must still have room to edit and scroll.
                        val inlineActions=maxHeight<160.dp
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) { Lookup(m,s,inlineActions,close) }
                            if(!inlineActions) {
                                Divider()
                                LookupActions(m,close,Modifier.padding(horizontal=16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun LookupActions(m:Desk,close:()->Unit,modifier:Modifier=Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement=Arrangement.spacedBy(8.dp),
        verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,
    ) {
        val save=m::save
        Button(onClick=save,enabled=!m.lookupBusy,modifier=Modifier.weight(1f)
            .buttonSemantics("Lưu từ và câu",!m.lookupBusy,remember { ButtonFocus() },onClick=save)) {
            Text("Lưu từ và câu")
        }
        OutlinedButton(onClick=close,modifier=Modifier.weight(1f)
            .buttonSemantics("Đóng bảng tra",true,remember { ButtonFocus() },onClick=close)) {
            Text("Đóng bảng tra")
        }
    }
}
@Composable private fun MeaningChoice(
    gloss:String,
    chosen:Boolean,
    onClick:()->Unit,
    modifier:Modifier=Modifier,
) {
    OutlinedButton(
        onClick=onClick,
        modifier=modifier.semantics { selected=chosen }.buttonSemantics(gloss,true,remember { ButtonFocus() },onClick=onClick),
        border=if(chosen) BorderStroke(2.dp,MaterialTheme.colors.primary) else ButtonDefaults.outlinedBorder,
    ) { Text(gloss) }
}

@Composable private fun Lookup(m:Desk,s:Selection,inlineActions:Boolean,close:()->Unit) {
    val ctx=LocalContext.current.applicationContext
    val view=LocalView.current
    // The pane title and first meaning are read on open. Speak later phrase changes once their
    // lookup settles, instead of only the editor's "Cleared text".
    var spokenRange by remember { mutableStateOf(s.first to s.last) }
    LaunchedEffect(s.first,s.last,m.lookupBusy) {
        val range=s.first to s.last
        if(m.lookupBusy || range==spokenRange) return@LaunchedEffect
        spokenRange=range
        view.announce(phraseAnnouncement(s.term,m.entries.firstOrNull()?.gloss))
    }
    val voiceIo=remember(ctx){Dispatchers.IO.limitedParallelism(1)}
    var tts by remember {mutableStateOf<TextToSpeech?>(null)}
    var init by remember {mutableStateOf<Int?>(null)}
    var checked by remember {mutableStateOf(false)}
    var voice by remember {mutableStateOf<Voice?>(null)}
    DisposableEffect(ctx) {
        val engine=TextToSpeech(ctx) {code->init=code}
        tts=engine
        onDispose {
            // Android serializes these Binder calls with getVoices. Do not wait for its lock on UI.
            voiceIo.dispatch(EmptyCoroutineContext, Runnable {
                try { engine.stop() } finally { engine.shutdown() }
            })
        }
    }
    LaunchedEffect(tts,init) {
        val engine=tts ?: return@LaunchedEffect
        val status=init ?: return@LaunchedEffect
        voice=if(status==TextToSpeech.SUCCESS) withContext(voiceIo) {
            engine.voices?.firstOrNull { it.locale.language=="en" && !it.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        } else null
        checked=true
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        // Give a newly opened dialog a non-editing input-focus target before the editor.
        // Do not request focus when the selection or dictionary results change.
        Text(s.term,style=MaterialTheme.typography.h5,modifier=Modifier.semantics { heading() }.focusable().padding(vertical=8.dp))
        Text(s.cue.text)
        val firstMeaning=m.entries.firstOrNull()
        // Keep the first result above secondary controls without putting all senses before them.
        if(m.lookupBusy) Text("Đang mở từ điển…")
        else if(firstMeaning==null) Text(NO_ENTRY)
        else MeaningChoice(
            gloss=firstMeaning.gloss,
            chosen=m.selectedEntry==firstMeaning,
            onClick={m.chooseEntry(firstMeaning)},
            modifier=Modifier.testTag("lookup-primary-meaning"),
        )
        Actions {
            Action("Thêm từ trước",s.first>0){m.adjust(s.first-1,s.last)}
            Action("Thêm từ sau",s.last<s.spans.lastIndex){m.adjust(s.first,s.last+1)}
            Action("Bỏ từ đầu",s.first<s.last){m.adjust(s.first+1,s.last)}
            Action("Bỏ từ cuối",s.first<s.last){m.adjust(s.first,s.last-1)}
        }
        val selected=voice
        val label=when { !checked->"Đang kiểm tra giọng EN cục bộ…"; selected==null->"Thiếu giọng EN cục bộ"; else->"Đọc bằng giọng EN" }
        Action(label,checked && selected!=null) {
            val engine=tts
            if(engine!=null && selected!=null && engine.setVoice(selected)==TextToSpeech.SUCCESS)
                engine.speak(s.term,TextToSpeech.QUEUE_FLUSH,null,"term")
        }
        val active=m.selectedEntry
        active?.ipa?.takeIf(String::isNotBlank)?.let { Text(it) }
        for(i in 1 until m.entries.size) {
            val e=m.entries[i]
            MeaningChoice(gloss=e.gloss,chosen=active==e,onClick={m.chooseEntry(e)})
        }
        // At large text sizes source URLs can wrap across several lines. Keep provenance
        // discoverable without placing that tall block between meaning choices.
        active?.let { entry ->
            val details=listOf(entry.source,entry.note).filter(String::isNotBlank)
            if(details.isNotEmpty()) Text(details.joinToString("\n"))
        }
        OutlinedTextField(m.gloss,m::editGloss,label={Text("Nghĩa đã chọn hoặc ghi riêng")})
        if(inlineActions) {
            Divider()
            LookupActions(m,close)
        }
    }
}
