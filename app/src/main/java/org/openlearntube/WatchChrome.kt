package org.openlearntube

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens

/** Height of the lesson's app bar: one title line, its channel line and 48dp actions. */
internal val WATCH_BAR_HEIGHT=56.dp

/**
 * The lesson's app bar. It holds what used to take rows of its own above and below the lesson:
 * back, the title and channel, the study switch, the bookmark and the offline pack offer, so the
 * video, the sentence and the transcript keep the rest of the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun WatchTopBar(m:Desk,goBack:()->Unit) {
    val service by Playback.running.collectAsState()
    val v=m.video
    val pl=service?.engine
    var packs by remember { mutableStateOf(false) }
    TopAppBar(
        title={
            if(v!=null) Column {
                Text(v.title,Modifier.semantics { heading() },style=MaterialTheme.typography.titleMedium,
                    maxLines=1,overflow=TextOverflow.Ellipsis)
                // The bar keeps one height, so with large text the channel line would be cut in half.
                if(v.channelName.isNotBlank() && LocalDensity.current.fontScale<LARGE_TEXT_SCALE) Text(v.channelName,style=MaterialTheme.typography.bodySmall,
                    color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        },
        modifier=Modifier.testTag("watch-top-bar"),
        navigationIcon={
            IconButton(onClick=goBack,modifier=Modifier.buttonSemantics("Quay lại",true,remember { ButtonFocus() },onClick=goBack)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack,contentDescription=null)
            }
        },
        actions={
            if(v!=null && pl!=null) {
                StudySwitch(m.learning) {
                    m.toggleLearning()
                    // A card's sentence owns its cue end independently of the study display mode.
                    if(service?.cardSample==null) service?.continuous()
                }
                BookmarkAction(m,v)
                // While studying, the transcript fills the page; the pack offer moves here so it
                // does not wait below the last caption line.
                if(m.learning && hasPackChoices(m,v)) BarIcon("Tải gói về máy",AppIcons.Download) { packs=true }
            }
        },
        expandedHeight=WATCH_BAR_HEIGHT,
        windowInsets=WindowInsets(0,0,0,0),
        colors=TopAppBarDefaults.topAppBarColors(containerColor=Color.Transparent),
    )
    if(packs && v!=null && pl!=null) AppDialog("Tải về để học offline",{ packs=false },actions={
        StudyButton("Đóng",emphasis=Emphasis.Text) { packs=false }
    }) {
        PackChoices(m,v,pl,framed=false) { packs=false }
    }
}

/** The study switch keeps a short visible label; screen readers hear what a tap will do. */
@Composable private fun StudySwitch(on:Boolean,toggle:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    Row(
        Modifier.buttonSemantics(if(on)"Tắt chế độ Học" else "Bật chế độ Học",true,remember { ButtonFocus() },onClick=toggle)
            .heightIn(min=Dimens.touch).clip(CircleShape).clickable(onClick=toggle).padding(horizontal=4.dp),
        verticalAlignment=Alignment.CenterVertically,
    ) {
        Row(
            Modifier.heightIn(min=32.dp).clip(CircleShape)
                .background(if(on) scheme.secondaryContainer else Color.Transparent)
                .then(if(on) Modifier else Modifier.border(1.dp,scheme.outline,CircleShape))
                .padding(horizontal=12.dp,vertical=4.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(6.dp),
        ) {
            val tint=if(on) scheme.onSecondaryContainer else scheme.primary
            TextIcon(AppIcons.MenuBook,18.dp,tint=tint)
            Text(footerCaption("Học từng câu","Học"),style=MaterialTheme.typography.labelLarge,color=tint)
        }
    }
}

@Composable private fun BarIcon(label:String,icon:ImageVector,tint:Color=MaterialTheme.colorScheme.onSurfaceVariant,onClick:()->Unit) {
    IconButton(onClick=onClick,modifier=Modifier.buttonSemantics(label,true,remember { ButtonFocus() },onClick=onClick)) {
        Icon(icon,contentDescription=null,tint=tint)
    }
}

@Composable private fun BookmarkAction(m:Desk,v:Video) {
    val marks by remember(m) { m.dao.bookmarks() }.collectOnMain(emptyList())
    val marked=marks.any { it.id==v.id }
    BarIcon(if(marked)"Bỏ đánh dấu bài" else "Đánh dấu bài",if(marked) AppIcons.Bookmark else AppIcons.BookmarkBorder,
        if(marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) {
        m.work { if(marked) m.dao.unmark(v.id) else m.dao.bookmark(Bookmark(v.id,v.title)) }
    }
}

/** Whether this lesson plays from a saved pack rather than a stream. */
internal fun Video.inPack()=(video ?: audio)?.startsWith("file:")==true

/** A pack can be offered, or the lesson already plays from one and can return to its source. */
internal fun hasPackChoices(m:Desk,v:Video):Boolean {
    val savedEn="en" in v.savedCaptions
    return v.inPack() || savedEn || packOffer(m,v)
}

// A running transfer is shown, with its cancel button, in the page frame instead.
private fun packOffer(m:Desk,v:Video)=m.activeDownload==null && !v.en?.lines.isNullOrEmpty() && "en" !in v.savedCaptions && !v.inPack()

/** The offline pack section of the lesson, or its dialog when [framed] is false. */
@Composable internal fun PackChoices(m:Desk,v:Video,pl:Player,framed:Boolean=true,chosen:()->Unit={}) {
    if(!hasPackChoices(m,v)) return
    val inPack=v.inPack()
    val savedEn="en" in v.savedCaptions
    val offer=packOffer(m,v)
    val scheme=MaterialTheme.colorScheme
    val body=@Composable {
        Column(Modifier.padding(start=if(framed) 16.dp else 0.dp,end=if(framed) 16.dp else 0.dp,top=if(framed) 16.dp else 0.dp),
            verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(framed) SectionTitle("Tải về để học offline")
            if(inPack) StudyButton(if(v.id==Sample.id)"Mở lại bài mẫu gốc" else "Mở nguồn trực tuyến để chọn gói khác",AppIcons.Autorenew,
                Emphasis.Outlined) { chosen();m.open(v.id,pl.currentPosition,fresh=true) }
            if(savedEn) Text("Chưa thể tải gói mới bằng bản lời EN đã lưu.",style=MaterialTheme.typography.bodyMedium)
            if(offer && "vi" in v.savedCaptions && m.showVi) Text("Gói mới không gồm bản lời VI đã lưu.",style=MaterialTheme.typography.bodyMedium)
        }
        if(offer) {
            val vb=if(!v.split)v.videoBytes else v.videoBytes?.let { size->v.audioBytes?.plus(size) }
            fun estimate(n:Long?)=n?.let { "Ước tính ${byteSize(it,roundUp=true)}" } ?: "Chưa rõ dung lượng"
            Column(if(framed) Modifier else Modifier.padding(horizontal=0.dp)) {
                ListRow("Tải chỉ âm thanh",if(v.audio!=null) estimate(v.audioBytes) else "Nguồn không có luồng âm thanh riêng",
                    AppIcons.Headphones,v.audio!=null,AppIcons.Download) { chosen();m.download("audio") }
                ListRow("Tải video có tiếng",if(v.video!=null) estimate(vb) else "Nguồn không có luồng video",
                    AppIcons.Videocam,v.video!=null,AppIcons.Download) { chosen();m.download("video") }
            }
            Text("Gói tải kèm lời EN để học khi không có mạng.",
                if(framed) Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp) else Modifier,
                style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
        } else if(framed) Spacer(Modifier.height(4.dp))
    }
    if(framed) SectionCard(padding=0.dp) { body() } else body()
}
