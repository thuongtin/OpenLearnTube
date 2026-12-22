package org.openlearntube

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import org.openlearntube.ui.StudyType
import kotlin.coroutines.EmptyCoroutineContext

/**
 * The lesson with the word lookup as a sheet over it. On a phone the sheet rises from the
 * bottom and leaves the top of the lesson visible; on a wide window it sits at the end side
 * next to the sentence. Large text, a short window or an open keyboard gives the sheet the full
 * lesson height.
 */
@Composable internal fun LessonWithLookup(m:Desk,s:Selection?,close:()->Unit,content:@Composable ColumnScope.(Dp,Dp)->Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lessonWidth=maxWidth
        val lessonHeight=maxHeight
        Column(Modifier.fillMaxSize()) { content(lessonWidth,lessonHeight) }
        if(s!=null) {
            val expanded=lessonWidth>=840.dp
            val largeText=LocalDensity.current.fontScale>=LARGE_TEXT_SCALE
            val sheetHeight=if(expanded || largeText || lessonHeight<520.dp) lessonHeight else lessonHeight*.72f
            val sheetWidth=when {
                expanded -> lessonWidth*.5f
                lessonWidth>=600.dp -> minOf(lessonWidth,Dimens.secondaryMax)
                else -> lessonWidth
            }
            // The dialog decor can report the entire display, including the clipped system-bar area.
            Dialog(onDismissRequest=close,properties=DialogProperties(dismissOnClickOutside=false,usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
                val window=(LocalView.current.parent as? DialogWindowProvider)?.window
                // Cover a side cutout as the activity window does. Otherwise the window starts after the
                // cutout while keeping the display width, which clips the end of the sheet.
                SideEffect {
                    window?.setGravity(Gravity.BOTTOM)
                    if(window!=null && Build.VERSION.SDK_INT>=Build.VERSION_CODES.P) window.attributes=window.attributes.apply {
                        layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                // The bottom-anchored window stays under the keyboard and the sheet pads the keyboard
                // away, so the sheet grows by the keyboard height to keep its room above it. While
                // typing it takes the whole lesson height, which leaves room to edit with the save
                // actions still pinned.
                val density=LocalDensity.current
                val ime=with(density) { WindowInsets.ime.getBottom(density).toDp() }
                val sheetMax=if(ime>0.dp) lessonHeight+ime else sheetHeight
                Box(Modifier.fillMaxWidth(),contentAlignment=if(expanded) Alignment.BottomEnd else Alignment.BottomCenter) {
                    Surface(
                        Modifier.width(sheetWidth).heightIn(max=sheetMax).fillMaxHeight().semantics { paneTitle="Bảng tra từ" },
                        shape=RoundedCornerShape(topStart=28.dp,topEnd=if(expanded) 0.dp else 28.dp),
                        color=MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                            // A short keyboard-resized window must still have room to edit and scroll.
                            val inlineActions=maxHeight<160.dp
                            Column(Modifier.fillMaxSize()) {
                                // The gap below the handle stays outside the scroll, so content never clips against it.
                                Box(Modifier.padding(top=8.dp,bottom=12.dp).size(width=32.dp,height=4.dp).align(Alignment.CenterHorizontally)
                                    .clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant)
                                    .clearAndSetSemantics { })
                                Box(Modifier.weight(1f)) { Lookup(m,s,inlineActions,close) }
                                if(!inlineActions) {
                                    HorizontalDivider()
                                    LookupActions(m,close,Modifier.padding(horizontal=16.dp,vertical=8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun LookupActions(m:Desk,close:()->Unit,modifier:Modifier=Modifier) {
    Row(modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
        StudyButton("Lưu từ và câu",AppIcons.BookmarkBorder,Emphasis.Filled,!m.lookupBusy,Modifier.weight(1f),onClick=m::save)
        StudyButton("Đóng bảng tra",null,Emphasis.Outlined,true,Modifier.weight(1f),onClick=close)
    }
}

@Composable private fun MeaningChoice(entry:Entry,chosen:Boolean,onClick:()->Unit,modifier:Modifier=Modifier) {
    val gloss=entry.gloss
    val label=meaningLabel(entry)
    val scheme=MaterialTheme.colorScheme
    val shape=MaterialTheme.shapes.medium
    Row(
        modifier.fillMaxWidth().semantics { selected=chosen }
            .buttonSemantics(gloss,true,remember { ButtonFocus() },detail=label,onClick=onClick)
            .heightIn(min=Dimens.touch)
            .clip(shape)
            .background(if(chosen) scheme.primaryContainer else scheme.surfaceContainerLowest)
            .border(if(chosen) 2.dp else 1.dp,if(chosen) scheme.primary else scheme.outlineVariant,shape)
            .clickable(onClick=onClick)
            .padding(horizontal=12.dp,vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(10.dp),
    ) {
        TextIcon(if(chosen) AppIcons.RadioButtonChecked else AppIcons.RadioButtonUnchecked,20.dp,
            tint=if(chosen) scheme.primary else scheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(gloss,style=MaterialTheme.typography.bodyLarge,color=if(chosen) scheme.onPrimaryContainer else scheme.onSurface)
            label?.let { Text(it,style=MaterialTheme.typography.labelMedium,color=if(chosen) scheme.onPrimaryContainer else scheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Lookup(m:Desk,s:Selection,inlineActions:Boolean,close:()->Unit) {
    val ctx=LocalContext.current.applicationContext
    val view=LocalView.current
    val scheme=MaterialTheme.colorScheme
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
    // A live conversation owns the microphone: nothing else in this sheet plays or records then.
    var talking by remember(s.cue,m.video?.id) { mutableStateOf(false) }
    LaunchedEffect(talking) { if(talking) tts?.let { withContext(voiceIo) { it.stop() } } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start=20.dp,end=20.dp,bottom=12.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Đã tạm dừng ở ${clock(s.position)}",style=MaterialTheme.typography.labelMedium,color=scheme.onSurfaceVariant)
        // Give a newly opened dialog a non-editing input-focus target before the editor.
        // Do not request focus when the selection or dictionary results change.
        val selected=voice
        val label=when { !checked->"Đang kiểm tra giọng đọc tiếng Anh…"; selected==null->"Máy chưa có giọng đọc tiếng Anh"; else->"Nghe cách đọc" }
        // The speak button follows the word on its line and wraps below it only when the line is full.
        FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(s.term,Modifier.align(Alignment.CenterVertically).semantics { heading() }.focusable(),style=StudyType.term)
            StudyButton(label,if(checked && selected==null) AppIcons.VolumeOff else AppIcons.VolumeUp,Emphasis.Tonal,checked && selected!=null && !talking,
                Modifier.align(Alignment.CenterVertically)) {
                val engine=tts
                if(engine!=null && selected!=null && engine.setVoice(selected)==TextToSpeech.SUCCESS)
                    engine.speak(s.term,TextToSpeech.QUEUE_FLUSH,null,"term")
            }
        }
        val active=m.selectedEntry
        active?.ipa?.takeIf(String::isNotBlank)?.let { Text(ipaLine(it),style=StudyType.ipa,color=scheme.onSurfaceVariant) }
        // A form borrows its headword's meaning and pronunciation; say whose they are.
        active?.relation?.let { Text(it,style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant) }
        Text(oneLine(s.cue.text),style=StudyType.sourceCard,color=scheme.onSurfaceVariant)
        val firstMeaning=m.entries.firstOrNull()
        // Keep the first result above secondary controls without putting all senses before them.
        if(m.lookupBusy) Text("Đang mở từ điển…",style=MaterialTheme.typography.bodyMedium)
        else if(firstMeaning==null) Text(NO_ENTRY,style=MaterialTheme.typography.bodyMedium)
        else MeaningChoice(
            entry=firstMeaning,
            chosen=m.selectedEntry==firstMeaning,
            onClick={m.chooseEntry(firstMeaning)},
            modifier=Modifier.testTag("lookup-primary-meaning"),
        )
        Text("Chọn cụm",style=MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            StudyButton("Thêm từ trước",enabled=s.first>0){m.adjust(s.first-1,s.last)}
            StudyButton("Thêm từ sau",enabled=s.last<s.spans.lastIndex){m.adjust(s.first,s.last+1)}
            // A single word has nothing to drop, so the drop buttons appear only once the phrase has grown.
            if(s.first<s.last) {
                StudyButton("Bỏ từ đầu"){m.adjust(s.first+1,s.last)}
                StudyButton("Bỏ từ cuối"){m.adjust(s.first,s.last-1)}
            }
        }
        if(m.entries.size>1) {
            Text("Nghĩa trong từ điển",Modifier.semantics { heading() },style=MaterialTheme.typography.titleSmall)
            for(i in 1 until m.entries.size) {
                val e=m.entries[i]
                MeaningChoice(entry=e,chosen=active==e,onClick={m.chooseEntry(e)})
            }
        }
        // At large text sizes source URLs can wrap across several lines. Keep provenance
        // discoverable without placing that tall block between meaning choices.
        active?.let { entry ->
            val details=listOf(entry.source,entry.note).filter(String::isNotBlank)
            if(details.isNotEmpty()) Text(details.joinToString("\n"),style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
        }
        val draftSession=m.tutor
        val entry=active ?: m.entries.firstOrNull()
        StudyButton("Gợi ý thẻ ngoại tuyến",enabled=!m.lookupBusy && !draftSession.loading && entry!=null) {
            if(entry!=null) draftSession.proposal=offlineDraft(entry,s.cue.text)
        }
        draftSession.proposal?.let { draft ->
            Text("Bản nháp: ${draft.meaning}")
            Text(draft.details())
            StudyButton("Dùng nghĩa và thêm vào ghi chú",enabled=!m.lookupBusy) {
                if(draft.sense!=null && draft.sense in m.entries) m.chooseEntry(draft.sense) else m.editGloss(draft.meaning)
                m.cardNote=listOf(m.cardNote,draft.details()).filter(String::isNotBlank).joinToString("\n")
                draftSession.proposal=null
            }
            StudyButton("Bỏ gợi ý") { draftSession.proposal=null }
        }
        OutlinedTextField(m.cardNote,{ m.cardNote=it },Modifier.fillMaxWidth(),enabled=!m.lookupBusy,
            label={Text("Ghi chú riêng cho từ trong câu này")})
        OutlinedTextField(m.gloss,m::editGloss,Modifier.fillMaxWidth(),label={Text("Nghĩa đã chọn hoặc ghi riêng")})
        key(s.cue,s.term) { TutorPanel(s.term,s.cue.text,draftSession) { draftSession.proposal=it } }
        key(s.cue,m.video?.id) { ShadowPanel(m.video?.audio ?: m.video?.video,s.cue,m.video?.id,talking) }
        key(s.cue,m.video?.id) { GeminiLive(s.cue.text) { talking=it } }
        if(inlineActions) {
            HorizontalDivider()
            LookupActions(m,close)
        }
    }
}
