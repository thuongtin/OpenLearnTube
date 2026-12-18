package org.openlearntube

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.util.Locale
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.StudyType
import org.openlearntube.ui.WidthClass
import org.openlearntube.ui.rememberKeptScrollState

private fun Card.contextLabel():String {
    val seconds=start/1000
    return "$sentence\n$title · ${seconds/60}:" + "%02d".format(Locale.ROOT,seconds%60)
}

internal class PackChecks(
    private val scope:CoroutineScope,
    private val stamp:suspend (OfflinePack)->List<PackFileStamp>,
    private val read:suspend (OfflinePack,List<PackFileStamp>)->Boolean,
) {
    private class Validation(val stamp:List<PackFileStamp>,val result:Deferred<Boolean>)
    private class Visit(var job:Job?=null)
    private val lock=Any()
    private val validations=mutableMapOf<OfflinePack,Validation>()
    private val visits=mutableMapOf<OfflinePack,Visit>()
    private val verdict=MutableStateFlow<Map<OfflinePack,Boolean>>(emptyMap())
    val ready=verdict.asStateFlow()

    // The Compose scope can resume on different workers. Serialize identity checks
    // and map updates together; never wait for a stamp or digest while holding the lock.
    fun setVisible(packs:Set<OfflinePack>) {
        synchronized(lock) {
            val removed=visits.keys-packs
            for(pack in removed) visits.remove(pack)?.job?.cancel()
            if(removed.isNotEmpty()) verdict.value=verdict.value-removed
            for(pack in packs) if(pack !in visits) startLocked(pack)
        }
    }

    fun invalidate(pack:OfflinePack) {
        synchronized(lock) {
            val visible=visits.remove(pack)
            visible?.job?.cancel()
            validations.remove(pack)?.result?.cancel()
            verdict.value=verdict.value-pack
            if(visible!=null) startLocked(pack)
        }
    }

    fun close() {
        synchronized(lock) {
            visits.values.forEach { it.job?.cancel() }
            visits.clear()
            validations.values.forEach { it.result.cancel() }
            validations.clear()
            verdict.value=emptyMap()
        }
    }

    private fun startLocked(pack:OfflinePack) {
        val visit=Visit()
        visits[pack]=visit
        visit.job=scope.launch {
            val fingerprint=try { withContext(Dispatchers.IO){stamp(pack)} }
            catch(e:CancellationException){throw e}
            catch(_:Exception){
                synchronized(lock) {
                    if(visits[pack]===visit) verdict.value=verdict.value+(pack to false)
                }
                return@launch
            }
            val check=synchronized(lock) {
                if(visits[pack]!==visit) return@launch
                val cached=validations[pack]
                if(cached?.stamp==fingerprint) cached else {
                    cached?.result?.cancel()
                    // Keep the digest job for this stamp even if the row goes offscreen.
                    val result=scope.async(Dispatchers.IO) {
                        try { read(pack,fingerprint) }
                        catch(e:CancellationException){throw e}
                        catch(_:Exception){false}
                    }
                    Validation(fingerprint,result).also { validations[pack]=it }
                }
            }
            val valid=check.result.await()
            synchronized(lock) {
                if(visits[pack]===visit && validations[pack]===check)
                    verdict.value=verdict.value+(pack to valid)
            }
        }
    }
}

/**
 * Keeps a list that rests at its end on its last rows when the viewport gets shorter, for
 * example when a status message appears above the page. Without this the rows the learner
 * just acted on slide below the navigation bar.
 */
@Composable internal fun Modifier.keepEndInView(state:LazyListState):Modifier {
    val scope=rememberCoroutineScope()
    val anchor=remember(state) { object { var atEnd=false; var height=0 } }
    // The flag still holds the previous frame when the new size arrives.
    LaunchedEffect(state) { snapshotFlow { state.canScrollBackward && !state.canScrollForward }.collect { anchor.atEnd=it } }
    return onSizeChanged { size ->
        val shrink=anchor.height-size.height
        anchor.height=size.height
        if(shrink>0 && anchor.atEnd) scope.launch { state.scrollBy(shrink.toFloat()) }
    }
}

/** Where downloads live: behind the bar's download icon while studying, in the page while only watching. */
internal const val PACKS_EMPTY_HINT="Mở một video rồi chạm biểu tượng tải ở thanh trên cùng, chọn Tải chỉ âm thanh hoặc Tải video có tiếng để học khi không có mạng."
private const val CLEAR_HISTORY="Xóa lịch sử xem, giữ lại thẻ và bài tải?"
private const val CLEAR_CARDS="Xóa vĩnh viễn mọi thẻ, lịch ôn và các lượt ôn đã ghi? Lịch sử xem và bài tải được giữ lại."

/** A pending destructive confirmation. Every one of them is confirmed with "Xóa" or "Xóa gói". */
private class Confirm(val title:String,val text:String,val label:String="Xóa",val detail:String?=null,val act:()->Unit)

@Composable private fun ConfirmHost(confirm:Confirm?,dismiss:()->Unit) {
    confirm?.let { ConfirmDialog(it.title,it.text,it.label,destructive=true,onConfirm=it.act,onDismiss=dismiss,detail=it.detail) }
}

