package org.openlearntube

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.WidthClass
import org.openlearntube.ui.rememberKeptScrollState

/** Side padding of a top-level page: the design uses 24 on expanded windows and 16 elsewhere. */
@Composable internal fun pagePadding():Dp = if(LocalWidthClass.current==WidthClass.Expanded) 24.dp else Dimens.gutter

/** The top bar title of a destination, with the page's own [actions] at its end. */
@Composable internal fun PageTitle(text:String,actions:@Composable RowScope.()->Unit={}) {
    val expanded=LocalWidthClass.current==WidthClass.Expanded
    Row(Modifier.fillMaxWidth().heightIn(min=Dimens.topBar),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(text,Modifier.weight(1f).semantics { heading() },
            style=if(expanded) MaterialTheme.typography.headlineSmall.copy(fontWeight=FontWeight.SemiBold)
            else MaterialTheme.typography.titleLarge)
        actions()
    }
}

/** A rounded, outlined section card. */
@Composable internal fun SectionCard(modifier:Modifier=Modifier,padding:Dp=16.dp,content:@Composable ColumnScope.()->Unit) {
    val scheme=MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,color=scheme.surfaceContainerLowest,
        border=BorderStroke(1.dp,scheme.outlineVariant)) {
        Column(Modifier.padding(padding),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
    }
}

@Composable internal fun SectionTitle(text:String) =
    Text(text,Modifier.semantics { heading() },style=MaterialTheme.typography.titleMedium)

/**
 * A tappable list row with a tinted icon tile, a title and a supporting line.
 * Screen readers hear the title, then the supporting line, as one button.
 */
@Composable internal fun ListRow(
    title:String,detail:String,icon:ImageVector,enabled:Boolean=true,trailing:ImageVector=AppIcons.ChevronRight,onClick:()->Unit,
) {
    val scheme=MaterialTheme.colorScheme
    // A disabled row keeps its place and text so the learner sees which choice is missing.
    val tone=if(enabled) 1f else .38f
    Row(
        Modifier.fillMaxWidth().buttonSemantics(title,enabled,remember { ButtonFocus() },detail=detail,onClick=onClick)
            .heightIn(min=64.dp).clickable(enabled=enabled,onClick=onClick).padding(horizontal=16.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer.copy(alpha=tone)),contentAlignment=Alignment.Center) {
            Icon(icon,null,Modifier.size(22.dp),tint=scheme.onSecondaryContainer.copy(alpha=tone))
        }
        Column(Modifier.weight(1f)) {
            Text(title,style=MaterialTheme.typography.bodyLarge.copy(fontWeight=FontWeight.SemiBold),color=scheme.onSurface.copy(alpha=tone))
            if(detail.isNotEmpty()) Text(detail,style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant.copy(alpha=tone))
        }
        TextIcon(trailing,24.dp,tint=scheme.onSurfaceVariant.copy(alpha=tone))
    }
}

/** A plain link row: icon, label and chevron. */
@Composable internal fun LinkRow(label:String,icon:ImageVector,onClick:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().buttonSemantics(label,true,remember { ButtonFocus() },onClick=onClick)
            .heightIn(min=52.dp).clip(MaterialTheme.shapes.medium).clickable(onClick=onClick).padding(horizontal=8.dp,vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp),
    ) {
        TextIcon(icon,24.dp,tint=scheme.onSurfaceVariant)
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
        TextIcon(AppIcons.ChevronRight,24.dp,tint=scheme.onSurfaceVariant)
    }
}

/** The page column: scrolls, keeps its offset and limits its width on medium windows. */
@Composable internal fun PageColumn(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    val pad=pagePadding()
    val medium=LocalWidthClass.current==WidthClass.Medium
    Box(modifier.fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
        Column(
            (if(medium) Modifier.widthIn(max=Dimens.secondaryMax) else Modifier).fillMaxWidth()
                .verticalScroll(rememberKeptScrollState()).padding(start=pad,end=pad,bottom=pad),
            verticalArrangement=Arrangement.spacedBy(16.dp),content=content,
        )
    }
}

/**
 * Today: the review summary, the last lesson and shortcuts. Occasional tools live on Settings.
 *
 * [cards] and [due] are null until the database answers, so a full notebook does not flash the
 * empty state on launch.
 */
