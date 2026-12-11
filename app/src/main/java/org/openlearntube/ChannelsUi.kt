package org.openlearntube

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.WidthClass

/** How long ago an upload was published, in the words the listing itself uses; null when unknown. */
internal fun ago(published:Long,approximate:Boolean,now:Long):String? {
    if(published<=FeedMerge.MISSING) return null
    val hours=(now-published).coerceAtLeast(0)/3_600_000
    val days=hours/24
    val counted=when {
        hours<1 -> return "vừa xong"
        hours<24 -> "$hours giờ trước"
        days<2 -> return if(approximate) "khoảng 1 ngày trước" else "hôm qua"
        days<7 -> "$days ngày trước"
        days<30 -> "${days/7} tuần trước"
        days<365 -> "${days/30} tháng trước"
        else -> "${days/365} năm trước"
    }
    return if(approximate) "khoảng $counted" else counted
}

/** The short caption mark of an upload; null while nothing is known. */
internal fun captionLabel(state:CaptionState)=when(state) {
    CaptionState.EN_MANUAL -> "Phụ đề gốc"
    CaptionState.EN_AUTO -> "Phụ đề tự động"
    CaptionState.NO_EN -> "Không có phụ đề EN"
    CaptionState.UNKNOWN -> null
}

/** What screen readers hear about an upload's captions, including the unknown state. */
private fun captionSpoken(state:CaptionState)=when(state) {
    CaptionState.EN_MANUAL -> "có phụ đề tiếng Anh gốc"
    CaptionState.EN_AUTO -> "có phụ đề tiếng Anh tự động"
    CaptionState.NO_EN -> "không có phụ đề tiếng Anh"
    CaptionState.UNKNOWN -> "chưa rõ phụ đề tiếng Anh"
}

private fun markLabel(mark:StudyMark)=when(mark) {
    StudyMark.STUDIED -> "Đã học"
    StudyMark.OPENED -> "Đã mở"
    StudyMark.NONE -> null
}

private const val IMPORT_HINT="Nhập subscriptions.csv từ Google Takeout hoặc tệp JSON xuất từ NewPipe. Ứng dụng chỉ đọc tệp bạn chọn."
private const val PROBE_BATCH=AutoProbe.BATCH
/** The window height, at normal text size, below which the feed header would leave the two lists too little room. */
private val TWO_COLUMN_MIN_HEIGHT=560.dp

/** Videos opened in this app and videos with saved words, for the marks in the lists. */
@Composable private fun studyMarks(history:List<Lesson>,cards:List<Card>):Pair<Set<String>,Set<String>> {
    val opened=remember(history) { history.mapTo(HashSet()) { it.id } }
    val studied=remember(cards) { cards.mapTo(HashSet()) { it.source } }
    return opened to studied
}