/** The saved sentence with the saved word or phrase drawn in the primary colour. */
@Composable private fun highlighted(c:Card):AnnotatedString {
    val color=MaterialTheme.colorScheme.primary
    return remember(c.sentence,c.lo,c.hi,color) {
        buildAnnotatedString {
            // Joining a cue's lines can shorten the sentence, so the span moves with the text.
            val line=OneLine(c.sentence)
            append(line.text)
            if(c.lo>=0 && c.hi<=c.sentence.length && c.lo<c.hi) addStyle(SpanStyle(fontWeight=FontWeight.SemiBold,color=color),line.at(c.lo),line.at(c.hi))
        }
    }
}

internal fun Card.sourceLine()="$title · ${clock(start)}"

/** A section title with an optional action at the end, wrapping under the title at large text sizes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SectionHeader(text:String,action:@Composable ()->Unit={}) =
    FlowRow(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.SpaceBetween,
        verticalArrangement=Arrangement.Center) {
        Box(Modifier.heightIn(min=Dimens.touch),contentAlignment=Alignment.CenterStart) { SectionTitle(text) }
        action()
    }

@Composable private fun KindTile(icon:ImageVector) {
    val scheme=MaterialTheme.colorScheme
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer),contentAlignment=Alignment.Center) {
        Icon(icon,null,Modifier.size(22.dp),tint=scheme.onSecondaryContainer)
    }
}

/** One downloaded pack: its name and kind, the readiness check, and its two actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun PackRow(m:Desk,p:OfflinePack,valid:Boolean?,bytes:Long?,remove:()->Unit) {
    val audio=p.kind=="audio"
    val kind=if(audio) "âm thanh" else "video có tiếng"
    val status=when(valid){true->"Sẵn sàng học offline";false->"Gói hỏng hoặc thiếu file";null->"Đang kiểm tra…"}
    val scheme=MaterialTheme.colorScheme
    SectionCard {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            KindTile(if(audio) AppIcons.Headphones else AppIcons.Videocam)
            Column(Modifier.weight(1f)) {
                // Screen readers hear the pack and its kind as one phrase; the kind line below adds only the size.
                Text(p.title,Modifier.clearAndSetSemantics { text=AnnotatedString("${p.title} · $kind") },
                    style=MaterialTheme.typography.bodyLarge.copy(fontWeight=FontWeight.SemiBold))
                val size=bytes?.takeIf { it>0 }?.let { byteSize(it) }
                Text(listOfNotNull(if(audio) "Âm thanh" else "Video có tiếng",size).joinToString(" · "),
                    Modifier.clearAndSetSemantics { if(size!=null) text=AnnotatedString(size) },
                    style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
            }
        }
        StatusChip(status,error=valid==false,checking=valid==null)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            StudyButton("Học gói",AppIcons.MenuBook,Emphasis.Filled,enabled=valid==true,
                // Give screen readers the reason next to the disabled action.
                modifier=Modifier.testTag("offline-pack-open-${p.kind}-${p.source}")
                    .semantics { if(valid!=true) stateDescription=status }) { m.open(p.source,p=p) }
            StudyButton("Xóa gói",AppIcons.DeleteOutline,Emphasis.Text,danger=true,onClick=remove)
        }
    }
}

/**
 * The library: lessons opened, bookmarks and downloaded packs. Phones and medium windows show one
 * list with a segmented jump bar; expanded windows show the three sections side by side.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Library(m:Desk,packs:List<OfflinePack>,history:List<Lesson>) {
    val marks by remember(m) {m.dao.bookmarks()}.collectOnMain(emptyList())
    var confirm by remember {mutableStateOf<Confirm?>(null)}
    val list=rememberLazyListState()
    val validationScope=rememberCoroutineScope()
    val checks=remember(m,packs,validationScope){
        PackChecks(validationScope,m.downloads::stamp) { pack,fingerprint ->
            m.downloads.open(pack)
            m.downloads.stamp(pack)==fingerprint
        }
    }
    DisposableEffect(checks){onDispose(checks::close)}
    val packsByKey=remember(packs){packs.associateBy { it.directory }}
    // Read the immutable verdict snapshot in Library, outside lazy row composition.
    val ready=checks.ready.collectAsState().value
    LaunchedEffect(checks,list,packsByKey) {
        snapshotFlow {
            list.layoutInfo.visibleItemsInfo.mapNotNull { packsByKey[it.key] }.toSet()
        }.collect(checks::setVisible)
    }
    LaunchedEffect(m,checks) {
        m.rejectedPackReads.collect { if(it in packs) checks.invalidate(it) }
    }
    // Sizes only stat the files; the digest check above stays the readiness verdict.
    val sizes by produceState(emptyMap<String,Long>(),packs) {
        value=withContext(Dispatchers.IO) {
            packs.associate { p -> p.directory to runCatching { m.downloads.stamp(p).filter { it.exists }.sumOf { it.bytes } }.getOrDefault(0L) }
        }
    }
    val stops=remember(history) { history.associate { it.id to it.position } }
    // The lesson in the player reports where it is now, not its last checkpoint.
    val live=rememberLiveStop()
    val pad=pagePadding()
    val width=LocalWidthClass.current

    val historyItems:LazyListScope.()->Unit={
        item(key="hh") {
            // With nothing opened yet there is nothing to clear, so the action waits for the first lesson.
            SectionHeader("Bài đã mở (${history.size})") {
                if(history.isNotEmpty()) StudyButton("Xóa lịch sử",emphasis=Emphasis.Text) {
                    confirm=Confirm("Xóa lịch sử?",CLEAR_HISTORY) { m.work { m.dao.clearHistory() } }
                }
            }
        }
        if(history.isEmpty()) item(key="he") {
            EmptyState(AppIcons.History,"Chưa có bài đã mở.","Bài bạn xem sẽ hiện ở đây cùng vị trí đang dừng.")
        }
        items(history,key={"h"+it.id}) { ListRow(it.title,resumeLine(it.id,it.position,live),AppIcons.History) { m.open(it.id) } }
    }
    val markItems:LazyListScope.()->Unit={
        item(key="bh") { SectionHeader("Bài đánh dấu (${marks.size})") }
        if(marks.isEmpty()) item(key="be") {
            EmptyState(AppIcons.BookmarkBorder,"Chưa đánh dấu bài nào.","Mở một video rồi chạm biểu tượng Đánh dấu bài ở thanh trên cùng để tìm lại nhanh.")
        }
        items(marks,key={"b"+it.id}) { b ->
            ListRow(b.title,stops[b.id]?.let { resumeLine(b.id,it,live) }.orEmpty(),AppIcons.Bookmark) { m.open(b.id) }
        }
    }
    val packItems:LazyListScope.()->Unit={
        item(key="ph") { SectionHeader("Gói đã tải (${packs.size})") }
        if(packs.isEmpty()) item(key="pe") {
            EmptyState(AppIcons.Folder,"Chưa có gói đã tải.",PACKS_EMPTY_HINT)
        }
        items(packs,key={it.directory}) { p ->
            Box(Modifier.padding(vertical=4.dp)) {
                PackRow(m,p,ready[p],sizes[p.directory]) {
                    confirm=Confirm("Xóa gói?","Xóa gói, giữ nguyên sổ từ?","Xóa") { m.work { m.downloads.remove(p) } }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal=pad)) { PageTitle("Thư viện") }
        if(width==WidthClass.Expanded) {
            Row(Modifier.fillMaxSize().padding(horizontal=pad),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight(),contentPadding=PaddingValues(bottom=pad),content=historyItems)
                LazyColumn(Modifier.weight(1f).fillMaxHeight(),contentPadding=PaddingValues(bottom=pad),content=markItems)
                LazyColumn(Modifier.weight(1f).fillMaxHeight().testTag("library-list").keepEndInView(list),state=list,
                    contentPadding=PaddingValues(bottom=pad),content=packItems)
            }
        } else {
            // Header positions in the single list: each section has a header and at least one row.
            val heads by rememberUpdatedState(listOf(0,1+maxOf(history.size,1)).let { it+(it[1]+1+maxOf(marks.size,1)) })
            var picked by remember { mutableStateOf<Int?>(null) }
            val shown by remember(list) { derivedStateOf { heads.indexOfLast { it<=list.firstVisibleItemIndex }.coerceAtLeast(0) } }
            LaunchedEffect(list) { list.interactionSource.interactions.collect { if(it is DragInteraction.Start) picked=null } }
            val scope=rememberCoroutineScope()
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
                Column((if(width==WidthClass.Medium) Modifier.widthIn(max=Dimens.secondaryMax) else Modifier).fillMaxWidth()) {
                    // The jump bar looks like a filter; it only moves the list, so show it once there is somewhere to go.
                    // Neither change flips the condition back: showing the bar only shortens a list that already
                    // scrolls, and hiding it only lengthens a list that already fits.
                    val scrolls by remember(list) { derivedStateOf { list.canScrollForward || list.canScrollBackward } }
                    if(scrolls) SegmentedButtons("Mục thư viện",listOf("Đã mở","Đánh dấu","Gói đã tải"),picked ?: shown,
                        Modifier.padding(start=pad,end=pad,bottom=8.dp)) { i ->
                        picked=i
                        scope.launch { list.animateScrollToItem(heads[i]) }
                    }
                    LazyColumn(Modifier.fillMaxSize().testTag("library-list").keepEndInView(list),state=list,
                        contentPadding=PaddingValues(start=pad,end=pad,bottom=pad)) {
                        historyItems();markItems();packItems()
                    }
                }
            }
        }
    }
    ConfirmHost(confirm) { confirm=null }
}

/** How wide a notebook card's word line must be, at default text, to keep its three icon actions at its end. */
internal val CARD_ACTIONS_NEED=280.dp

