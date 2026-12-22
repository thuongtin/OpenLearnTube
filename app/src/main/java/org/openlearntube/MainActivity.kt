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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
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
import androidx.compose.ui.Alignment
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.OpenLearnTubeTheme
import org.openlearntube.ui.WidthClass
import org.openlearntube.ui.rememberKeptScrollState
import androidx.compose.ui.platform.LocalLayoutDirection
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
/** A top-level destination shown in the navigation bar or rail. */
private class Destination(val page:String,val label:String,val icon:ImageVector)
private val destinations=listOf(
    Destination("home","Hôm nay",AppIcons.EventAvailable),
    Destination("channels","Kênh",AppIcons.Subscriptions),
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
    "settings","licenses","restore","captions" -> Dimens.secondaryMax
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
    val history by remember(m){m.dao.history()}.collectOnMain(emptyList())
    // Null until the database answers, so Today can tell an empty notebook from a loading one.
    val cardsOrNull by remember(m){m.dao.cards()}.collectOnMain(null)
    val packs by remember(m){m.dao.packs()}.collectOnMain(emptyList())
    var day by remember { mutableLongStateOf(today()) }
    LaunchedEffect(Unit) { while(true) {day=today();delay(1000)} }
    val dueOrNull by remember(day){m.dao.due(day)}.collectOnMain(null)
    val reviewed by remember(day){m.dao.reviewed(day)}.collectOnMain(0)
    // Above the pages, so leaving review keeps its forgotten cards and Today can offer them.
    val sitting=rememberSaveable(saver=ReviewSitting.saver) { ReviewSitting(ReviewSession(day)) }
    // A sitting ends once nothing is left, on any page: a forgotten card deleted from Sổ từ must not carry its turns
    // into the next sitting. Both queries must have answered: with the cards still loading, no forgotten card would
    // look known. A grade restored without its write, or whose write failed after a recreation, is offered again. Read in a snapshot flow, so a grade does not
    // recompose the whole app.
    LaunchedEffect(sitting) {
        snapshotFlow { listOf(day,dueOrNull,cardsOrNull,m.sentGrades,sitting.on(day)) }.collect {
            val due=dueOrNull
            val cards=cardsOrNull
            if(due!=null && cards!=null) sitting.settle(day,due,cards.mapTo(HashSet()) { it.id },m.sentGrades)
        }
    }
    val view=LocalView.current
    // Speak each new status, including a repeat of the same text such as a second save.
    // A recreated activity does not repeat the banner it already showed.
    LaunchedEffect(m,view) { m.spoken.texts.collect { view.announce(it) } }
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
            val window=maxWidth
            val width=WidthClass.of(window)
            val openSettings:()->Unit={ m.closeLookup(false); m.message=""; m.openSettings() }
            CompositionLocalProvider(LocalWidthClass provides width,LocalOpenSettings provides openSettings) {
                androidx.compose.material3.Surface(Modifier.fillMaxSize(),color=androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    val topLevel=isTopLevel(m.page)
                    val insets=WindowInsets.safeDrawing
                    // One tree for every width: the page keeps its composition position when the
                    // frame switches between bar and rail, so its saved state is restored in place.
                    Row(Modifier.fillMaxSize()) {
                        val rail=topLevel && width!=WidthClass.Compact
                        // A side cutout or side navigation bar pads inside the rail, so it widens the rail
                        // instead of squeezing the labels.
                        val startInset=insets.asPaddingValues().calculateStartPadding(LocalLayoutDirection.current)
                        if(rail) NavigationRail(
                            Modifier.width(railWidth(window)+startInset).testTag("navigation-rail"),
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
                            PageArea(m,Modifier.weight(1f).windowInsetsPadding(insets.only(sides)),width,topLevel,goBack,history,cardsOrNull,packs,dueOrNull,reviewed,day,sitting,pages,::finishSearchInput,::open)
                            if(bar) NavigationBar(Modifier.testTag("navigation-bar"),containerColor=androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer) {
                                destinations.forEach { d -> NavItem(m,d) { open(d.page) } }
                            }
                        }
                    }
                }
                m.resumeAsk?.let { request ->
                    AppDialog("Mở nguồn trực tuyến?",{m.dismissResume(request)},actions={
                        StudyButton("Ở lại",emphasis=Emphasis.Text) { m.dismissResume(request) }
                        StudyButton("Mở YouTube",emphasis=Emphasis.Filled) { m.confirmResume(request) }
                    }) {
                        Text("Chưa có gói ngoại tuyến cho câu này. Khi tiếp tục, ứng dụng sẽ kết nối YouTube.",
                            style=androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            color=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
    RailItem(d.label,d.icon,m.page==d.page,navSemantics(m,d,open),open)

@Composable private fun navBarColors()=NavigationBarItemDefaults.colors(
    indicatorColor=androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
    selectedIconColor=androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
    unselectedIconColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable private fun navSemantics(m:Desk,d:Destination,open:()->Unit)=
    Modifier.semantics { selected=m.page==d.page }.buttonSemantics(d.label,true,remember { ButtonFocus() },Role.Tab,onClick=open)

/** The title, and an optional subtitle, of a pushed page; the watch page shows its own identity. */
private fun pageTitle(page:String):Pair<String,String?>? = when(page) {
    "review" -> "Ôn tập" to null
    "quiz" -> "Quiz từ sổ từ" to "Không đổi lịch ôn"
    "settings" -> "Cài đặt" to null
    "licenses" -> "Quyền riêng tư và giấy phép" to null
    "restore" -> "Khôi phục dữ liệu học" to null
    "captions" -> "Phụ đề trên máy" to null
    else -> null
}

/**
 * Pages that start over each time they are opened. A review card or quiz answer left revealed
 * must not greet the learner already turned over, so their saved state goes when they are left;
 * turning the screen keeps the page, and with it the state.
 */
internal val freshPages=setOf("review","quiz")

/** Shared status rows and the current page, with a back button and title on pushed pages. */
@Composable private fun PageArea(
    m:Desk,modifier:Modifier,width:WidthClass,topLevel:Boolean,goBack:()->Unit,
    history:List<Lesson>,cards:List<Card>?,packs:List<OfflinePack>,due:List<Due>?,reviewed:Int,day:Long,sitting:ReviewSitting,
    pages:androidx.compose.runtime.saveable.SaveableStateHolder,finishSearchInput:()->Unit,openTab:(String)->Unit,
) {
    var left by remember { mutableStateOf(m.page) }
    // Runs after the left page's content has gone and saved its state, so this drops that state.
    LaunchedEffect(m.page) {
        if(left!=m.page && left in freshPages) pages.removeState(left)
        left=m.page
    }
    Column(modifier.fillMaxSize()) {
        // The lesson's own bar also carries its title, study switch, bookmark and pack offer.
        if(m.page=="watch") WatchTopBar(m,goBack)
        else if(m.page=="channel") ChannelTopBar(m,goBack)
        else if(!topLevel) Row(Modifier.fillMaxWidth().heightIn(min=Dimens.topBar).padding(start=4.dp,end=16.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=goBack,modifier=Modifier.buttonSemantics("Quay lại",true,remember { ButtonFocus() },onClick=goBack)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack,contentDescription=null)
            }
            pageTitle(m.page)?.let { (title,subtitle) ->
                Column(Modifier.weight(1f).padding(start=4.dp)) {
                    Text(title,Modifier.semantics { heading() },style=androidx.compose.material3.MaterialTheme.typography.titleLarge)
                    if(subtitle!=null) Text(subtitle,style=androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color=androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if(m.busy) {
            m.opening?.let { step ->
                Text(step.progress,Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp)
                    .semantics { liveRegion=LiveRegionMode.Polite },
                    style=androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    color=androidx.compose.material3.MaterialTheme.colorScheme.primary)
            }
            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        // Keep the running transfer outside every scrollable destination.
        m.activeDownload?.let { download ->
            Box(Modifier.padding(horizontal=12.dp)) { DownloadProgress(download,m::cancelDownload) }
        }
        // An empty search result is shown by the search page itself; it is still announced.
        val searchOwnsMessage=m.page=="search" && m.noHits && m.message==NO_HITS
        val shown=m.message.isNotBlank() && !searchOwnsMessage
        val floating=shown && floatsOverPage(m.page,m.messageIsError,m.offline,m.retry!=null)
        if(shown && !floating)
            StatusBanner(m.message,m.messageIsError,m.offline,m.retry,{ m.message="" },Modifier.padding(horizontal=12.dp,vertical=4.dp),heading=m.failureHeading)
        val max=contentMax(m.page)?.takeIf { width!=WidthClass.Compact }
        Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.TopCenter) {
            Box(if(max!=null) Modifier.widthIn(max=max).fillMaxWidth() else Modifier.fillMaxWidth()) {
                pages.SaveableStateProvider(m.page) { Page(m,history,cards,packs,due,reviewed,day,sitting,finishSearchInput,openTab) }
            }
            // After the page, so it draws on top; a newer message replaces it and restarts its timer.
            if(floating) FloatingNotice(m.message,m.messageSerial,{ serial -> if(m.messageSerial==serial) m.message="" },
                Modifier.align(Alignment.BottomCenter).padding(bottom=NOTICE_CLEARANCE))
        }
        if(m.page!="watch") MiniPlayer(m)
    }
}

@Composable private fun Page(
    m:Desk,history:List<Lesson>,cards:List<Card>?,packs:List<OfflinePack>,due:List<Due>?,reviewed:Int,day:Long,
    sitting:ReviewSitting,finishSearchInput:()->Unit,openTab:(String)->Unit,
) = when(m.page) {
    "watch" -> Watch(m)
    "channels" -> ChannelsPage(m,history,cards.orEmpty())
    "channel" -> ChannelPage(m,history,cards.orEmpty())
    "library" -> Library(m,packs,history)
    "vocab" -> Vocab(m,cards.orEmpty(),due?.size ?: 0)
    "review" -> Review(m,due,cards,sitting,day)
    "quiz" -> Quiz(m,cards.orEmpty())
    "settings" -> SettingsPage(m)
    "licenses" -> Notices()
    "restore" -> RestorePage(m)
    "captions" -> CaptionSettings(m.captions)
    "search" -> SearchPage(m,finishSearchInput,openTab)
    else -> TodayPage(m,history,cards,due,reviewed,day,openTab,sitting,packs)
}