/**
 * "Kênh của tôi": new uploads of every followed channel, newest first, and the channel list.
 * Expanded windows show both side by side; smaller ones switch between them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ChannelsPage(m:Desk,history:List<Lesson>,cards:List<Card>) {
    val board=m.channels
    val channels by remember(board) { board.dao.channels() }.collectOnMain(null)
    val feed by remember(board) { board.dao.feed() }.collectOnMain(null)
    val (opened,studied)=studyMarks(history,cards)
    val expanded=LocalWidthClass.current==WidthClass.Expanded
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val resolver=LocalContext.current.contentResolver
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null && uri.scheme=="content") board.import { resolver.openInputStream(uri) }
    }
    val pickFile={ picker.launch(arrayOf("text/csv","text/comma-separated-values","text/plain","application/json","application/octet-stream")) }
    val now=rememberMinuteClock()
    val shown=feed.orEmpty().let { rows ->
        if(board.captionsOnly) rows.filter { CaptionState.of(it.video.captions).hasEnglish } else rows
    }
    val unknown=feed.orEmpty().filter { CaptionState.of(it.video.captions)==CaptionState.UNKNOWN }
    val unknownIds=remember(unknown) { unknown.map { it.video.id } }
    // With the filter on, new uploads of unknown captions are checked without a tap, a bounded few at a time.
    LaunchedEffect(board.captionsOnly,board.work,unknownIds) { board.autoProbe(unknownIds) }
    val pad=pagePadding()

    val feedItems:LazyListScope.()->Unit={
        when {
            channels==null || feed==null -> Unit
            channels!!.isEmpty() -> item(key="no-channels") {
                EmptyState(AppIcons.Subscriptions,"Chưa theo dõi kênh nào",
                    "Bấm Thêm kênh để dán liên kết kênh, @handle hoặc mã UC, hoặc Nhập danh sách. $IMPORT_HINT")
            }
            feed!!.isEmpty() -> item(key="no-videos") {
                EmptyState(AppIcons.Autorenew,"Chưa có video nào được lưu",
                    "Kéo xuống hoặc bấm Làm mới để tải video mới từ ${channels!!.size} kênh.")
            }
            shown.isEmpty() -> item(key="no-english") {
                EmptyState(AppIcons.ClosedCaption,"Chưa có video nào được biết là có phụ đề tiếng Anh",
                    "Ứng dụng tự kiểm tra phụ đề của một số video mới nhất. Bấm Kiểm tra phụ đề để kiểm tra thêm, hoặc mở một video.")
            }
            else -> items(shown,key={ it.video.id }) { row ->
                VideoRow(row,studyMark(row.video.id,opened,studied),now,row.video.id in board.probing,!board.busy,
                    thumbnails=m.thumbnails,onProbe={ board.probe(listOf(row.video.id)) }) { m.open(row.video.id) }
            }
        }
    }
    // Beside the feed, the feed column already explains an empty list.
    val channelItems:LazyListScope.(Boolean)->Unit={ besideFeed ->
        val list=channels.orEmpty()
        if(list.isEmpty() && channels!=null && !besideFeed) item(key="no-channels-list") {
            EmptyState(AppIcons.Subscriptions,"Chưa theo dõi kênh nào",IMPORT_HINT)
        }
        items(list,key={ "channel-"+it.id }) { c -> ChannelRow(c,now) { m.openChannel(c.id) } }
    }

    PullToRefreshBox(board.refreshing,{ board.refresh() },Modifier.fillMaxSize()) {
        // The caption filter belongs to the uploads, so it goes when only the channel list shows.
        val header:@Composable (Boolean)->Unit={ feedShown ->
            ChannelsHeader(m,channels?.size ?: 0,channels?.isEmpty()==true,feedShown,unknown.take(PROBE_BATCH).map { it.video.id },
                onAdd={ adding=true },onImport=pickFile)
        }
        // The two lists sit under a fixed header, so they need height left over; short windows scroll everything.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val twoColumns=expanded && maxHeight>=TWO_COLUMN_MIN_HEIGHT*LocalDensity.current.fontScale.coerceAtLeast(1f)
            if(twoColumns) Column(Modifier.fillMaxSize().padding(horizontal=pad)) {
                header(true)
                Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
                    LazyColumn(Modifier.weight(.36f).fillMaxHeight(),contentPadding=PaddingValues(bottom=pad)) {
                        item(key="channels-title") { ColumnTitle("Kênh đang theo dõi (${channels?.size ?: 0})") }
                        channelItems(true)
                    }
                    LazyColumn(Modifier.weight(.64f).fillMaxHeight(),contentPadding=PaddingValues(bottom=pad)) {
                        item(key="feed-title") { ColumnTitle("Video mới") }
                        feedItems()
                    }
                }
            } else LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(start=pad,end=pad,bottom=pad)) {
                item(key="header") { header(tab==0) }
                item(key="tabs") {
                    SegmentedButtons("Xem danh sách",listOf("Video mới","Kênh (${channels?.size ?: 0})"),tab,
                        Modifier.padding(vertical=8.dp)) { tab=it }
                }
                if(tab==0) feedItems() else channelItems(false)
            }
        }
    }
    if(adding) AddChannelDialog(board.busy,{ adding=false },m::followThenOpen)
    m.sharedChannel?.let { link ->
        ConfirmDialog("Theo dõi kênh được chia sẻ?",
            "Một ứng dụng khác vừa chia sẻ liên kết kênh này. Theo dõi sẽ lưu kênh trên máy này và tải danh sách video mới của kênh.",
            "Theo dõi",destructive=false,onConfirm=m::followSharedChannel,onDismiss=m::dismissSharedChannel,detail=link)
    }
}

@Composable private fun ColumnTitle(text:String) =
    Box(Modifier.fillMaxWidth().heightIn(min=Dimens.touch),contentAlignment=Alignment.CenterStart) { SectionTitle(text) }

/**
 * The title with its three actions on the same row, the shared status and the caption filter. The
 * explanation shows only before any channel is followed; after that the list speaks for itself.
 */