/** One saved card in the notebook. */
@Composable private fun VocabCard(m:Desk,c:Card,modifier:Modifier,edit:()->Unit,delete:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    val actions=@Composable {
        Row {
            CardAction("Nghe lại đoạn gốc",AppIcons.VolumeUp,scheme.onSecondaryContainer,scheme.secondaryContainer) { m.playCardSentence(c) }
            CardAction("Sửa",Icons.Outlined.Edit,scheme.primary,onClick=edit)
            CardAction("Xóa thẻ",AppIcons.DeleteOutline,scheme.error,onClick=delete)
        }
    }
    SectionCard(modifier) {
        BoxWithConstraints {
            // The actions sit as icons at the end of the word's line while the word keeps room beside them;
            // on a narrow card or at large text they close the card instead. The meaning always has the full width.
            val beside=fitsBeside(maxWidth,LocalDensity.current.fontScale,CARD_ACTIONS_NEED)
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth().testTag("vocab-card-head"),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text(c.word(),style=StudyType.termCard)
                            if(m.showIpa) m.cardIpa[m.cardIpaKey(c)]?.let { Text(ipaLine(it),style=StudyType.ipa,color=scheme.onSurfaceVariant) }
                        }
                        if(beside) actions()
                    }
                    Text(c.gloss,style=MaterialTheme.typography.bodyLarge)
                    if(c.note.isNotBlank()) Text("Ghi chú: ${c.note}")
                }
                Text(highlighted(c),style=StudyType.sourceCard)
                Text(c.sourceLine(),style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
                if(!beside) actions()
            }
        }
    }
}