@Composable internal fun TodayPage(
    m:Desk,history:List<Lesson>,cards:List<Card>?,due:List<Due>?,reviewed:Int,day:Long,openTab:(String)->Unit,
    sitting:ReviewSitting,packs:List<OfflinePack>,
) {
    val expanded=LocalWidthClass.current==WidthClass.Expanded
    Column(Modifier.fillMaxSize()) {
        PageColumn(Modifier.weight(1f)) {
            PageTitle("Hôm nay") {
                HeaderAction("Cài đặt",Icons.Outlined.Settings,labelled=false) { m.navigate("settings") }
            }
            val review=@Composable { ReviewCard(m,cards,due,reviewed,day,sitting) }
            val live=rememberLiveStop()
            // The "Đang mở" strip under every page already returns to the lesson it shows.
            val service by Playback.running.collectAsState()
            val strip=m.video?.takeUnless { service?.sample==true }
            // A pack saved for the streamed lesson is what Continue would open, so the card stays.
            val packWaiting=strip?.takeUnless { it.inPack() }?.let { v -> packs.any { it.source==v.id } }==true
            // Continue opens the lesson without its sentence cue, so a paused loop keeps the card too.
            val cue=service?.cuePlayback!=null
            val resume=@Composable {
                history.firstOrNull()?.takeUnless { resumeRepeatsStrip(it.id,strip?.id,live,packWaiting,cue) }?.let { ResumeCard(m,it,live) }
            }
            val shortcuts=@Composable { Shortcuts(m,cards,openTab) }
            if(expanded) Row(horizontalArrangement=Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(16.dp)) { review();resume() }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(16.dp)) { shortcuts() }
            } else { review();resume();shortcuts() }
        }
    }
}