@Composable private fun ChannelsHeader(m:Desk,count:Int,none:Boolean,filter:Boolean,unknown:List<String>,onAdd:()->Unit,onImport:()->Unit) {
    val board=m.channels
    val scheme=MaterialTheme.colorScheme
    Column(verticalArrangement=Arrangement.spacedBy(12.dp),modifier=Modifier.padding(bottom=8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Labels for all three on wide windows; Thêm kênh keeps its label as long as it fits.
            val all=labelledHeaderActions(maxWidth,640.dp)
            val add=all || labelledHeaderActions(maxWidth,400.dp)
            PageTitle("Kênh của tôi") {
                HeaderAction("Làm mới",AppIcons.Autorenew,all,enabled=!board.busy && count>0,emphasis=Emphasis.Tonal) { board.refresh() }
                HeaderAction("Nhập danh sách",AppIcons.Folder,all,enabled=!board.busy,semantic="Nhập danh sách kênh từ tệp",onClick=onImport)
                HeaderAction("Thêm kênh",Icons.Outlined.Add,add,enabled=!board.busy,emphasis=Emphasis.Filled,onClick=onAdd)
            }
        }
        if(none) Text("Video mới từ các kênh bạn theo dõi. Danh sách chỉ lưu trên máy này, không cần tài khoản. Ứng dụng kết nối nguồn khi bạn làm mới, khi tải ảnh video và khi kiểm tra phụ đề lúc bật lọc.",
            style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
        BoardProgress(board)
        board.status?.let { s -> StatusBanner(s.text,s.error,s.offline,s.retry,board::dismiss) }
        if(filter) CaptionFilter(board.captionsOnly) { board.captionsOnly=it }
        if(filter && board.captionsOnly && unknown.isNotEmpty()) Row(verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Một số video chưa rõ phụ đề.",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
            StudyButton("Kiểm tra phụ đề",AppIcons.ClosedCaption,Emphasis.Outlined,enabled=!board.busy,
                semantic="Kiểm tra phụ đề của ${unknown.size} video mới nhất chưa rõ") { board.probe(unknown) }
        }
    }
}

/** A thin bar and a line naming the running task; the pull indicator covers a refresh. */
@Composable private fun BoardProgress(board:ChannelBoard) {
    val text=when(board.work) {
        BoardWork.FOLLOW -> "Đang theo dõi kênh…"
        BoardWork.IMPORT -> "Đang đọc danh sách kênh…"
        BoardWork.REFRESH -> "Đang làm mới danh sách video…"
        BoardWork.PROBE -> if(board.background) "Đang tự kiểm tra phụ đề video mới…" else "Đang kiểm tra phụ đề…"
        null -> return
    }
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(text,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun CaptionFilter(on:Boolean,set:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=Dimens.touch).clip(MaterialTheme.shapes.medium)
        .toggleable(on,role=Role.Switch,onValueChange=set).padding(horizontal=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Chỉ video có phụ đề tiếng Anh",Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
        Switch(on,onCheckedChange=null)
    }
}

/** A small read-only tag in a list row. */
@Composable private fun Tag(text:String,strong:Boolean) {
    val scheme=MaterialTheme.colorScheme
    Surface(shape=RoundedCornerShape(8.dp),color=if(strong) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        contentColor=if(strong) scheme.onSecondaryContainer else scheme.onSurfaceVariant) {
        Text(text,Modifier.padding(horizontal=8.dp,vertical=2.dp),style=MaterialTheme.typography.labelMedium)
    }
}

/**
 * One cached upload with its image, fetched once and kept on disk ([Thumbnails]). Screen readers
 * hear the title, then the channel, length, date, caption state and study mark, as one button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun VideoRow(row:FeedRow,mark:StudyMark,now:Long,probing:Boolean,canProbe:Boolean,
                                  showChannel:Boolean=true,thumbnails:Thumbnails?=null,onProbe:()->Unit,onOpen:()->Unit) {
    val v=row.video
    val scheme=MaterialTheme.colorScheme
    val captions=CaptionState.of(v.captions)
    val facts=listOfNotNull(row.channelName.takeIf { showChannel && it.isNotBlank() },v.seconds.takeIf { it>0 }?.let(::duration),
        ago(v.published,v.approximate,now))
    val spoken=(facts+captionSpoken(captions)+listOfNotNull(markLabel(mark)?.lowercase())).joinToString(", ")
    val large=LocalDensity.current.fontScale>=LARGE_TEXT_SCALE
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).buttonSemantics(v.title,true,remember { ButtonFocus() },detail=spoken,onClick=onOpen)
                .heightIn(min=84.dp).clip(MaterialTheme.shapes.medium).clickable(onClick=onOpen).padding(vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp),
        ) {
            if(!large) VideoThumbnail(v.id,thumbnails)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(v.title,style=MaterialTheme.typography.titleSmall.copy(fontSize=15.sp),maxLines=if(large) 4 else 2,overflow=TextOverflow.Ellipsis)
                if(facts.isNotEmpty()) Text(facts.joinToString(" · "),style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
                val tags=listOfNotNull(captionLabel(captions)?.let { it to captions.hasEnglish },markLabel(mark)?.let { it to true })
                if(tags.isNotEmpty()) FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    tags.forEach { (text,strong) -> Tag(text,strong) }
                }
            }
        }
        if(captions==CaptionState.UNKNOWN) {
            val label="Kiểm tra phụ đề tiếng Anh: ${v.title}"
            Box(Modifier.size(Dimens.touch).buttonSemantics(label,canProbe && !probing,remember { ButtonFocus() },onClick=onProbe)
                .clip(RoundedCornerShape(50)).clickable(enabled=canProbe && !probing,onClick=onProbe),contentAlignment=Alignment.Center) {
                if(probing) CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
                else Icon(AppIcons.ClosedCaption,null,tint=if(canProbe) scheme.primary else scheme.onSurface.copy(alpha=.38f))
            }
        }
    }
}

private fun channelDetail(c:Channel,now:Long)=when {
    c.problem==ChannelProblem.UNAVAILABLE -> "Không khả dụng ở lần làm mới trước"
    c.refreshed==null -> "Chưa tải video"
    else -> "Làm mới ${ago(c.refreshed,false,now) ?: "trước đây"}"
}

@Composable private fun ChannelRow(c:Channel,now:Long,onClick:()->Unit) =
    ListRow(c.name,channelDetail(c,now),AppIcons.Subscriptions,onClick=onClick)

/**
 * The bar of a channel page: back, the channel's name and handle, refresh and unfollow, on one row
 * instead of a bar with only the back button above three more rows.
 */
@Composable internal fun ChannelTopBar(m:Desk,goBack:()->Unit) {
    val board=m.channels
    val channels by remember(board) { board.dao.channels() }.collectOnMain(null)
    val channel=channels?.firstOrNull { it.id==m.channelId }
    val now=rememberMinuteClock()
    val large=LocalDensity.current.fontScale>=LARGE_TEXT_SCALE
    var confirm by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labelled=labelledHeaderActions(maxWidth,600.dp)
        Row(Modifier.fillMaxWidth().heightIn(min=Dimens.topBar).padding(start=4.dp,end=8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            IconButton(onClick=goBack,modifier=Modifier.buttonSemantics("Quay lại",true,remember { ButtonFocus() },onClick=goBack)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack,contentDescription=null)
            }
            if(channel==null) return@Row
            Column(Modifier.weight(1f).padding(start=4.dp)) {
                Text(channel.name,Modifier.semantics { heading() },style=MaterialTheme.typography.titleLarge,
                    maxLines=if(large) 2 else 1,overflow=TextOverflow.Ellipsis)
                Text(listOfNotNull(channel.handle?.let { "@$it" },channelDetail(channel,now)).joinToString(" · "),
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines=if(large) 2 else 1,overflow=TextOverflow.Ellipsis)
            }
            HeaderAction("Làm mới kênh này",AppIcons.Autorenew,labelled,enabled=!board.busy,emphasis=Emphasis.Tonal) {
                board.refresh(listOf(channel.id))
            }
            HeaderAction("Bỏ theo dõi",AppIcons.DeleteOutline,labelled,semantic="Bỏ theo dõi ${channel.name}",danger=true) { confirm=true }
        }
    }
    if(confirm && channel!=null) ConfirmDialog("Bỏ theo dõi kênh?",
        "Danh sách video đã lưu của ${channel.name} sẽ bị xóa khỏi máy này. Sổ từ, lịch sử học và gói đã tải không thay đổi.",
        "Bỏ theo dõi",destructive=true,onConfirm={ confirm=false; board.unfollow(channel); m.back() },onDismiss={ confirm=false })
}

/** The uploads of one followed channel; its bar ([ChannelTopBar]) holds refresh and unfollow. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ChannelPage(m:Desk,history:List<Lesson>,cards:List<Card>) {
    val board=m.channels
    val id=m.channelId
    val channels by remember(board) { board.dao.channels() }.collectOnMain(null)
    val uploads by remember(board,id) { if(id==null) kotlinx.coroutines.flow.flowOf(emptyList()) else board.dao.uploads(id) }.collectOnMain(null)
    val (opened,studied)=studyMarks(history,cards)
    val channel=channels?.firstOrNull { it.id==id }
    val expanded=LocalWidthClass.current==WidthClass.Expanded
    val pad=pagePadding()
    val now=rememberMinuteClock()
    if(channels==null) return
    if(channel==null) {
        PageColumn {
            EmptyState(AppIcons.Subscriptions,"Bạn không còn theo dõi kênh này","Các kênh đang theo dõi nằm ở trang Kênh.") {
                StudyButton("Mở trang Kênh",AppIcons.Subscriptions,Emphasis.Tonal) { m.navigate("channels") }
            }
        }
        return
    }
    PullToRefreshBox(board.refreshing,{ board.refresh(listOf(channel.id)) },Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(start=pad,end=pad,bottom=pad)) {
            item(key="header") {
                Column(verticalArrangement=Arrangement.spacedBy(12.dp),modifier=Modifier.padding(bottom=8.dp)) {
                    BoardProgress(board)
                    board.status?.let { s -> StatusBanner(s.text,s.error,s.offline,s.retry,board::dismiss) }
                }
            }
            val list=uploads.orEmpty()
            if(uploads!=null && list.isEmpty()) item(key="empty") {
                EmptyState(AppIcons.Autorenew,"Chưa có video nào được lưu","Kéo xuống hoặc bấm Làm mới kênh này để tải video mới.")
            }
            val columns=if(expanded) 2 else 1
            items(list.chunked(columns),key={ it.first().video.id }) { pair ->
                Row(horizontalArrangement=Arrangement.spacedBy(32.dp)) {
                    pair.forEach { row ->
                        Box(Modifier.weight(1f)) {
                            VideoRow(row,studyMark(row.video.id,opened,studied),now,row.video.id in board.probing,!board.busy,
                                showChannel=false,thumbnails=m.thumbnails,onProbe={ board.probe(listOf(row.video.id)) }) { m.open(row.video.id) }
                        }
                    }
                    repeat(columns-pair.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Follows a channel from a pasted link, @handle or UC ID. */
@Composable private fun AddChannelDialog(busy:Boolean,dismiss:()->Unit,follow:(String)->Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }
    val submit={
        if(ChannelRef.parse(text)==null) wrong=true
        else if(follow(text)) dismiss()
    }
    AppDialog("Thêm kênh",dismiss,actions={
        StudyButton("Hủy",emphasis=Emphasis.Text,onClick=dismiss)
        StudyButton("Theo dõi",emphasis=Emphasis.Filled,enabled=text.isNotBlank() && !busy,onClick=submit)
    }) {
        OutlinedTextField(text,{ text=it; wrong=false },Modifier.fillMaxWidth(),
            label={ Text("Liên kết kênh, @handle hoặc mã UC") },
            isError=wrong,
            supportingText={ Text(if(wrong) ChannelBoard.NOT_A_CHANNEL else "Ví dụ: youtube.com/@bbclearningenglish") },
            singleLine=true,shape=MaterialTheme.shapes.medium,
            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
            keyboardActions=KeyboardActions(onDone={ if(text.isNotBlank() && !busy) submit() }))
    }
}