/** An icon action on a notebook card. Screen readers and tests read [label] as its text. */
@Composable private fun CardAction(label:String,icon:ImageVector,tint:Color,fill:Color=Color.Transparent,onClick:()->Unit) {
    IconButton(onClick=onClick,modifier=Modifier.buttonSemantics(label,true,remember { ButtonFocus() },onClick=onClick).size(Dimens.touch),
        colors=IconButtonDefaults.iconButtonColors(containerColor=fill,contentColor=tint)) {
        Icon(icon,contentDescription=null)
    }
}

/** Shown wherever the notebook has no card yet. */
@Composable private fun EmptyNotebook(m:Desk) =
    EmptyState(AppIcons.Book,"Sổ từ đang trống.","Mở một bài, chạm vào một từ trong phụ đề rồi lưu từ đầu tiên.") {
        StudyButton("Học thử bài mẫu",AppIcons.MenuBook,Emphasis.Filled) { m.open(Sample.id,fresh=true) }
        StudyButton("Tìm video",Icons.Outlined.Search) { m.navigate("search") }
    }

/** The vocabulary destination: saved cards with search, edit and delete. [due] cards add a way into review. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Vocab(m:Desk,cards:List<Card>,due:Int=0) {
    var filter by rememberSaveable {mutableStateOf("")};var editing by remember {mutableStateOf<Card?>(null)}
    var confirm by remember {mutableStateOf<Confirm?>(null)}
    val normalizedFilter=remember(filter){normalizeStudyText(filter)}
    val searchIndex by remember(cards) {
        lazy(LazyThreadSafetyMode.NONE) {
            cards.map { Triple(it,normalizeStudyText(it.sentence),normalizeStudyText(it.gloss) to normalizeStudyText(it.note)) }
        }
    }
    val shownCards=remember(cards,normalizedFilter) {
        if(normalizedFilter.isEmpty()) cards else searchIndex.mapNotNull { (card,sentence,details) ->
            card.takeIf { sentence.contains(normalizedFilter) || details.first.contains(normalizedFilter) || details.second.contains(normalizedFilter) }
        }
    }
    LaunchedEffect(shownCards,m.showIpa) { if(m.showIpa) m.requestCardIpa(shownCards) }
    val pad=pagePadding()
    val width=LocalWidthClass.current
    fun delete(c:Card) {
        confirm=Confirm("Xóa thẻ?","Xóa thẻ “${c.word()}” cùng lịch và các lượt ôn của thẻ này?",detail=c.contextLabel()) {
            m.work { m.dao.delete(c.id) }
        }
    }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        LazyColumn((if(width==WidthClass.Medium) Modifier.widthIn(max=Dimens.secondaryMax) else Modifier).fillMaxSize(),
            contentPadding=PaddingValues(start=pad,end=pad,bottom=pad),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item(key="head") {
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    PageTitle("Sổ từ")
                    OutlinedTextField(filter,{filter=it},Modifier.fillMaxWidth(),label={Text("Tìm từ, nghĩa hoặc câu")},
                        leadingIcon={Icon(Icons.Outlined.Search,null)},singleLine=true,shape=RoundedCornerShape(28.dp))
                    // The count shares its line with the review entry, so cards that are due are one tap from Ôn tập.
                    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.heightIn(min=Dimens.touch),contentAlignment=Alignment.CenterStart) {
                            Text("${cards.size} thẻ",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if(due>0) StudyButton("Ôn $due thẻ đến hạn",AppIcons.Style,Emphasis.Tonal) { m.navigate("review") }
                    }
                }
            }
            if(cards.isEmpty()) item(key="empty") { EmptyNotebook(m) }
            else if(shownCards.isEmpty()) item(key="none") {
                EmptyState(Icons.Outlined.Search,"Không tìm thấy thẻ phù hợp.","Kiểm tra lại chính tả hoặc tìm theo nghĩa tiếng Việt.")
            }
            if(width==WidthClass.Expanded) items(shownCards.chunked(2),key={"r"+it.first().id}) { row ->
                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    row.forEach { c -> VocabCard(m,c,Modifier.weight(1f),{ editing=c },{ delete(c) }) }
                    if(row.size==1) Spacer(Modifier.weight(1f))
                }
            } else items(shownCards,key={it.id}) { c -> VocabCard(m,c,Modifier,{ editing=c },{ delete(c) }) }
            // Bulk means all cards, even when the filter shows none of them. It closes the list instead of opening it,
            // so a tap meant for search or the first card cannot land on it.
            if(cards.isNotEmpty()) item(key=CLEAR_ALL_KEY) {
                ClearNotebook { confirm=Confirm("Xóa toàn bộ thẻ và lịch ôn?",CLEAR_CARDS) { m.work { m.dao.clearCards() } } }
            }
        }
    }
    editing?.let { c -> var g by remember(c){mutableStateOf(c.gloss)}
        var note by remember(c){mutableStateOf(c.note)}
        AppDialog(c.word(),{ editing=null },actions={
            StudyButton("Hủy",emphasis=Emphasis.Text) { editing=null }
            StudyButton("Lưu",emphasis=Emphasis.Filled) { m.work {m.dao.editDetails(c.id,g,note.trim())}; editing=null }
        }) {
            Text(c.contextLabel(),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(note,{note=it},Modifier.fillMaxWidth(),label={Text("Ghi chú")})
            OutlinedTextField(g,{g=it},Modifier.fillMaxWidth(),label={Text("Nghĩa")})
        }
    }
    ConfirmHost(confirm) { confirm=null }
}

/** A small coloured caption above a card's main line. */
@Composable internal fun Eyebrow(text:String) =
    Text(text,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)