@Composable private fun ReviewCard(m:Desk,cards:List<Card>?,due:List<Due>?,reviewed:Int,day:Long,sitting:ReviewSitting) = SectionCard {
    SectionTitle("Ôn tập hôm nay")
    when {
        cards==null || due==null -> Unit
        cards.isEmpty() -> {
            Text("Sổ từ đang trống. Mở một bài, chạm vào một từ trong phụ đề rồi lưu từ đầu tiên.",
                style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            StudyButton("Học thử bài mẫu",AppIcons.MenuBook,Emphasis.Filled,modifier=Modifier.fillMaxWidth()) {
                m.open(Sample.id,fresh=true)
            }
        }
        else -> {
            val fresh=cards.count { it.createdDay==day }
            Stats(due.size,reviewed,fresh)
            // PRD: with nothing due, Today reports the day as done instead of offering a review. A card forgotten in
            // today's sitting still counts as work left until the learner recalls it.
            val next=remember(cards,due,sitting.on(day)) { sitting.on(day).turn(due,cards.mapTo(HashSet()) { it.id }) }
            if(next==null) InlineBanner("Đã hết thẻ đến hạn.",AppIcons.EventAvailable)
            else StudyButton(if(next.repeat) "Ôn lại thẻ vừa quên" else "Ôn thẻ đến hạn",AppIcons.Style,Emphasis.Filled,
                modifier=Modifier.fillMaxWidth()) { m.navigate("review") }
        }
    }
}

/** Three counters read as one sentence by screen readers. */
@Composable private fun Stats(due:Int,reviewed:Int,fresh:Int) {
    val summary="$due thẻ đến hạn · $reviewed lượt đã ôn · $fresh thẻ mới hôm nay"
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { text=AnnotatedString(summary) },horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        listOf(due to "Thẻ đến hạn",reviewed to "Lượt đã ôn",fresh to "Thẻ mới hôm nay").forEach { (value,label) ->
            Column(Modifier.weight(1f)) {
                Text("$value",style=MaterialTheme.typography.headlineMedium.copy(fontSize=30.sp,fontWeight=FontWeight.SemiBold))
                Text(label,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable private fun ResumeCard(m:Desk,lesson:Lesson,live:LiveStop?) = SectionCard {
    SectionTitle("Tiếp tục bài gần nhất")
    val about=@Composable { mod:Modifier ->
        Column(mod) {
            Text(lesson.title,style=MaterialTheme.typography.bodyLarge.copy(fontWeight=FontWeight.SemiBold),maxLines=2,overflow=TextOverflow.Ellipsis)
            // Lessons store the stop position only; the length is known once the source opens. The lesson
            // in the player reports where it is now, and whether it is still playing.
            Text(resumeLine(lesson.id,lesson.position,live),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val resume=@Composable { StudyButton("Tiếp tục",Icons.Filled.PlayArrow,Emphasis.Tonal,semantic="Tiếp tục: ${lesson.title}") { m.open(lesson.id) } }
    // The button sits beside the lesson instead of on a row of its own; large text needs the width for the title.
    if(LocalDensity.current.fontScale<LARGE_TEXT_SCALE) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        about(Modifier.weight(1f))
        resume()
    } else { about(Modifier); resume() }
}

@Composable private fun Shortcuts(m:Desk,cards:List<Card>?,openTab:(String)->Unit) =
    SectionCard(padding=0.dp) {
        Column(Modifier.padding(vertical=8.dp)) {
            // A new learner first needs a source of videos: followed channels or a search.
            val empty=cards?.isEmpty()==true
            if(empty) ListRow("Theo dõi kênh YouTube","Video mới của kênh sẽ hiện ở tab Kênh.",AppIcons.Subscriptions) { openTab("channels") }
            if(empty) ListRow("Tìm video","Tìm bằng từ khóa hoặc dán liên kết YouTube.",Icons.Outlined.Search) { openTab("search") }
            ListRow("Quiz từ sổ từ",if(empty) "Cần lưu ít nhất một từ trước." else "Điền từ hoặc chọn nghĩa. Không đổi lịch ôn.",
                AppIcons.HelpOutline) { m.navigate("quiz") }
            if(!empty) ListRow("Học thử bài mẫu","Có sẵn trong máy, không cần mạng.",AppIcons.MenuBook) {
                m.open(Sample.id,fresh=true)
            }
        }
    }

/** Pages with their own single task, where a paused lesson's strip would take room from it. */
private val focusPages=setOf("review","quiz","settings")+settingsPages

/**
 * The open lesson under every page but the player, so leaving the player while it plays keeps a
 * way to pause it and to go back. A card's sentence heard in place leaves no lesson to show.
 */
@Composable internal fun MiniPlayer(m:Desk) {
    val service by Playback.running.collectAsState()
    val video=m.video ?: return
    if(service?.sample==true) return
    // Typing on Search needs the room above the keyboard more than the strip does.
    val density=LocalDensity.current
    if(WindowInsets.ime.getBottom(density)>WindowInsets.navigationBars.getBottom(density)) return
    val scheme=MaterialTheme.colorScheme
    // The player loads a lesson after Desk opens it, so follow the loaded source rather than read it once.
    val loaded by Playback.activeSource.collectAsState()
    val engine=service?.takeIf { loaded?.id==video.id }?.engine
    val pause=rememberOffersPause(engine)
    // On a focused page a paused lesson is only in the way; while it plays, the strip is how to pause it.
    if(m.page in focusPages && !(engine!=null && pause)) return
    val canPlay=rememberCanTogglePlay(m,engine)
    var position by remember(video.id,engine) { mutableLongStateOf(engine?.let { runCatching { it.currentPosition }.getOrNull() } ?: -1L) }
    LaunchedEffect(video.id,engine) {
        while(true) {
            position=engine?.let { runCatching { it.currentPosition }.getOrNull() } ?: -1L
            delay(1000)
        }
    }
    Surface(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),shape=MaterialTheme.shapes.large,
        color=scheme.inverseSurface,contentColor=scheme.inverseOnSurface) {
        Row(Modifier.padding(start=16.dp,end=4.dp,top=6.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            Column(Modifier.weight(1f)) {
                // The state and place go on the short label line, so a long title cannot push them out of view.
                Text(stripLine(position,engine!=null && pause),style=MaterialTheme.typography.labelSmall)
                Text(video.title,
                    style=MaterialTheme.typography.bodyMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            CompositionLocalProvider(LocalContentColor provides scheme.inversePrimary) {
                if(engine!=null) StripIcon(if(pause) PAUSE_LABEL else PLAY_LABEL,if(pause) AppIcons.Pause else Icons.Filled.PlayArrow,pause || canPlay) {
                    m.togglePlay(engine)
                }
                InlineAction("Về trình phát",Icons.AutoMirrored.Outlined.ArrowForward) { m.returnToPlayer() }
            }
        }
    }
}

/** A 48dp icon button in the surrounding content colour, for the dark strip. */
@Composable private fun StripIcon(label:String,icon:ImageVector,enabled:Boolean,onClick:()->Unit) {
    val color=LocalContentColor.current
    Box(
        Modifier.buttonSemantics(label,enabled,remember { ButtonFocus() },onClick=onClick)
            .size(Dimens.touch).clip(CircleShape).clickable(enabled=enabled,onClick=onClick),
        contentAlignment=Alignment.Center,
    ) { TextIcon(icon,24.dp,tint=if(enabled) color else color.copy(alpha=.38f)) }
}

/** A text button drawn in the surrounding content colour, for banners and the dark strip. */
@Composable internal fun InlineAction(label:String,icon:ImageVector?=null,onClick:()->Unit) {
    val color=LocalContentColor.current
    Row(
        Modifier.buttonSemantics(label,true,remember { ButtonFocus() },onClick=onClick)
            .heightIn(min=Dimens.touch).widthIn(min=Dimens.touch).clip(RoundedCornerShape(20.dp))
            .clickable(onClick=onClick).padding(horizontal=12.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterHorizontally),
    ) {
        Text(label,style=MaterialTheme.typography.labelLarge,color=color)
        if(icon!=null) TextIcon(icon,18.dp,tint=color)
    }
}

/**
 * The shared status banner under the top bar. Failures use the error colours; a retry is
 * offered only when the request may be sent again.
 */
@Composable internal fun StatusBanner(
    text:String,error:Boolean,offline:Boolean,retry:(()->Unit)?,dismiss:()->Unit,modifier:Modifier=Modifier,elevation:Dp=0.dp,heading:String?=null,
) {
    val scheme=MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,shadowElevation=elevation,
        color=if(error) scheme.errorContainer else scheme.secondaryContainer,
        contentColor=if(error) scheme.onErrorContainer else scheme.onSecondaryContainer) {
        val icon=@Composable { TextIcon(when { offline -> AppIcons.WifiOff; error -> AppIcons.ErrorOutline; else -> Icons.Outlined.Info },20.dp) }
        val actions=@Composable {
            if(retry!=null) CompositionLocalProvider(LocalContentColor provides if(error) scheme.error else scheme.primary) {
                InlineAction("Thử lại",onClick=retry)
            }
            InlineAction("Đóng",onClick=dismiss)
        }
        val description=@Composable {
            Column {
                if(heading!=null) Text(heading,style=MaterialTheme.typography.titleSmall)
                Text(text,style=MaterialTheme.typography.bodyMedium)
            }
        }
        // Wider windows keep the actions on the message's own line; a phone gives the words the width.
        if(LocalWidthClass.current!=WidthClass.Compact && LocalDensity.current.fontScale<LARGE_TEXT_SCALE)
            Row(Modifier.padding(start=12.dp,end=4.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                icon()
                Box(Modifier.weight(1f).padding(vertical=10.dp)) { description() }
                Row { actions() }
            }
        else Column(Modifier.padding(start=12.dp,end=4.dp,top=10.dp)) {
            Row(Modifier.padding(end=8.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                icon()
                Box(Modifier.weight(1f)) { description() }
            }
            Row(Modifier.align(Alignment.End)) { actions() }
        }
    }
}

/** Search: the query field, its note, and the loading, result, empty and offline states. */
@Composable internal fun SearchPage(m:Desk,finishSearchInput:()->Unit,openTab:(String)->Unit) {
    val expanded=LocalWidthClass.current==WidthClass.Expanded
    val submit={ finishSearchInput();m.search() }
    PageColumn {
        PageTitle("Tìm video")
        Column(Modifier.widthIn(max=Dimens.secondaryMax),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            // Where the field still has room beside it, the button sits at its end instead of on a row of its own.
            FieldWithButton(fillBelow=true,field={
                OutlinedTextField(m.query,{ m.query=it },Modifier.fillMaxWidth(),
                    label={ Text("Từ khóa hoặc liên kết YouTube") },
                    leadingIcon={ Icon(Icons.Outlined.Search,null) },
                    singleLine=true,shape=MaterialTheme.shapes.medium,
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                    keyboardActions=KeyboardActions(onSearch={ if(!m.busy) submit() }))
            },button={
                StudyButton("Tìm hoặc mở",Icons.Outlined.Search,if(m.busy) Emphasis.Outlined else Emphasis.Filled,
                    enabled=!m.busy,onClick=submit)
            })
            Text("Tìm, mở và tải video trực tuyến sẽ kết nối với nhà cung cấp. Không cần tài khoản.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            m.searching -> {
                Text("Đang tìm…",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                repeat(4) { SkeletonRow() }
            }
            m.hits.isNotEmpty() || m.channelHits.isNotEmpty() -> {
                SearchChannels(m,m.channelHits,finishSearchInput)
                if(m.hits.isNotEmpty()) SectionTitle("Kết quả")
                val columns=if(expanded) 2 else 1
                Column {
                    m.hits.chunked(columns).forEach { row ->
                        Row(horizontalArrangement=Arrangement.spacedBy(32.dp)) {
                            row.forEach { hit -> Box(Modifier.weight(1f)) { ResultRow(hit) { finishSearchInput();m.open(hit.id) } } }
                            repeat(columns-row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            m.noHits && !m.busy -> EmptyState(Icons.Outlined.Search,NO_HITS,
                "Thử từ khóa tiếng Anh ngắn hơn hoặc dán liên kết YouTube của bài.")
            // The banner above names the failure and holds the retry; this explains what still works.
            m.offline && m.retry!=null -> EmptyState(AppIcons.WifiOff,"Thiết bị không có kết nối mạng.",
                "Tìm video cần mạng. Gói đã tải, sổ từ và bài mẫu vẫn dùng được.") {
                StudyButton("Mở Thư viện",AppIcons.Folder,Emphasis.Tonal) { openTab("library") }
            }
            // Idle, with nothing found or failed yet: say what the field takes. Hidden while a link opens.
            !m.busy -> SearchTips { topic -> m.query=topic;submit() }
        }
    }
}

/** Example topics a first search can start from; each one searches as typed. */
internal val SEARCH_TOPICS=listOf("travel vlog","cooking","job interview")

/** Before any search: what the field accepts, and a few topics to try. */
@Composable private fun SearchTips(search:(String)->Unit) =
    EmptyState(Icons.Outlined.Search,"Gõ một chủ đề hoặc dán liên kết",
        "Gõ chủ đề bằng tiếng Anh để tìm video. Dán liên kết video YouTube để mở bài ngay, "+
            "hoặc liên kết kênh để theo dõi kênh đó. Thử một chủ đề:") {
        SEARCH_TOPICS.forEach { topic -> StudyButton(topic,emphasis=Emphasis.Tonal) { search(topic) } }
    }

/** Length in the result list: m:ss, or h:mm:ss for long videos. */
internal fun duration(seconds:Long):String =
    if(seconds>=3600) "%d:%02d:%02d".format(seconds/3600,seconds/60%60,seconds%60) else "%d:%02d".format(seconds/60,seconds%60)

/** One search result. No thumbnail is fetched, so browsing results sends no image requests. */
@Composable private fun ResultRow(hit:Hit,onClick:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    val detail=listOfNotNull(hit.channel.takeIf { it.isNotBlank() },hit.seconds.takeIf { it>0 }?.let(::duration)).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().buttonSemantics(hit.title,true,remember { ButtonFocus() },detail=detail,onClick=onClick)
            .heightIn(min=84.dp).clip(MaterialTheme.shapes.medium).clickable(onClick=onClick).padding(vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(120.dp,68.dp).clip(MaterialTheme.shapes.medium).background(scheme.inverseSurface),contentAlignment=Alignment.Center) {
            Icon(AppIcons.Videocam,null,tint=scheme.inverseOnSurface)
        }
        Column(Modifier.weight(1f)) {
            Text(hit.title,style=MaterialTheme.typography.titleSmall.copy(fontSize=15.sp),maxLines=2,overflow=TextOverflow.Ellipsis)
            if(detail.isNotEmpty()) Text(detail,style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant,
                maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable private fun SkeletonRow() {
    val block=MaterialTheme.colorScheme.surfaceContainerHigh
    Row(Modifier.fillMaxWidth().heightIn(min=84.dp).clearAndSetSemantics { },verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(120.dp,68.dp).clip(MaterialTheme.shapes.medium).background(block))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth(.9f).height(14.dp).clip(CircleShape).background(block))
            Box(Modifier.fillMaxWidth(.5f).height(12.dp).clip(CircleShape).background(block))
        }
    }
}
