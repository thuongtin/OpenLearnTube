package org.openlearntube

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.util.Locale

private fun Card.contextLabel():String {
    val seconds=start/1000
    return "$sentence\n$title · ${seconds/60}:" + "%02d".format(Locale.ROOT,seconds%60)
}
private class PackValidation(val stamp:List<PackFileStamp>) {
    private val verdict=mutableStateOf<Boolean?>(null)
    val ready:State<Boolean?> get()=verdict
    fun publish(valid:Boolean) { verdict.value=valid }
}
internal class PackChecks(private val scope:CoroutineScope) {
    private val validations=mutableMapOf<OfflinePack,PackValidation>()
    private val revisions=mutableStateMapOf<OfflinePack,Int>()
    fun revision(pack:OfflinePack)=revisions[pack] ?: 0
    fun invalidate(pack:OfflinePack) {
        validations.remove(pack)
        revisions[pack]=revision(pack)+1
    }
    fun attach(pack:OfflinePack,stamp:List<PackFileStamp>,observe:(State<Boolean?>)->Unit,read:suspend ()->Boolean) {
        val cached=validations[pack]?.takeIf { it.stamp==stamp }
        if(cached!=null) {
            observe(cached.ready)
            return
        }
        val check=PackValidation(stamp)
        validations[pack]=check
        // The row observes this record before I/O. Publication belongs to the Library,
        // not to a continuation awaiting the result in a recyclable lazy row.
        observe(check.ready)
        scope.launch {
            val valid=withContext(Dispatchers.IO) {
                try { read() }
                catch(e:CancellationException){throw e}
                catch(_:Exception){false}
            }
            check.publish(valid)
        }
    }
}