/**
 * Context review: the front hides the saved word in its sentence; the back shows the answer, the
 * whole sentence and the three grades. A forgotten card comes back before the sitting ends; see
 * [ReviewSession]. [due] and [cards] are null until Room reports them; the sitting lives in [sitting], above the
 * pages, so Today can reopen it and App can end it.
 */
@OptIn(ExperimentalLayoutApi::class,ExperimentalFoundationApi::class)
@Composable fun Review(m:Desk,due:List<Due>?,cards:List<Card>?,sitting:ReviewSitting,day:Long=today()) {
    val session=sitting.on(day)
    val known=remember(cards) { cards.orEmpty().mapTo(HashSet()) { it.id } }
    val loaded=due!=null && cards!=null
    val r=if(loaded) session.turn(due.orEmpty(),known) else null; val c=cards?.find {it.id==r?.card}
    // App ends an exhausted sitting through ReviewSitting.settle, on every page.
    // Keep position for the same turn across recreation, not for a different prompt or a repeat.
    val scroll=key(c?.id,r?.due?.revision,session.count){rememberKeptScrollState()}
    val pad=pagePadding()
    val scheme=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(start=pad,end=pad,bottom=pad),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        if(cards==null || due==null) return@Column
        if(c==null || r==null) {
            if(cards.isEmpty()) EmptyNotebook(m)
            else EmptyState(AppIcons.EventAvailable,"Đã hết thẻ đến hạn.","Thẻ mới lưu sẽ đến hạn ngay. Quiz không đổi lịch ôn.") {
                StudyButton("Quiz từ sổ từ",AppIcons.HelpOutline,Emphasis.Filled) { m.navigate("quiz") }
                StudyButton("Về Hôm nay") { m.navigate("home") }
            }
            return@Column
        }
        val turn=session.count
        var flip by rememberSaveable(c.id,r.due?.revision,turn){mutableStateOf(false)}
        LaunchedEffect(c.id,c.gloss,flip,m.showIpa) { if(flip && m.showIpa) m.requestCardIpa(listOf(c)) }
        Text("Thẻ ${turn+1} / ${session.total(due.orEmpty(),known)}",style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant)
        if(r.repeat) Text("Ôn lại thẻ vừa quên. Lượt này không đổi lịch ôn.",style=MaterialTheme.typography.bodyMedium,color=scheme.onSurfaceVariant)
        // The prompt stays above the answer, so the learner compares what they recalled with the gap.
        ReviewFront(c,remember(c,cards){oneLine(c.cloze(cards))}) { m.playCardSentence(c) }
        // The prompt with its meaning and listen button can fill a small screen, so a flip brings the answer and
        // sentence up. Only on the tap: a restored page keeps the learner's own scroll position.
        val back=remember { BringIntoViewRequester() }
        var bring by remember { mutableStateOf(false) }
        LaunchedEffect(bring) { if(bring) { back.bringIntoView(); bring=false } }
        if(!flip) {
            StudyButton("Lật thẻ",emphasis=Emphasis.Filled,modifier=Modifier.fillMaxWidth()) { flip=true;bring=true }
            return@Column
        }
        val answer:@Composable (Modifier)->Unit={ mod ->
            SectionCard(mod,padding=24.dp) {
                Eyebrow("Đáp án")
                Text(c.word(),style=StudyType.term)
                if(m.showIpa) m.cardIpa[m.cardIpaKey(c)]?.let { Text(ipaLine(it),style=StudyType.ipa,color=scheme.onSurfaceVariant) }
                Text(c.gloss,style=MaterialTheme.typography.titleMedium)
                if(c.note.isNotBlank()) Text("Ghi chú: ${c.note}")
            }
        }
        val source:@Composable (Modifier)->Unit={ mod ->
            SectionCard(mod,padding=24.dp) {
                Eyebrow("Câu gốc")
                Text(highlighted(c),style=StudyType.source)
                Text(c.sourceLine(),style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
                StudyButton("Nghe lại đoạn gốc",AppIcons.Replay,Emphasis.Tonal) { m.playCardSentence(c) }
            }
        }
        Column(Modifier.bringIntoViewRequester(back),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            if(LocalWidthClass.current==WidthClass.Expanded) Row(Modifier.height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                answer(Modifier.weight(1f).fillMaxHeight());source(Modifier.weight(1f).fillMaxHeight())
            } else { answer(Modifier);source(Modifier) }
        }
        Text("Bạn nhớ thẻ này thế nào?",Modifier.semantics { heading() },style=MaterialTheme.typography.titleMedium)
        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),maxItemsInEachRow=3) {
            listOf(Triple("Quên",2,Emphasis.Outlined),Triple("Khó",3,Emphasis.Tonal),Triple("Nhớ",5,Emphasis.Filled)).forEach { (label,q,look) ->
                StudyButton(label,emphasis=look,modifier=Modifier.weight(1f)) {
                    // A second tap before the next card is drawn must not grade the next turn too.
                    if(sitting.on(day).count!=turn) return@StudyButton
                    r.due?.let { m.sentGrades+=it }
                    sitting.update(day) { it.graded(r,q) }
                    r.due?.let { d -> m.work {
                        // An unsaved grade leaves the card due, so the sitting offers it again instead of hiding it.
                        try { m.dao.grade(c.id,d.revision,q) }
                        catch(e:Exception) {
                            // The page may have been recreated since the tap, leaving [sitting] stale. Leaving the
                            // sent grades makes App take the mark back in the current sitting as well.
                            if(e !is CancellationException) { sitting.update(day) { it.failed(r) }; m.sentGrades-=d }
                            throw e
                        }
                    } }
                }
            }
        }
    }
}

