package org.openlearntube

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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

@Composable fun Library(m:Desk,packs:List<OfflinePack>,history:List<Lesson>) {
    val marks by remember(m) {m.dao.bookmarks()}.collectAsState(emptyList())
    var confirm by remember {mutableStateOf<Pair<String,()->Unit>?>(null)}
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
    LazyColumn(Modifier.testTag("library-list").keepEndInView(list),state=list,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        item {Heading("Thư viện");Text("Bài đã mở");Action("Xóa lịch sử",history.isNotEmpty()){confirm="Xóa lịch sử xem, giữ lại thẻ và bài tải?" to {m.work {m.dao.clearHistory()};Unit}} }
        items(history,key={"h"+it.id}){Action("${it.title} · ${it.position/1000}s"){m.open(it.id)}}
        item { Heading("Bài đánh dấu") };items(marks,key={"b"+it.id}) {Action(it.title){m.open(it.id)}}
        item { Heading("Gói đã tải") }
        items(packs,key={it.directory}){ p->
            val valid=ready[p]
            Text("${p.title} · ${if(p.kind=="audio")"âm thanh" else "video có tiếng"}")
            val status=when(valid){true->"Sẵn sàng học offline";false->"Gói hỏng hoặc thiếu file";null->"Đang kiểm tra…"}
            Text(status)
            Actions {
                val openPack={m.open(p.source,p=p)}
                OutlinedButton(onClick=openPack,enabled=valid==true,
                    // Give screen readers the reason next to the disabled action.
                    modifier=Modifier.testTag("offline-pack-open-${p.kind}-${p.source}")
                        .semantics { if(valid!=true) stateDescription=status }
                        .buttonSemantics("Học gói",valid==true,remember { ButtonFocus() },onClick=openPack)){Text("Học gói")}
                Action("Xóa gói"){confirm="Xóa gói, giữ nguyên sổ từ?" to {m.work {m.downloads.remove(p)};Unit}}
            }
        }
    }
    ConfirmDelete(confirm){confirm=null}
}
@Composable private fun ConfirmDelete(confirm:Pair<String,()->Unit>?,dismiss:()->Unit) {
    confirm?.let{(label,act)->AlertDialog(onDismissRequest=dismiss,text={Text(label,modifier=Modifier.verticalScroll(rememberScrollState()))},confirmButton={Action("Xóa"){act();dismiss()}},dismissButton={Action("Hủy",click=dismiss)})}
}
/** The vocabulary destination: saved cards with search, edit and delete. */
@Composable fun Vocab(m:Desk,cards:List<Card>) {
    var filter by rememberSaveable {mutableStateOf("")};var editing by remember {mutableStateOf<Card?>(null)}
    var confirm by remember {mutableStateOf<Pair<String,()->Unit>?>(null)}
    val normalizedFilter=remember(filter){normalizeStudyText(filter)}
    val searchIndex by remember(cards) {
        lazy(LazyThreadSafetyMode.NONE) {
            cards.map { Triple(it,normalizeStudyText(it.sentence),normalizeStudyText(it.gloss)) }
        }
    }
    val shownCards=remember(cards,normalizedFilter) {
        if(normalizedFilter.isEmpty()) cards else searchIndex.mapNotNull { (card,sentence,gloss) ->
            card.takeIf { sentence.contains(normalizedFilter) || gloss.contains(normalizedFilter) }
        }
    }
    LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        item {
            Heading("Sổ từ"); OutlinedTextField(filter,{filter=it},label={Text("Tìm từ, nghĩa hoặc câu")})
            Action("Xóa toàn bộ thẻ và lịch ôn",cards.isNotEmpty()){ confirm="Xóa vĩnh viễn mọi thẻ, lịch ôn và các lượt ôn đã ghi? Lịch sử xem và bài tải được giữ lại." to {m.work {m.dao.clearCards()};Unit} }
        }
        if(cards.isNotEmpty() && shownCards.isEmpty()) item { Text("Không tìm thấy thẻ phù hợp.") }
        items(shownCards,key={it.id}){ c ->
            Text(c.word(),style=MaterialTheme.typography.h6);Text(c.gloss);Text(c.sentence)
            Actions {Action("Sửa"){editing=c};Action("Nghe nguồn"){m.open(c.source,c.start,consent=false)};Action("Xóa thẻ"){ confirm="Xóa thẻ “${c.word()}” cùng lịch và các lượt ôn của thẻ này?\n${c.contextLabel()}" to {m.work {m.dao.delete(c.id)};Unit} } }
            Divider()
        }
    }
    editing?.let { c->var g by remember(c){mutableStateOf(c.gloss)}
        AlertDialog(onDismissRequest={editing=null},title={Text(c.word())},text={Column(Modifier.verticalScroll(rememberScrollState())){
            Text(c.contextLabel())
            OutlinedTextField(g,{g=it},label={Text("Nghĩa")})
        }},confirmButton={Action("Lưu"){m.work {m.dao.edit(c.id,g)}; editing=null}},dismissButton={Action("Hủy"){editing=null}})
    }
    ConfirmDelete(confirm){confirm=null}
}
@Composable fun Review(m:Desk,due:List<Due>,cards:List<Card>) {
    val r=due.firstOrNull(); val c=cards.find {it.id==r?.id}
    // Keep position for the same review across recreation, not for a different prompt.
    val scroll=key(c?.id,if(c!=null) r?.revision else null){rememberKeptScrollState()}
    Column(Modifier.verticalScroll(scroll).padding(16.dp)) {
        Heading("Ôn theo ngữ cảnh")
        if(c==null || r==null) {
            Text(if(cards.isEmpty())"Sổ từ đang trống. Học một câu rồi lưu từ đầu tiên." else "Đã hết thẻ đến hạn.")
            Action("Tìm video"){m.navigate("search")};return@Column
        }
        var flip by rememberSaveable(c.id,r.revision){mutableStateOf(false)}
        Text(remember(c.sentence,c.lo,c.hi){c.cloze()},style=MaterialTheme.typography.h5)
        if(!flip) Action("Lật thẻ"){flip=true} else {
            Text(c.word());Text(c.gloss);Text(c.sentence);Action("Nghe lại đoạn gốc"){m.open(c.source,c.start,consent=false)}
            Actions {listOf("Quên" to 2,"Khó" to 3,"Nhớ" to 5).forEach {(label,q)->Action(label){m.work {m.dao.grade(c.id,r.revision,q)} } } }
        }
    }
}
// Only offer manually disjoint meaning families when the learner's saved gloss matches exactly.
fun quizChoices(c:Card,all:List<Card>):List<String> {
    val catalog=mapOf("train" to setOf("tàu hỏa","xe lửa"),"apple" to setOf("quả táo"),"ticket" to setOf("vé"),"water" to setOf("nước"),"cat" to setOf("con mèo"))
    // Bundled glossary entries can end with a sentence period. Keep the saved label verbatim.
    fun verified(x:Card)=normalizeStudyText(x.gloss).removeSuffix(".") in catalog[x.word().lowercase(Locale.ROOT)].orEmpty()
    if(!verified(c)) return emptyList()
    val others=all.filter {verified(it)&&!it.word().equals(c.word(),true)}.distinctBy {it.word().lowercase(Locale.ROOT)}.take(2)
    return if(others.size!=2) emptyList() else (others.map {it.gloss}+c.gloss).shuffled(kotlin.random.Random(c.id))
}
@Composable fun Quiz(m:Desk,cards:List<Card>) {
    var i by rememberSaveable{mutableIntStateOf(0)}
    val c=if(cards.isEmpty())null else cards[i.mod(cards.size)]
    // The same card can be revisited as a new question after wrapping around.
    val scroll=key(c?.id,i){rememberKeptScrollState()}
    Column(Modifier.verticalScroll(scroll).padding(16.dp)) {
        Heading("Quiz từ sổ từ")
        if(c==null) {Text("Lưu ít nhất một câu để tạo bài.");Action("Tìm video"){m.navigate("search")};return@Column}
        key(c.id,i) {
            val choices=remember(c,cards){quizChoices(c,cards)}
            var meaningMode by rememberSaveable {mutableStateOf(false)}
            val meaning=meaningMode && choices.isNotEmpty()
            if(choices.isNotEmpty()) {
                val focus=LocalFocusManager.current
                TabRow(selectedTabIndex=if(meaning) 1 else 0) {
                    Tab(selected=!meaning,onClick={focus.clearFocus();meaningMode=false},text={Text("Điền từ")})
                    Tab(selected=meaning,onClick={focus.clearFocus();meaningMode=true},text={Text("Chọn nghĩa")})
                }
            }
            // The meaning prompt names the word, so never compose it alongside the cloze input.
            key(meaning) {
                var typed by rememberSaveable {mutableStateOf("")}
                var result by rememberSaveable {mutableStateOf("")}
                var reveal by rememberSaveable {mutableStateOf(false)}
                fun check(ok:Boolean){result=if(ok)"Đúng!" else "Chưa đúng. Hãy thử lại."}
                if(meaning) {
                    Text("Chọn nghĩa của ${c.word()}",style=MaterialTheme.typography.h5)
                    choices.forEach{ Action(it){check(it==c.gloss)} }
                } else {
                    Text(remember(c.sentence,c.lo,c.hi){c.cloze()},style=MaterialTheme.typography.h5)
                    OutlinedTextField(typed,{typed=it},label={Text("Điền từ hoặc cụm")})
                    Action("Kiểm tra"){check(clozeAnswerMatches(typed,c.word()))}
                }
                Text(result);if(reveal){Text(c.sentence);Text(c.gloss)}
                Actions {Action("Hiện đáp án"){reveal=true};Action("Nghe mẫu"){m.playQuizSample(c)};Action("Câu tiếp"){i++} }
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
)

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
    Column(Modifier.verticalScroll(rememberKeptScrollState()).padding(16.dp)) {
        Heading("Quyền riêng tư")
        Text("Không tài khoản, không telemetry, không micro. Tìm kiếm, phát và tải bài trực tuyến gửi yêu cầu đến nhà cung cấp. Từ, câu và lịch ôn ở trên máy, không sao lưu đám mây.")
        Heading("Giấy phép")
        Text("OpenLearnTube: GPL-3.0. NewPipeExtractor: GPL-3.0-or-later. Bài mẫu tự tạo với Flite 2.2.")
        Text("AndroidX, Media3, OkHttp và nanojson: Apache-2.0. Rhino: MPL-2.0. Protobuf: BSD-3-Clause. Android desugaring: GPL-2.0 với ngoại lệ Classpath. Phông Be Vietnam Pro và Literata: SIL OFL 1.1.")
        Action(if(showDependencies) "Ẩn giấy phép thư viện" else "Đọc giấy phép thư viện offline") {
            showDependencies=!showDependencies
            if(!showDependencies) selectedDependency=null
        }
        if(showDependencies) {
            dependencyNotices.forEach { (label,file) ->
                val expanded=selectedDependency==file
                Action(if(expanded) "Đóng: $label" else "Đọc: $label"){ selectedDependency=if(expanded) null else file }
                if(expanded) {
                    val content=remember(file) {
                        ctx.assets.open("licenses/dependencies/$file").bufferedReader().use{it.readText()}
                    }
                    Text(content,modifier=Modifier.testTag("dependency-notice"))
                }
            }
        }
        Heading("Từ điển Anh-Việt")
        Text("Chỉ đóng gói dữ liệu Anh-Việt từ Enjoy (7b3ae1d), theo CC BY-SA 4.0. Tệp en-vi.archive trong APK giữ nguyên nội dung của en-vi.sqlite.gz.")
        Text("Nguồn văn bản: cộng tác viên Wiktionary tiếng Việt; trích xuất bằng Wiktextract/Kaikki. Enjoy đã lọc dữ liệu, chuẩn hóa và ghi riêng các sửa chữa biên tập. OpenLearnTube không sửa dữ liệu.")
        Action("Mở nguồn Wiktionary tiếng Việt"){openSource("https://vi.wiktionary.org/")}
        Action("Mở bộ dữ liệu Enjoy"){openSource("https://github.com/thuongtin/everyone-can-use-english/tree/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/dictionaries")}
        unavailableLink?.let { link ->
            Text("Thiết bị không có ứng dụng mở liên kết này. Bạn có thể sao chép địa chỉ:")
            SelectionContainer { Text(link) }
        }
        Action(if(showLicense)"Ẩn toàn văn giấy phép" else "Đọc toàn văn CC BY-SA 4.0 offline"){showLicense=!showLicense}
        if(showLicense) {
            val license=remember {ctx.assets.open("dictionary/LICENSE-CC-BY-SA-4.0.txt").bufferedReader().use{it.readText()}}
            Text(license)
        }
        Heading("Thông báo gốc từ Enjoy")
        Text("Thông báo dưới đây mô tả cả hai bộ từ điển của Enjoy; OpenLearnTube chỉ kèm bộ Anh-Việt.")
        Text(notice)
    }
}
