package org.openlearntube

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.StudyType
import org.openlearntube.ui.WidthClass

/** Text sizes above this scale move secondary study controls out of the fixed footer. */
internal const val LARGE_TEXT_SCALE=1.5f

internal fun clock(ms:Long)="%d:%02d".format(ms/60000,ms/1000%60)

/** True when large text or a short window leaves the footer room for only its main control. */
@Composable internal fun compactStudyControls(height:androidx.compose.ui.unit.Dp,expanded:Boolean):Boolean =
    LocalDensity.current.fontScale>=LARGE_TEXT_SCALE || (!expanded && height<560.dp)

/** An inline status message. The design shows messages in place, never as a snackbar. */
@Composable internal fun InlineBanner(text:String,icon:ImageVector=AppIcons.ErrorOutline,error:Boolean=false,modifier:Modifier=Modifier) {
    val scheme=MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth(),
        shape=MaterialTheme.shapes.medium,
        color=if(error) scheme.errorContainer else scheme.secondaryContainer,
        contentColor=if(error) scheme.onErrorContainer else scheme.onSecondaryContainer,
    ) {
        Row(Modifier.padding(horizontal=12.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            TextIcon(icon,20.dp)
            Text(text,style=MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Filled, tonal or outlined button with the PR #164 single-node semantics. */
internal enum class Emphasis { Filled, Tonal, Outlined, Text }

@Composable internal fun StudyButton(
    label:String,
    icon:ImageVector?=null,
    emphasis:Emphasis=Emphasis.Outlined,
    enabled:Boolean=true,
    modifier:Modifier=Modifier,
    /** What screen readers hear when it says more than the visible label, such as the lesson to resume. */
    semantic:String=label,
    /** Draws a deleting action in the error colours. */
    danger:Boolean=false,
    onClick:()->Unit,
) {
    val scheme=MaterialTheme.colorScheme
    val (fill,content)=when(emphasis) {
        Emphasis.Filled -> if(danger) scheme.error to scheme.onError else scheme.primary to scheme.onPrimary
        Emphasis.Tonal -> if(danger) scheme.errorContainer to scheme.onErrorContainer else scheme.secondaryContainer to scheme.onSecondaryContainer
        Emphasis.Outlined, Emphasis.Text -> Color.Transparent to if(danger) scheme.error else scheme.primary
    }
    val shown=if(enabled) content else scheme.onSurface.copy(alpha=.38f)
    val shape=RoundedCornerShape(20.dp)
    Row(
        modifier.buttonSemantics(semantic,enabled,remember { ButtonFocus() },onClick=onClick)
            .heightIn(min=Dimens.touch).widthIn(min=Dimens.touch)
            .clip(shape)
            .background(if(enabled || fill==Color.Transparent) fill else scheme.onSurface.copy(alpha=.12f))
            .then(if(emphasis==Emphasis.Outlined) Modifier.border(1.dp,
                if(enabled) scheme.outline else scheme.onSurface.copy(alpha=.12f),shape) else Modifier)
            .clickable(enabled=enabled,onClick=onClick)
            .padding(horizontal=if(emphasis==Emphasis.Text) 12.dp else 16.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally),
    ) {
        if(icon!=null) TextIcon(icon,18.dp,tint=shown)
        Text(label,style=MaterialTheme.typography.labelLarge,color=shown)
    }
}

/** The badge that names the caption track, for example "Phụ đề gốc". */
@Composable internal fun TrackBadge(auto:Boolean,modifier:Modifier=Modifier,device:Boolean=false,gemini:Boolean=false) {
    Surface(modifier,shape=MaterialTheme.shapes.extraSmall,color=MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(when { gemini->"Phụ đề Gemini"; device->"Phụ đề tạo trên máy"; auto->"Phụ đề tự động"; else->"Phụ đề gốc" },Modifier.padding(horizontal=8.dp,vertical=2.dp),
            style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Spoken after a word that is already in the notebook. */
internal const val SAVED_WORD_STATE="đã lưu"

/**
 * A word in the studied sentence. Tapping it opens the lookup for that word. A [saved] word,
 * already in the notebook, is outlined and bold in the primary colour, as Vocabulary draws it.
 */
@Composable internal fun WordChip(
    word:String,
    ipa:String?,
    showIpa:Boolean,
    chosen:Boolean,
    large:Boolean,
    modifier:Modifier=Modifier,
    saved:Boolean=false,
    /** The word is being said now. Only colours change, so the sentence never reflows. */
    spoken:Boolean=false,
    onClick:()->Unit,
) {
    val scheme=MaterialTheme.colorScheme
    val shape=MaterialTheme.shapes.small
    val style=if(large) StudyType.sentenceLarge else StudyType.sentence
    // A word lights at once when it starts being said, since a fade-in reads as lagging the voice;
    // leaving the word and choosing it still fade.
    val fill by animateColorAsState(when { chosen->scheme.primaryContainer; spoken->scheme.tertiaryContainer; else->scheme.surfaceContainerHigh },
        if(spoken && !chosen) snap() else tween(SPOKEN_FADE_MS),label="word fill")
    Column(
        modifier.semantics {
            if(chosen) selected=true
            // buttonSemantics clears the visible IPA line, so say it as the chip's state.
            val state=listOfNotNull(SAVED_WORD_STATE.takeIf { saved },ipa?.takeIf { showIpa && it.isNotBlank() }?.let(::ipaLine))
            if(state.isNotEmpty()) stateDescription=state.joinToString(", ")
        }.buttonSemantics(word,true,remember { ButtonFocus() },onClick=onClick)
            .heightIn(min=if(showIpa) 56.dp else Dimens.touch).widthIn(min=Dimens.touch)
            .clip(shape)
            .background(fill)
            .then(if(saved) Modifier.border(2.dp,scheme.primary,shape) else Modifier)
            .clickable(onClick=onClick)
            .padding(horizontal=6.dp,vertical=4.dp),
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.Center,
    ) {
        Text(word,style=if(saved) style.copy(fontWeight=FontWeight.SemiBold) else style,
            color=when { chosen->scheme.onPrimaryContainer; spoken->scheme.onTertiaryContainer; saved->scheme.primary; else->scheme.onSurface })
        // Keep the slot while a dictionary read is pending so the row does not jump.
        if(showIpa) Text(ipa?.let(::ipaLine) ?: " ",
            style=if(large) StudyType.ipaWordLarge else StudyType.ipaWord,color=scheme.onSurfaceVariant)
    }
}

@Composable internal fun TranslationLine(raw:String,large:Boolean) {
    // TTML breaks describe the original video frame, not the available width of this card.
    val style=if(large) StudyType.translationLarge else StudyType.translation
    Text(remember(raw) { oneLine(raw).trim() },Modifier.fillMaxWidth(),
        style=style.copy(lineBreak=LineBreak.Heading),color=MaterialTheme.colorScheme.secondary)
}

/** The studied sentence with its words, translation and text toggles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun StudyCard(
    m:Desk,
    v:Video,
    cue:Line?,
    lines:List<Line>,
    showBadge:Boolean,
    large:Boolean,
    returnTo:Selection?,
    returning:(Boolean)->Modifier,
    modifier:Modifier=Modifier,
    /** The word of [cue] being said now, or -1. Read in the word row only, which alone recomposes. */
    spoken:()->Int={ -1 },
) {
    val scheme=MaterialTheme.colorScheme
    val words=remember(cue) { cue?.let { tokens.findAll(it.text).toList() }.orEmpty() }
    // Collect on the main thread, where composition reads the notebook, so a new card never
    // writes this state from Room's thread.
    val cards by remember(m) { m.dao.cards() }.collectAsState(emptyList(),Dispatchers.Main)
    val saved=remember(cue,cards) { cue?.let { savedWordIndices(it.text,cards) }.orEmpty() }
    LaunchedEffect(words,m.showIpa,m.hidden) { if(m.showIpa && !m.hidden) m.requestIpa(words.map { it.value }) }
    Surface(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,color=scheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            // The position and the text toggles share one row; with large text the toggles wrap under it.
            FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(0.dp)) {
                // FlowRow has no item alignment parameter in Compose 1.7, so each item centers itself.
                val center=Modifier.align(Alignment.CenterVertically)
                val index=cue?.let(lines::indexOf) ?: -1
                if(index>=0 || cue!=null) Row(center,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(index>=0) Text("Câu ${index+1} / ${lines.size}",style=MaterialTheme.typography.labelLarge,color=scheme.primary)
                    if(cue!=null) Text("${clock(cue.start)} - ${clock(cue.end)}",style=MaterialTheme.typography.labelMedium,
                        color=scheme.onSurfaceVariant)
                }
                if(showBadge) TrackBadge(v.en?.auto==true,center,device=v.en?.model!=null,gemini=geminiCaptions(v.en?.model))
                Spacer(Modifier.weight(1f))
                Row(center,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    if(!m.hidden) TextToggle("IPA",m.showIpa,if(m.showIpa)"Ẩn IPA" else "Hiện IPA") { m.showIpa=!m.showIpa }
                    if(!m.hidden && v.vi!=null) TextToggle("VI",m.showVi,if(m.showVi)"Ẩn VI" else "Hiện VI") { m.toggleVi() }
                    TextToggle("Lời",!m.hidden,if(m.hidden)"Hiện lời" else "Ẩn lời") { m.hidden=!m.hidden }
                }
            }
            when {
                m.hidden -> Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    TextIcon(AppIcons.VisibilityOff,20.dp,tint=scheme.onSurfaceVariant)
                    Text("Lời đang ẩn để luyện nghe. Bấm Hiện lời khi muốn đọc.",style=MaterialTheme.typography.bodyMedium,
                        color=scheme.onSurfaceVariant)
                }
                cue==null -> Text("Chọn một dòng lời bên dưới để học câu đó.",style=MaterialTheme.typography.bodyMedium,
                    color=scheme.onSurfaceVariant)
                else -> {
                    val s=m.selection
                    // The sentence node keeps the whole cue readable; each word is its own button.
                    FlowRow(Modifier.semantics { text=AnnotatedString(cue.text) },
                        horizontalArrangement=Arrangement.spacedBy(4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        val center=Modifier.align(Alignment.CenterVertically)
                        val lead=cue.text.substring(0,words.firstOrNull()?.range?.first ?: cue.text.length).trim()
                        if(lead.isNotEmpty()) Punctuation(lead,large,center)
                        words.forEachIndexed { i,word ->
                            key(i) {
                                val chosen=s!=null && s.cue==cue && i in s.first..s.last
                                val target=returnTo!=null && returnTo.cue==cue && returnTo.first==i
                                WordChip(word.value,m.wordIpa[m.ipaKey(word.value)],m.showIpa,chosen,large,center.then(returning(target)),
                                    saved=i in saved,spoken=spoken()==i) { m.pick(cue,i) }
                                val end=words.getOrNull(i+1)?.range?.first ?: cue.text.length
                                val tail=cue.text.substring(word.range.last+1,end).trim()
                                if(tail.isNotEmpty()) Punctuation(tail,large,center)
                            }
                        }
                    }
                    if(m.showVi) Transcript.translation(cue,v.vi?.lines.orEmpty())?.let {
                        TranslationLine(it.text,large)
                    }
                    // The hint teaches the gesture; once a lookup has opened it only takes room.
                    if(!m.lookupHintSeen) Text("Chạm từ để tra hoặc mở rộng thành cụm",style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable private fun Punctuation(text:String,large:Boolean,modifier:Modifier=Modifier) {
    // The sentence node already reads the punctuation; do not add a separate stop for it.
    Text(text,modifier.clearAndSetSemantics { },style=if(large) StudyType.sentenceLarge else StudyType.sentence)
}

/**
 * A compact on or off chip for what the card shows, such as IPA. It keeps the 48dp touch target
 * and says the action, for example "Ẩn IPA", to screen readers.
 */
@Composable internal fun TextToggle(text:String,on:Boolean,action:String,onClick:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    Box(
        Modifier.buttonSemantics(action,true,remember { ButtonFocus() },onClick=onClick)
            .heightIn(min=Dimens.touch).widthIn(min=Dimens.touch).clip(RoundedCornerShape(16.dp)).clickable(onClick=onClick),
        contentAlignment=Alignment.Center,
    ) {
        val shape=RoundedCornerShape(8.dp)
        Row(
            Modifier.clip(shape).background(if(on) scheme.secondaryContainer else Color.Transparent)
                .then(if(on) Modifier else Modifier.border(1.dp,scheme.outlineVariant,shape))
                .padding(horizontal=8.dp,vertical=4.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(4.dp),
        ) {
            val tint=if(on) scheme.onSecondaryContainer else scheme.onSurfaceVariant
            TextIcon(if(on) AppIcons.Visibility else AppIcons.VisibilityOff,16.dp,tint=tint)
            Text(text,style=MaterialTheme.typography.labelLarge,color=tint)
        }
    }
}

/** The transcript heading with the caption track badge. */
@Composable internal fun TranscriptHeader(auto:Boolean,modifier:Modifier=Modifier,device:Boolean=false,gemini:Boolean=false,translated:Boolean=false) {
    Column(modifier.fillMaxWidth().padding(top=4.dp,bottom=2.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Phụ đề cả bài",Modifier.weight(1f,fill=false).semantics { heading() },style=MaterialTheme.typography.titleMedium)
            TrackBadge(auto,device=device,gemini=gemini)
        }
        if(gemini) Text("Lời do Gemini tạo có thể sai.")
        else if(device) Text(DEVICE_TRACK_NOTE,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(translated) Text("Dòng tiếng Việt do Gemini dịch, có thể sai.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Under captions the model made: they can be wrong, and the model writes American spelling. */
internal const val DEVICE_TRACK_NOTE="Lời do model trên máy nghe và viết lại, có thể sai. Chính tả theo kiểu Mỹ."
/** How long a word takes to fade out of its spoken colour; it lights at once. */
internal const val SPOKEN_FADE_MS=120

/**
 * One caption line: its start time and its text on one row. Tapping it plays one sentence
 * and stops, with or without touch exploration. The playing line is tinted and marked with a bar.
 */
@Composable internal fun TranscriptRow(
    line:Line,
    active:Boolean,
    action:String,
    /** The word being said now, or -1; read only while this is the playing line. */
    spoken:()->Int={ -1 },
    onClick:()->Unit,
) {
    val scheme=MaterialTheme.colorScheme
    val time=clock(line.start)
    val stamp=if(active) "$time · Câu hiện tại" else time
    val stacked=LocalDensity.current.fontScale>=LARGE_TEXT_SCALE
    // Clear before the clickable so its merged role does not add an unlabelled child.
    // Android's node text takes only the first entry of a Text list, so the sentence is
    // the text and its time is the state that TalkBack reads after it.
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            role=Role.Button
            text=AnnotatedString(line.text)
            stateDescription=stamp
            if(active) selected=true
            onClick(action) { onClick(); true }
        }.clickable(onClick=onClick)
            .background(if(active) scheme.primaryContainer.copy(alpha=.55f) else Color.Transparent)
            .heightIn(min=Dimens.touch)
            .height(IntrinsicSize.Min),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(if(active) scheme.primary else Color.Transparent))
        val stampText=@Composable {
            Text(time,style=MaterialTheme.typography.labelMedium,color=if(active) scheme.primary else scheme.onSurfaceVariant)
        }
        val body=@Composable { mod:Modifier ->
            val word=if(active) spoken() else -1
            val ranges=remember(line.text) { tokens.findAll(line.text).map { it.range }.toList() }
            // A colour span changes no glyph metrics, so the highlighted word never moves the line.
            val text=ranges.getOrNull(word)?.let { r ->
                buildAnnotatedString {
                    append(line.text)
                    addStyle(SpanStyle(color=scheme.onTertiaryContainer,background=scheme.tertiaryContainer),r.first,r.last+1)
                }
            } ?: AnnotatedString(line.text)
            Text(text,mod,style=if(active) StudyType.lyricActive else StudyType.lyric,
                color=if(active) scheme.onPrimaryContainer else scheme.onSurface)
        }
        if(stacked) Column(Modifier.weight(1f).padding(horizontal=12.dp,vertical=6.dp)) {
            stampText()
            body(Modifier)
        } else Row(Modifier.weight(1f).padding(horizontal=12.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            // The time sits on the text's first line instead of a column of its own lines.
            Box(Modifier.widthIn(min=36.dp).alignByBaseline()) { stampText() }
            body(Modifier.weight(1f).alignByBaseline())
        }
    }
}

/**
 * The pill behind a playback mode's icon. It grows with the label under it, so the icon and its
 * caption keep their proportions at any font size.
 */
@Composable private fun Modifier.modeIconTile():Modifier {
    val (width,height)=with(LocalDensity.current) { textIconSize(48.dp) to textIconSize(32.dp) }
    return size(width=width,height=height)
}

/**
 * The caption under a footer control. It keeps to one line so the row stays level; the full
 * label is on the control's semantics, so a cut caption still reads whole to TalkBack.
 */
@Composable private fun FooterCaption(text:String,color:Color) =
    Text(text,style=MaterialTheme.typography.labelMedium,textAlign=TextAlign.Center,color=color,
        maxLines=1,softWrap=false,overflow=TextOverflow.Ellipsis)

/**
 * A phone-width footer has about 55dp per control, so it shows [short] captions; wider windows
 * show the [full] label. The control's semantics always carry the full label.
 */
@Composable internal fun footerCaption(full:String,short:String):String =
    if(LocalWidthClass.current==WidthClass.Compact) short else full

/** A labelled two-state control such as Lặp câu or Liên tục. */
@Composable internal fun StudyToggle(label:String,icon:ImageVector,on:Boolean,enabled:Boolean=true,modifier:Modifier=Modifier,
    caption:String=label,onChange:(Boolean)->Unit) {
    val scheme=MaterialTheme.colorScheme
    val toggle={ onChange(!on) }
    Column(
        modifier.semantics { toggleableState=ToggleableState(on) }
            .buttonSemantics(label,enabled,remember { ButtonFocus() },role=Role.Switch,onClick=toggle)
            .heightIn(min=Dimens.touch).widthIn(min=Dimens.touch)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled=enabled,onClick=toggle)
            .padding(horizontal=4.dp,vertical=4.dp),
        horizontalAlignment=Alignment.CenterHorizontally,
    ) {
        val tint=when { !enabled -> scheme.onSurface.copy(alpha=.38f); on -> scheme.onSecondaryContainer; else -> scheme.onSurfaceVariant }
        Box(Modifier.modeIconTile().clip(CircleShape)
            .background(if(on) scheme.secondaryContainer else Color.Transparent),contentAlignment=Alignment.Center) {
            TextIcon(icon,22.dp,tint=tint)
        }
        FooterCaption(caption,if(enabled) scheme.onSurface else scheme.onSurface.copy(alpha=.38f))
    }
}

/** An icon control with a caption under it, such as Câu trước. */
@Composable private fun StudyIconAction(label:String,icon:ImageVector,enabled:Boolean,modifier:Modifier=Modifier,
    caption:String=label,onClick:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    Column(
        modifier.buttonSemantics(label,enabled,remember { ButtonFocus() },onClick=onClick)
            .heightIn(min=Dimens.touch).widthIn(min=Dimens.touch)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled=enabled,onClick=onClick)
            .padding(horizontal=4.dp,vertical=4.dp),
        horizontalAlignment=Alignment.CenterHorizontally,
    ) {
        val tint=if(enabled) scheme.onSurfaceVariant else scheme.onSurface.copy(alpha=.38f)
        Box(Modifier.modeIconTile(),contentAlignment=Alignment.Center) { TextIcon(icon,24.dp,tint=tint) }
        FooterCaption(caption,if(enabled) scheme.onSurface else scheme.onSurface.copy(alpha=.38f))
    }
}

/**
 * Pauses or resumes the lesson in its current mode. The label says what a tap does. One call site for
 * both states keeps the same button, so a keyboard or D-pad press that toggles playback keeps its focus.
 */
@Composable internal fun PlayPauseAction(a:StudyActions,modifier:Modifier=Modifier) {
    val label=if(a.playing) PAUSE_LABEL else PLAY_LABEL
    val icon=if(a.playing) AppIcons.Pause else Icons.Filled.PlayArrow
    val caption=if(a.playing) footerCaption(PAUSE_LABEL,"Dừng") else PLAY_LABEL
    StudyIconAction(label,icon,a.playing || a.canPlay,modifier,caption,a.togglePlay)
}

/** What the study controls act on. Every call goes to the running player service. */
internal class StudyActions(
    val cue:Line?,
    val previous:Line?,
    val next:Line?,
    val looping:Boolean,
    val continuous:Boolean,
    /** Where leaving continuous play pauses: the sentence playing or the next one, never one already over. */
    val stopAt:Line?,
    val speed:Float,
    val listen:()->Unit,
    val loop:(Boolean)->Unit,
    val go:(Line)->Unit,
    val setContinuous:(Boolean)->Unit,
    val setSpeed:(Float)->Unit,
    /** True while playback is requested, so the play/pause control offers Pause. */
    val playing:Boolean=false,
    /** Pauses, or resumes in the current mode; after the end it starts over. */
    val togglePlay:()->Unit={},
    /** False while [togglePlay] would refuse to play, as after a failure that cannot be retried. */
    val canPlay:Boolean=true,
) {
    /** Continuous play can only stop at the end of a sentence, so some sentence must remain. */
    val canStopContinuous get()=stopAt!=null
}

internal val studySpeeds=listOf(.75f to "0.75×",1f to "1.0×",1.25f to "1.25×")

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SpeedChoice(a:StudyActions,modifier:Modifier=Modifier) {
    val scheme=MaterialTheme.colorScheme
    // With large text in a narrow window the choices move under the title instead of shrinking.
    FlowRow(modifier,horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally),
        verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text("Tốc độ",Modifier.align(Alignment.CenterVertically),style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant)
        Row(Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp,scheme.outline,RoundedCornerShape(20.dp))) {
            studySpeeds.forEachIndexed { i,(value,label) ->
                key(i) {
                    val on=kotlin.math.abs(a.speed-value)<.01f
                    val choose={ a.setSpeed(value) }
                    Box(
                        Modifier.semantics { selected=on }
                            .buttonSemantics(label,true,remember { ButtonFocus() },role=Role.RadioButton,onClick=choose)
                            .heightIn(min=Dimens.touch).widthIn(min=56.dp)
                            .background(if(on) scheme.secondaryContainer else Color.Transparent)
                            .clickable(onClick=choose)
                            .padding(horizontal=10.dp),
                        contentAlignment=Alignment.Center,
                    ) {
                        Text(label,style=MaterialTheme.typography.labelLarge,
                            color=if(on) scheme.onSecondaryContainer else scheme.onSurface)
                    }
                }
            }
        }
    }
}

/** Loop, previous, next and continuous playback, for the footer or for the scrolling page. */
@Composable internal fun PlaybackModes(a:StudyActions,inline:Boolean) {
    // The footer row is narrow on a phone, so it uses the short captions; the inline block has room.
    val short=@Composable { full:String,brief:String -> if(inline) full else footerCaption(full,brief) }
    val loop=@Composable { m:Modifier -> StudyToggle("Lặp câu",AppIcons.Repeat,a.looping,a.cue!=null,m,short("Lặp câu","Lặp"),a.loop) }
    val continuous=@Composable { m:Modifier -> StudyToggle("Liên tục",AppIcons.KeyboardDoubleArrowRight,a.continuous,
        !a.continuous || a.canStopContinuous,m,short("Liên tục","Liền"),a.setContinuous) }
    val previous=@Composable { m:Modifier -> StudyIconAction("Câu trước",AppIcons.SkipPrevious,a.previous!=null,m,short("Câu trước","Trước")) { a.previous?.let(a.go) } }
    val next=@Composable { m:Modifier -> StudyIconAction("Câu sau",AppIcons.SkipNext,a.next!=null,m,short("Câu sau","Sau")) { a.next?.let(a.go) } }
    if(inline) Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Chế độ phát",Modifier.semantics { heading() },style=MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            loop(Modifier.weight(1f));previous(Modifier.weight(1f));next(Modifier.weight(1f));continuous(Modifier.weight(1f))
        }
        SpeedChoice(a)
    } else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
        // One row, as in Enjoy's player controls: play/pause and the sentence controls, each named,
        // with the less frequent choices behind one button.
        PlayPauseAction(a,Modifier.weight(1f))
        previous(Modifier.weight(1f))
        ListenOnce(a,round=true,modifier=Modifier.weight(1.2f))
        next(Modifier.weight(1f))
        PlaybackMenu(a,Modifier.weight(1f))
    }
}

/** Looping, continuous playback and speed behind one footer control that shows the current speed. */
@Composable internal fun PlaybackMenu(a:StudyActions,modifier:Modifier=Modifier) {
    val scheme=MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val current=studySpeeds.firstOrNull { kotlin.math.abs(a.speed-it.first)<.01f }?.second ?: "%.2f×".format(a.speed)
    val mode=when { a.looping -> "Đang lặp"; a.continuous -> "Liên tục"; else -> "Từng câu" }
    Box(modifier,contentAlignment=Alignment.Center) {
        Column(
            Modifier.semantics { stateDescription="$mode, tốc độ $current" }
                .buttonSemantics(PLAYBACK_MENU_LABEL,true,remember { ButtonFocus() },onClick={ open=true })
                .heightIn(min=Dimens.touch).widthIn(min=Dimens.touch)
                .clip(MaterialTheme.shapes.medium)
                .clickable { open=true }
                .padding(horizontal=4.dp,vertical=4.dp),
            horizontalAlignment=Alignment.CenterHorizontally,
        ) {
            Box(Modifier.modeIconTile().clip(CircleShape)
                .background(if(a.looping) scheme.secondaryContainer else Color.Transparent),contentAlignment=Alignment.Center) {
                if(a.looping || a.continuous) TextIcon(if(a.looping) AppIcons.Repeat else AppIcons.KeyboardDoubleArrowRight,22.dp,
                    tint=if(a.looping) scheme.onSecondaryContainer else scheme.onSurfaceVariant)
                else Text(current,style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant)
            }
            FooterCaption(PLAYBACK_MENU_LABEL,scheme.onSurface)
        }
        DropdownMenu(open,{ open=false }) {
            PlaybackSwitchItem("Lặp câu",AppIcons.Repeat,a.looping,a.cue!=null) { a.loop(!a.looping); open=false }
            PlaybackSwitchItem("Liên tục",AppIcons.KeyboardDoubleArrowRight,a.continuous,!a.continuous || a.canStopContinuous) {
                a.setContinuous(!a.continuous); open=false
            }
            Text("Tốc độ",Modifier.padding(horizontal=12.dp,vertical=4.dp).semantics { heading() },
                style=MaterialTheme.typography.titleSmall)
            studySpeeds.forEach { (value,label) ->
                val on=kotlin.math.abs(a.speed-value)<.01f
                val choose={ a.setSpeed(value); open=false }
                DropdownMenuItem(
                    text={ Text(label,style=MaterialTheme.typography.labelLarge) },
                    onClick=choose,
                    leadingIcon={ TextIcon(if(on) AppIcons.RadioButtonChecked else AppIcons.RadioButtonUnchecked,20.dp) },
                    modifier=Modifier.semantics { selected=on }
                        .buttonSemantics(label,true,remember { ButtonFocus() },role=Role.RadioButton,onClick=choose),
                )
            }
        }
    }
}

@Composable private fun PlaybackSwitchItem(label:String,icon:ImageVector,on:Boolean,enabled:Boolean,toggle:()->Unit) =
    DropdownMenuItem(
        text={ Text(label,style=MaterialTheme.typography.labelLarge) },
        onClick=toggle,
        enabled=enabled,
        leadingIcon={ TextIcon(icon,20.dp) },
        trailingIcon={ Switch(on,onCheckedChange=null,enabled=enabled) },
        modifier=Modifier.semantics { toggleableState=ToggleableState(on) }
            .buttonSemantics(label,enabled,remember { ButtonFocus() },role=Role.Switch,onClick=toggle),
    )

internal const val PLAYBACK_MENU_LABEL="Cách phát"

/** Plays the current sentence once. It stays "Nghe câu này" while audio plays, so a repeat tap restarts it. */
@Composable internal fun ListenOnce(a:StudyActions,round:Boolean,modifier:Modifier=Modifier) {
    val scheme=MaterialTheme.colorScheme
    val enabled=a.cue!=null
    if(round) Column(
        modifier.buttonSemantics("Nghe câu này",enabled,remember { ButtonFocus() },onClick=a.listen)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled=enabled,onClick=a.listen)
            .padding(4.dp),
        horizontalAlignment=Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(with(LocalDensity.current) { textIconSize(Dimens.playButton) }).clip(CircleShape)
            .background(if(enabled) scheme.primary else scheme.onSurface.copy(alpha=.12f)),contentAlignment=Alignment.Center) {
            TextIcon(AppIcons.Headphones,26.dp,tint=if(enabled) scheme.onPrimary else scheme.onSurface.copy(alpha=.38f))
        }
        FooterCaption(footerCaption("Nghe câu này","Nghe câu"),if(enabled) scheme.onSurface else scheme.onSurface.copy(alpha=.38f))
    } else StudyButton("Nghe câu này",AppIcons.Headphones,Emphasis.Filled,enabled,modifier.fillMaxWidth().heightIn(min=Dimens.playButton),onClick=a.listen)
}

/** The fixed study footer. With large text only the main control stays here. */
@Composable internal fun StudyControls(a:StudyActions,compact:Boolean,modifier:Modifier=Modifier) {
    Surface(modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
            .padding(horizontal=8.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            // Large text keeps play/pause beside the main control; the other modes move into the page.
            if(compact) Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                PlayPauseAction(a)
                ListenOnce(a,round=false,modifier=Modifier.weight(1f))
            } else PlaybackModes(a,inline=false)
        }
    }
}