/**
 * The result of the last check, drawn with a mark. The check itself speaks the verdict, so a
 * second identical verdict is heard too and a restored page does not replay it.
 */
@Composable private fun QuizResult(result:String) {
    if(result.isEmpty()) return
    val ok=result=="Đúng!"
    val color=if(ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Row(verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        TextIcon(if(ok) Icons.Outlined.Check else AppIcons.ErrorOutline,24.dp,tint=color)
        Text(result,style=MaterialTheme.typography.titleSmall,color=color)
    }
}

/**
 * Practice from saved sentences without touching the review schedule: fill in the word, or pick
 * its meaning when the notebook holds enough verified meanings to offer real choices.
 */
@OptIn(ExperimentalLayoutApi::class,ExperimentalFoundationApi::class)
@Composable fun Quiz(m:Desk,cards:List<Card>) {
    var i by rememberSaveable{mutableIntStateOf(0)}
    // The chosen exercise kind carries over to the next card, so a learner practising meanings stays on them.
    // Declared before the keyed scroll state: placed after it, the first frame of the next card read the
    // initial value on a loaded device and flashed the fill-in exercise.
    var meaningMode by rememberSaveable {mutableStateOf(false)}
    val day=rememberQuizDay(i)
    val c=if(cards.isEmpty())null else cards[i.mod(cards.size)]
    // The same card can be revisited as a new question after wrapping around.
    val scroll=key(c?.id,i){rememberKeptScrollState()}
    val pad=pagePadding()
    val scheme=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(start=pad,end=pad,bottom=pad),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        if(c==null) {
            EmptyState(AppIcons.HelpOutline,"Lưu ít nhất một câu để tạo bài.",
                "Quiz lấy câu từ sổ từ. Trong một bài, chạm vào một từ trong phụ đề rồi chọn Lưu từ và câu.") {
                StudyButton("Học thử bài mẫu",AppIcons.MenuBook,Emphasis.Filled) { m.open(Sample.id,fresh=true) }
                StudyButton("Tìm video",Icons.Outlined.Search) { m.navigate("search") }
            }
            return@Column
        }
        Text(quizProgress(i,cards.size),style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant)
        key(c.id,i) {
            // Null while the bundled dictionary vets the distractors; a restored or carried-over meaning page waits for it.
            // Ordered per question, so the answer does not sit in the same place every time the card comes up.
            val choices by produceState<List<String>?>(null,c,cards) { value=QuizOrder.arrange(m.quizChoices(c,cards),c.id,day,i) }
            val meaning=meaningMode && !choices.isNullOrEmpty()
            if(!choices.isNullOrEmpty()) {
                val focus=LocalFocusManager.current
                SegmentedButtons("Kiểu bài",listOf("Điền từ","Chọn nghĩa"),if(meaning) 1 else 0) {
                    focus.clearFocus();meaningMode=it==1
                }
            }
            // The meaning prompt names the word, so never compose it alongside the cloze input.
            if(!(meaningMode && choices==null)) key(meaning) {
                var typed by rememberSaveable {mutableStateOf("")}
                var result by rememberSaveable {mutableStateOf("")}
                var reveal by rememberSaveable {mutableStateOf(false)}
                var picked by rememberSaveable {mutableStateOf<String?>(null)}
                val view=LocalView.current
                fun check(ok:Boolean){result=if(ok)"Đúng!" else "Chưa đúng. Hãy thử lại.";view.announce(result)}
                if(meaning) {
                    SectionCard(padding=24.dp) {
                        Eyebrow("Câu đã lưu")
                        Text(highlighted(c),style=StudyType.source)
                    }
                    Text("Chọn nghĩa của ${c.word()}",Modifier.semantics { heading() },style=MaterialTheme.typography.titleMedium)
                    ChoiceGroup {
                        choices.orEmpty().forEach { choice ->
                            ChoiceRow(choice,checked=picked==choice,wrong=choice!=c.gloss) { picked=choice;check(choice==c.gloss) }
                        }
                    }
                } else {
                    SectionCard(padding=24.dp) {
                        Eyebrow("Điền từ còn thiếu")
                        Text(remember(c,cards){oneLine(c.cloze(cards))},style=StudyType.cloze)
                        // Approved by Ethan: the meaning hint stays on, as in the design.
                        if(c.gloss.isNotBlank()) Text("Nghĩa: ${c.gloss}",style=MaterialTheme.typography.bodyMedium,color=scheme.onSurfaceVariant)
                    }
                    // "Kiểm tra" sits at the end of the answer field when both fit, as a search button does.
                    FieldWithButton(needs=320.dp,below=16.dp,field={
                        // The keyboard's suggestion strip would otherwise offer the missing word.
                        NoSuggestions {
                            OutlinedTextField(typed,{typed=it},Modifier.fillMaxWidth(),label={Text("Điền từ hoặc cụm")},singleLine=true,
                                keyboardOptions=KeyboardOptions(autoCorrectEnabled=false,imeAction=ImeAction.Done),
                                keyboardActions=KeyboardActions(onDone={ check(clozeAnswerMatches(typed,c.word())) }))
                        }
                    },button={
                        StudyButton("Kiểm tra",emphasis=Emphasis.Filled) { check(clozeAnswerMatches(typed,c.word())) }
                    })
                }
                QuizResult(result)
                // The keyboard can still cover most of a small screen, so bring the answer up when it is asked for.
                // Only on the tap: a restored page keeps the learner's own scroll position.
                val answer=remember { BringIntoViewRequester() }
                var bring by remember { mutableStateOf(false) }
                LaunchedEffect(bring) { if(bring) { answer.bringIntoView(); bring=false } }
                if(reveal) SectionCard(Modifier.bringIntoViewRequester(answer)) {
                    Eyebrow("Đáp án")
                    if(meaning) Text(c.gloss,style=MaterialTheme.typography.titleMedium)
                    else {
                        Text(c.word(),style=StudyType.term)
                        Text(highlighted(c),style=StudyType.source)
                    }
                }
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    StudyButton("Hiện đáp án",AppIcons.Visibility,Emphasis.Text,enabled=!reveal) { reveal=true;bring=true }
                    StudyButton("Nghe mẫu",AppIcons.VolumeUp,Emphasis.Tonal) { m.playCardSentence(c) }
                    StudyButton("Câu tiếp",AppIcons.SkipNext,Emphasis.Outlined) { i++ }
                }
            }
        }
    }
}