@Composable fun Library(m:Desk,cards:List<Card>,packs:List<OfflinePack>,history:List<Lesson>) {
    val marks by remember(m) {m.dao.bookmarks()}.collectAsState(emptyList())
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
    // Rows are disposable; keep the in-flight check and its result for this Library visit.
    val validationScope=rememberCoroutineScope()
    val checks=remember(m,packs,validationScope){PackChecks(validationScope)}
    LaunchedEffect(m,checks) {
        m.rejectedPackReads.collect { if(it in packs) checks.invalidate(it) }
    }
    LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        item {Heading("Thư viện");Text("Bài đã mở");Action("Xóa lịch sử",history.isNotEmpty()){confirm="Xóa lịch sử xem, giữ lại thẻ và bài tải?" to {m.work {m.dao.clearHistory()};Unit}} }
        items(history,key={"h"+it.id}){Action("${it.title} · ${it.position/1000}s"){m.open(it.id)}}
        item { Heading("Bài đánh dấu") };items(marks,key={"b"+it.id}) {Action(it.title){m.open(it.id)}}
        item { Heading("Gói đã tải") }
        items(packs,key={it.directory}){ p->
            val revision=checks.revision(p)
            var validation by remember(p,checks,revision){mutableStateOf<State<Boolean?>?>(null)}
            LaunchedEffect(p,checks,revision){
                val stamp=withContext(Dispatchers.IO){m.downloads.stamp(p)}
                checks.attach(p,stamp,observe={validation=it}) {
                    m.downloads.open(p)
                    m.downloads.stamp(p)==stamp
                }
            }
            val valid=validation?.value
            Text("${p.title} · ${if(p.kind=="audio")"âm thanh" else "video có tiếng"}")
            Text(when(valid){true->"Sẵn sàng học offline";false->"Gói hỏng hoặc thiếu file";null->"Đang kiểm tra…"})
            Actions {
                OutlinedButton(onClick={m.open(p.source,p=p)},enabled=valid==true,
                    modifier=Modifier.testTag("offline-pack-open-${p.kind}-${p.source}")){Text("Học gói")}
                Action("Xóa gói"){confirm="Xóa gói, giữ nguyên sổ từ?" to {m.work {m.downloads.remove(p)};Unit}}
            }
        }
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
    confirm?.let{(label,act)->AlertDialog(onDismissRequest={confirm=null},text={Text(label,modifier=Modifier.verticalScroll(rememberScrollState()))},confirmButton={Action("Xóa"){act();confirm=null}},dismissButton={Action("Hủy"){confirm=null}})}
}
@Composable fun Review(m:Desk,due:List<Due>,cards:List<Card>) {
    val r=due.firstOrNull(); val c=cards.find {it.id==r?.id}
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Heading("Ôn theo ngữ cảnh")
        if(c==null || r==null) {
            Text(if(cards.isEmpty())"Sổ từ đang trống. Học một câu rồi lưu từ đầu tiên." else "Đã hết thẻ đến hạn.")
            Action("Tìm video"){m.page="search"};return@Column
        }
        var flip by rememberSaveable(c.id,r.revision){mutableStateOf(false)}
        Text(c.cloze(),style=MaterialTheme.typography.h5)
        if(!flip) Action("Lật thẻ"){flip=true} else {
            Text(c.word());Text(c.gloss);Text(c.sentence);Action("Nghe lại đoạn gốc"){m.open(c.source,c.start,consent=false)}
            Actions {listOf("Quên" to 2,"Khó" to 3,"Nhớ" to 5).forEach {(label,q)->Action(label){m.work {m.dao.grade(c.id,r.revision,q)} } } }
        }
    }
}
// Only offer manually disjoint meaning families when the learner's saved gloss matches exactly.
fun quizChoices(c:Card,all:List<Card>):List<String> {
    val catalog=mapOf("train" to setOf("tàu hỏa","xe lửa"),"apple" to setOf("quả táo"),"ticket" to setOf("vé"),"water" to setOf("nước"),"cat" to setOf("con mèo"))
    fun verified(x:Card)=x.gloss.trim().lowercase(Locale.ROOT) in catalog[x.word().lowercase(Locale.ROOT)].orEmpty()
    if(!verified(c)) return emptyList()
    val others=all.filter {verified(it)&&!it.word().equals(c.word(),true)}.distinctBy {it.word().lowercase(Locale.ROOT)}.take(2)
    return if(others.size!=2) emptyList() else (others.map {it.gloss}+c.gloss).shuffled(kotlin.random.Random(c.id))
}
@Composable fun Quiz(m:Desk,cards:List<Card>) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Heading("Quiz từ sổ từ")
        if(cards.isEmpty()) {Text("Lưu ít nhất một câu để tạo bài.");Action("Tìm video"){m.page="search"};return@Column}
        var i by rememberSaveable{mutableIntStateOf(0)}
        val c=cards[i.mod(cards.size)]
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
                    Text(c.cloze(),style=MaterialTheme.typography.h5)
                    OutlinedTextField(typed,{typed=it},label={Text("Điền từ hoặc cụm")})
                    Action("Kiểm tra"){check(clozeAnswerMatches(typed,c.word()))}
                }
                Text(result);if(reveal){Text(c.sentence);Text(c.gloss)}
                Actions {Action("Hiện đáp án"){reveal=true};Action("Nghe mẫu"){m.open(c.source,c.start,consent=false)};Action("Câu tiếp"){i++} }
            }
        }
    }
}
@Composable fun Notices() {
    val ctx=LocalContext.current
    val notice=remember {ctx.assets.open("dictionary/NOTICE.md").bufferedReader().use{it.readText()}}
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Heading("Quyền riêng tư")
        Text("Không tài khoản, không telemetry, không micro. Tìm kiếm, phát và tải bài trực tuyến gửi yêu cầu đến nhà cung cấp. Từ, câu và lịch ôn ở trên máy, không sao lưu đám mây.")
        Heading("Giấy phép");Text("OpenLearnTube và NewPipeExtractor: GPL-3.0. AndroidX, Media3 và OkHttp: Apache-2.0. Bài mẫu tự tạo với Flite 2.2.")
        Text("Bộ Anh-Việt giữ nguyên từ Enjoy, commit 7b3ae1d. Chỉ phân phối en-vi.sqlite.gz.");Text(notice)
    }
}
