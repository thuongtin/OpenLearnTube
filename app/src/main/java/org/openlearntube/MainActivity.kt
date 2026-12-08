package org.openlearntube

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.Alignment
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.OpenLearnTubeTheme
import org.openlearntube.ui.WidthClass
import org.openlearntube.ui.rememberKeptScrollState
import androidx.compose.ui.unit.dp
import androidx.media3.session.*
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay

class MainActivity:ComponentActivity() {
    private val desk:Desk by viewModels()
    private lateinit var connection:ListenableFuture<MediaController>
    override fun onCreate(savedInstanceState:Bundle?) {
        enableEdgeToEdge()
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
/** A top-level destination shown in the navigation bar or rail. */
private class Destination(val page:String,val label:String,val icon:ImageVector)
private val destinations=listOf(
    Destination("home","Hôm nay",AppIcons.EventAvailable),
    Destination("search","Tìm",Icons.Outlined.Search),
    Destination("library","Thư viện",AppIcons.Folder),
    Destination("vocab","Sổ từ",AppIcons.Book),
)
/** Pages reached from a destination. They hide the navigation and show a back button. */
internal fun isTopLevel(page:String)=destinations.any { it.page==page }

/** Widest content for pushed pages on medium and expanded windows. */
private fun contentMax(page:String)=when(page) {
    "review" -> Dimens.reviewMax
    "quiz" -> Dimens.quizMax
    "licenses","restore" -> Dimens.secondaryMax
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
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
    val goBack={ if(m.selection!=null)m.closeLookup() else m.back() }
    BackHandler(m.page!="home" || m.selection!=null, goBack)
    fun open(p:String) {
        if(m.page=="search" && p!="search") finishSearchInput()
        m.closeLookup(); m.message="";m.navigate(p)
    }
    // One holder for every layout, so a width change keeps each page's saved state.
    val pages=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    OpenLearnTubeTheme {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val width=WidthClass.of(maxWidth)
            CompositionLocalProvider(LocalWidthClass provides width) {
                androidx.compose.material3.Surface(Modifier.fillMaxSize(),color=androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    val topLevel=isTopLevel(m.page)
                    val insets=WindowInsets.safeDrawing
                    // One tree for every width: the page keeps its composition position when the
                    // frame switches between bar and rail, so its saved state is restored in place.
                    Row(Modifier.fillMaxSize()) {
                        val rail=topLevel && width!=WidthClass.Compact
                        if(rail) NavigationRail(
                            Modifier.width(Dimens.rail).testTag("navigation-rail"),
                            containerColor=androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer,
                            windowInsets=insets.only(WindowInsetsSides.Vertical+WindowInsetsSides.Start),
                        ) {
                            // Short windows scroll the destinations so the last tab stays reachable.
                            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup(),horizontalAlignment=Alignment.CenterHorizontally) {
                                Spacer(Modifier.height(12.dp))
                                destinations.forEach { d -> NavItem(m,d) { open(d.page) } }
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            // The bar steps aside while typing so the field and results keep the space.
                            // isImeVisible can read true with the keyboard closed below API 30, so compare
                            // the IME inset with the system navigation inset it would otherwise cover.
                            val density=LocalDensity.current
                            val typing=WindowInsets.ime.getBottom(density)>WindowInsets.navigationBars.getBottom(density)
                            val bar=topLevel && width==WidthClass.Compact && !typing
                            val sides=when {
                                rail -> WindowInsetsSides.Vertical+WindowInsetsSides.End
                                bar -> WindowInsetsSides.Top+WindowInsetsSides.Horizontal
                                else -> WindowInsetsSides.Vertical+WindowInsetsSides.Horizontal
                            }
                            PageArea(m,Modifier.weight(1f).windowInsetsPadding(insets.only(sides)),width,topLevel,goBack,history,cards,packs,due,reviewed,day,pages,::finishSearchInput)
                            if(bar) NavigationBar(Modifier.testTag("navigation-bar"),containerColor=androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer) {
                                destinations.forEach { d -> NavItem(m,d) { open(d.page) } }
                            }
                        }
                    }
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
}

/** One navigation entry. Screen readers hear a tab with its label and whether it is shown. */
@Composable private fun RowScope.NavItem(m:Desk,d:Destination,open:()->Unit) =
    NavigationBarItem(
        selected=m.page==d.page,onClick=open,
        icon={Icon(d.icon,contentDescription=null)},label={Text(d.label,style=androidx.compose.material3.MaterialTheme.typography.labelMedium)},
        modifier=navSemantics(m,d,open),
        colors=navBarColors(),
    )

@Composable private fun ColumnScope.NavItem(m:Desk,d:Destination,open:()->Unit) =
    NavigationRailItem(
        selected=m.page==d.page,onClick=open,
        icon={Icon(d.icon,contentDescription=null)},label={Text(d.label,style=androidx.compose.material3.MaterialTheme.typography.labelMedium)},
        modifier=navSemantics(m,d,open).padding(vertical=4.dp),
        colors=NavigationRailItemDefaults.colors(
            indicatorColor=androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor=androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
            unselectedIconColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )

@Composable private fun navBarColors()=NavigationBarItemDefaults.colors(
    indicatorColor=androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
    selectedIconColor=androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
    unselectedIconColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable private fun navSemantics(m:Desk,d:Destination,open:()->Unit)=
    Modifier.semantics { selected=m.page==d.page }.buttonSemantics(d.label,true,remember { ButtonFocus() },Role.Tab,open)

/** Shared status rows and the current page, with a back button on pushed pages. */
@Composable private fun PageArea(
    m:Desk,modifier:Modifier,width:WidthClass,topLevel:Boolean,goBack:()->Unit,
    history:List<Lesson>,cards:List<Card>,packs:List<OfflinePack>,due:List<Due>,reviewed:Int,day:Long,
    pages:androidx.compose.runtime.saveable.SaveableStateHolder,finishSearchInput:()->Unit,
) {
    Column(modifier.fillMaxSize()) {
        if(!topLevel) Row(Modifier.fillMaxWidth().heightIn(min=Dimens.touch).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=goBack,modifier=Modifier.buttonSemantics("Quay lại",true,remember { ButtonFocus() },onClick=goBack)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack,contentDescription=null)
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
        val max=contentMax(m.page)?.takeIf { width!=WidthClass.Compact }
        Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.TopCenter) {
            Box(if(max!=null) Modifier.widthIn(max=max).fillMaxWidth() else Modifier.fillMaxWidth()) {
                pages.SaveableStateProvider(m.page) { Page(m,history,cards,packs,due,reviewed,day,finishSearchInput) }
            }
        }
    }
}

@Composable private fun Page(
    m:Desk,history:List<Lesson>,cards:List<Card>,packs:List<OfflinePack>,due:List<Due>,reviewed:Int,day:Long,
    finishSearchInput:()->Unit,
) = when(m.page) {
    "watch" -> Watch(m)
    "library" -> Library(m,packs,history)
    "vocab" -> Vocab(m,cards)
    "review" -> Review(m,due,cards)
    "quiz" -> Quiz(m,cards)
    "licenses" -> Notices()
    "restore" -> RestorePage(m)
    else -> Column(Modifier.verticalScroll(rememberKeptScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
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
}