private val dependencyNotices=listOf(
    "Apache-2.0" to "APACHE-2.0.txt",
    "nanojson" to "NANOJSON-NOTICE.txt",
    "Rhino: giấy phép" to "RHINO-LICENSE.txt",
    "Rhino: thông báo" to "RHINO-NOTICE.txt",
    "Protobuf" to "PROTOBUF-LICENSE.txt",
    "Android desugaring: giấy phép" to "DESUGAR-LICENSE.txt",
    "Android desugaring: ngoại lệ Classpath" to "DESUGAR-ADDITIONAL.txt",
    "Phông Be Vietnam Pro" to "BEVIETNAMPRO-OFL.txt",
    "Phông Literata" to "LITERATA-OFL.txt",
    "CrispASR và ggml" to "CRISPASR-NOTICES.txt",
)


@Composable private fun BodyText(text:String,modifier:Modifier=Modifier) =
    Text(text,modifier,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)

/** Privacy and licences: every notice is bundled, so the page reads fully offline. */
@Composable fun Notices() {
    val ctx=LocalContext.current
    val notice=remember {ctx.assets.open("dictionary/NOTICE.md").bufferedReader().use{it.readText()}}
    var showLicense by rememberSaveable { mutableStateOf(false) }
    var showDependencies by rememberSaveable { mutableStateOf(false) }
    var selectedDependency by rememberSaveable { mutableStateOf<String?>(null) }
    var unavailableLink by rememberSaveable { mutableStateOf<String?>(null) }
    fun openSource(url:String) {
        unavailableLink=null
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))
        } catch (_:ActivityNotFoundException) {
            unavailableLink=url
        }
    }
    PageColumn {
        SectionCard {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                KindTile(AppIcons.Shield)
                SectionTitle("Quyền riêng tư")
            }
            BodyText("Không tài khoản, không telemetry. Chỉ xin quyền micro khi bạn chọn ghi so giọng. Mỗi lượt ghi tối đa 20 giây. Bản ghi mặc định chỉ xử lý trong RAM; khi bạn bật tùy chọn tự động lưu trong bảng so giọng, bản ghi mới nằm trên máy để nghe lại và có thể xóa từng bản hoặc tất cả. Không gửi âm thanh micro hay bản ghi đi.")
            BodyText("Tìm kiếm, phát và tải bài trực tuyến gửi yêu cầu đến nhà cung cấp. Lịch ôn ở trên máy. Trợ giảng AI tắt mặc định. Khi xác nhận gửi, từ và câu đến OpenAI hoặc Anthropic bằng khóa API riêng của bạn. Gemini chỉ nhận âm thanh video khi bạn chọn gửi tới Google để tạo phụ đề. Các yêu cầu AI không gửi mic hay lịch sử.")
        }
        SectionCard {
            SectionTitle("Giấy phép")
            BodyText("OpenLearnTube: GPL-3.0. NewPipeExtractor: GPL-3.0-or-later. Bài mẫu tự tạo với Flite 2.2.")
            BodyText("AndroidX, Media3, OkHttp và nanojson: Apache-2.0. Rhino: MPL-2.0. Protobuf: BSD-3-Clause. Android desugaring: GPL-2.0 với ngoại lệ Classpath. Phông Be Vietnam Pro và Literata: SIL OFL 1.1. Bộ chạy phụ đề trên máy CrispASR và ggml: MIT. Model Cohere Transcribe 2 Nano (CohereLabs, bản GGUF của cstr) không nằm trong APK, chỉ tải khi bạn chọn: Apache-2.0.")
            StudyButton(if(showDependencies) "Ẩn giấy phép thư viện" else "Đọc giấy phép thư viện offline",
                if(showDependencies) AppIcons.VisibilityOff else AppIcons.Visibility,Emphasis.Tonal) {
                showDependencies=!showDependencies
                if(!showDependencies) selectedDependency=null
            }
            if(showDependencies) {
                dependencyNotices.forEach { (label,file) ->
                    val expanded=selectedDependency==file
                    StudyButton(if(expanded) "Đóng: $label" else "Đọc: $label",emphasis=Emphasis.Text) {
                        selectedDependency=if(expanded) null else file
                    }
                    if(expanded) {
                        val content=remember(file) {
                            ctx.assets.open("licenses/dependencies/$file").bufferedReader().use{it.readText()}
                        }
                        Text(content,modifier=Modifier.testTag("dependency-notice"),style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        SectionCard {
            SectionTitle("Từ điển Anh-Việt")
            BodyText("Chỉ đóng gói dữ liệu Anh-Việt từ Enjoy (7b3ae1d), theo CC BY-SA 4.0. Tệp en-vi.archive trong APK giữ nguyên nội dung của en-vi.sqlite.gz.")
            BodyText("Nguồn văn bản: cộng tác viên Wiktionary tiếng Việt; trích xuất bằng Wiktextract/Kaikki. Enjoy đã lọc dữ liệu, chuẩn hóa và ghi riêng các sửa chữa biên tập. OpenLearnTube không sửa dữ liệu.")
            Column {
                LinkRow("Mở nguồn Wiktionary tiếng Việt",AppIcons.Book) { openSource("https://vi.wiktionary.org/") }
                LinkRow("Mở bộ dữ liệu Enjoy",AppIcons.Folder) {
                    openSource("https://github.com/thuongtin/everyone-can-use-english/tree/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/dictionaries")
                }
            }
            unavailableLink?.let { link ->
                BodyText("Thiết bị không có ứng dụng mở liên kết này. Bạn có thể sao chép địa chỉ:")
                SelectionContainer { Text(link,style=MaterialTheme.typography.bodySmall) }
            }
            StudyButton(if(showLicense)"Ẩn toàn văn giấy phép" else "Đọc toàn văn CC BY-SA 4.0 offline",
                if(showLicense) AppIcons.VisibilityOff else AppIcons.Visibility,Emphasis.Tonal) { showLicense=!showLicense }
            if(showLicense) {
                val license=remember {ctx.assets.open("dictionary/LICENSE-CC-BY-SA-4.0.txt").bufferedReader().use{it.readText()}}
                Text(license,style=MaterialTheme.typography.bodySmall)
            }
        }
        SectionCard {
            SectionTitle("Thông báo gốc từ Enjoy")
            BodyText("Thông báo dưới đây mô tả cả hai bộ từ điển của Enjoy; OpenLearnTube chỉ kèm bộ Anh-Việt.")
            Text(notice,style=MaterialTheme.typography.bodySmall)
        }
    }
}
