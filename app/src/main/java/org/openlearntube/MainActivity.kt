package org.openlearntube

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.session.*
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay

class MainActivity:ComponentActivity() {
    private val desk:Desk by viewModels()
    private lateinit var connection:ListenableFuture<MediaController>
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        connection=MediaController.Builder(this, SessionToken(this,ComponentName(this,Playback::class.java))).buildAsync()
        setContent { App(desk) }
        if(savedInstanceState==null) accept(intent)
    }
    override fun onNewIntent(intent:Intent) { super.onNewIntent(intent); accept(intent) }
    private fun accept(intent:Intent?) {
        if(intent?.action!=Intent.ACTION_SEND)return
        val text=intent.getStringExtra(Intent.EXTRA_TEXT) ?:return
        desk.receiveSharedText(text)
    }
    override fun onDestroy() { MediaController.releaseFuture(connection); super.onDestroy() }
}
@Composable fun Action(
    label:String,
    enabled:Boolean=true,
    modifier:Modifier=Modifier,
    click:()->Unit,
) {
    val focus=remember { ButtonFocus() }
    OutlinedButton(onClick=click,enabled=enabled,modifier=modifier.buttonSemantics(label,enabled,focus,onClick=click)) { Text(label) }
}
@Composable fun Heading(text:String) { Text(text,style=MaterialTheme.typography.h5,modifier=Modifier.padding(vertical=8.dp)) }
@Composable fun App(m:Desk) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun finishSearchInput() {
        // Submitting a search or opening its result must not carry the text input into playback.
        focus.clearFocus(force = true)
        keyboard?.hide()
    }
    val history by remember(m){m.dao.history()}.collectAsState(emptyList())
    val cards by remember(m){m.dao.cards()}.collectAsState(emptyList())
    val packs by remember(m){m.dao.packs()}.collectAsState(emptyList())
    var day by remember { mutableLongStateOf(today()) }
    LaunchedEffect(Unit) { while(true) {day=today();delay(1000)} }
    val due by remember(day){m.dao.due(day)}.collectAsState(emptyList())
    val reviewed by remember(day){m.dao.reviewed(day)}.collectAsState(0)
    val view=LocalView.current
    // Speak each new status, including a repeat of the same text such as a second save.
    // A recreated activity does not repeat the banner it already showed.
    val shownSerial=remember { m.messageSerial }
    LaunchedEffect(m.messageSerial) { if(m.messageSerial!=shownSerial) view.announce(m.message) }
    BackHandler(m.page!="home" || m.selection!=null) { if(m.selection!=null)m.closeLookup() else m.back() }
    MaterialTheme(colors=lightColors(primary=Color(0xff205a53),secondary=Color(0xff80551e))) {
        Surface(modifier=Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                    listOf("home" to "Hôm nay","search" to "Tìm","library" to "Thư viện").forEach { (p,text) ->
                        val open={
                            if(m.page=="search" && p!="search") finishSearchInput()
                            m.closeLookup(); m.message="";m.navigate(p)
                        }
                        // Screen readers announce which destination is shown.
                        TextButton(onClick=open,modifier=Modifier.semantics { selected=m.page==p }
                            .buttonSemantics(text,true,remember { ButtonFocus() },Role.Tab,open)) { Text(text) }
                    }
                }
                if(m.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                // Keep the running transfer outside every scrollable destination.
                m.activeDownload?.let { download ->
                    Box(Modifier.padding(horizontal=12.dp)) { DownloadProgress(download,m::cancelDownload) }
                }
                if(m.message.isNotBlank()) Row(Modifier.padding(horizontal=12.dp)) {
                    Text(m.message,Modifier.weight(1f))
                    m.retry?.let { retry ->
                        TextButton(onClick=retry,modifier=Modifier.buttonSemantics("Thử lại",true,remember { ButtonFocus() },onClick=retry)) {Text("Thử lại")}
                    }
                    val dismiss={m.message=""}
                    TextButton(onClick=dismiss,modifier=Modifier.buttonSemantics("Đóng",true,remember { ButtonFocus() },onClick=dismiss)){Text("Đóng")}
                }
                androidx.compose.runtime.saveable.rememberSaveableStateHolder().SaveableStateProvider(m.page) { when(m.page) {
                    "watch" -> Watch(m)
                    "library" -> Library(m,cards,packs,history)
                    "review" -> Review(m,due,cards)
                    "quiz" -> Quiz(m,cards)
                    "licenses" -> Notices()
                    "restore" -> RestorePage(m)
                    else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        if(m.page=="search") {
                            Heading("Tìm video"); OutlinedTextField(m.query,{m.query=it},label={Text("Từ khóa hoặc liên kết YouTube")})
                            Action("Tìm hoặc mở",!m.busy){finishSearchInput();m.search()}
                            Text("Tìm, mở và tải video trực tuyến sẽ kết nối với nhà cung cấp. Không cần tài khoản.")
                            m.hits.forEach { Action(it.title){finishSearchInput();m.open(it.id)} }
                        } else {
                            Heading("Hôm nay")
                            Text("${due.size} thẻ đến hạn · $reviewed lượt ôn · ${cards.count { it.createdDay==day }} thẻ mới")
                            Action("Ôn thẻ đến hạn"){m.navigate("review")}
                            if(m.video!=null) Action("Về trình phát"){m.navigate("watch")}
                            history.firstOrNull()?.let { Action("Tiếp tục: ${it.title}") { m.open(it.id) } }
                            Action("Học thử bài mẫu cục bộ"){m.open(Sample.id,fresh=true)}
                            Action("Quiz từ câu đã lưu"){m.navigate("quiz")}
                            Action("Khôi phục dữ liệu học"){m.navigate("restore")}
                            Action("Quyền riêng tư và giấy phép"){m.navigate("licenses")}
                        }
                    }
                } }
            }
            m.resumeAsk?.let { request ->
                AlertDialog(onDismissRequest={m.dismissResume(request)},title={Text("Mở nguồn trực tuyến?")},
                    text={Text("Chưa có gói ngoại tuyến cho câu này. Khi tiếp tục, ứng dụng sẽ kết nối YouTube.")},
                    confirmButton={Action("Mở YouTube"){m.confirmResume(request)}},
                    dismissButton={Action("Ở lại"){m.dismissResume(request)}})
            }
        }
    }
}