/** The followed channel IDs, for follow buttons outside the channel pages. */
@Composable private fun followedIds(board:ChannelBoard):Set<String> {
    val channels by remember(board) { board.dao.channels() }.collectOnMain(emptyList())
    return remember(channels) { channels.mapTo(HashSet()) { it.id } }
}

/** The channel of the open video, with a button to follow it or open its uploads. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun VideoChannel(m:Desk,v:Video) {
    val id=v.channelId ?: return
    val name=v.channelName.ifBlank { "kênh này" }
    val followed=id in followedIds(m.channels)
    // A flow row moves the button under a long name or large text instead of squeezing either.
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(v.channelName.ifBlank { "Kênh của video" },Modifier.align(Alignment.CenterVertically),style=MaterialTheme.typography.bodyMedium,
            color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(followed) StudyButton("Mở kênh",AppIcons.Subscriptions,Emphasis.Text,semantic="Đang theo dõi $name. Mở kênh") { m.openChannel(id) }
        else StudyButton("Theo dõi kênh này",Icons.Outlined.Add,Emphasis.Tonal,enabled=!m.channels.busy,
            semantic="Theo dõi kênh $name") { m.followChannel(id,v.channelName) }
    }
}

/** Channels among the search results; following one keeps it on this device only. */
@Composable internal fun SearchChannels(m:Desk,hits:List<ChannelHit>,before:()->Unit) {
    if(hits.isEmpty()) return
    val followed=followedIds(m.channels)
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        SectionTitle("Kênh")
        hits.forEach { hit ->
            val on=hit.id in followed
            Row(Modifier.fillMaxWidth().heightIn(min=Dimens.touch),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                TextIcon(AppIcons.Subscriptions,24.dp,tint=MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(hit.name,style=MaterialTheme.typography.titleSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    if(on) Text("Đang theo dõi",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if(on) StudyButton("Mở kênh",emphasis=Emphasis.Text,semantic="Mở kênh ${hit.name}") { before(); m.openChannel(hit.id) }
                else StudyButton("Theo dõi",Icons.Outlined.Add,Emphasis.Tonal,enabled=!m.channels.busy,
                    semantic="Theo dõi kênh ${hit.name}") { before(); m.followChannel(hit.id,hit.name) }
            }
        }
    }
}
