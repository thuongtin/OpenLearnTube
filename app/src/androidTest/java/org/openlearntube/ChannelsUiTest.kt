package org.openlearntube

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** The channel pages on the real app frame; only the channel source is replaced. */
class ChannelsUiTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private lateinit var desk:Desk
    private val a="UCHaHD477h-FeBbVh9Sh7syA"
    private val source=ChannelBoardTest.FakeChannels().apply {
        pages[a]=ChannelPage(a,"Fixture English","fixtureenglish",listOf(
            ListedVideo("fixtvid0001","Phrasal verbs at work",754,System.currentTimeMillis()-3*3_600_000,false,CaptionState.EN_MANUAL),
            ListedVideo("fixtvid0002","Weather words",300,System.currentTimeMillis()-5*86_400_000L,true,CaptionState.NO_EN),
            ListedVideo("fixtvid0003","News review",620,System.currentTimeMillis()-9*86_400_000L,true),
        ))
    }
    private val switch=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Switch)
    private val tab=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Tab)

    /** Image requests per upload; the fake answers every one with a small real PNG. */
    private val imageAsks=ConcurrentHashMap<String,AtomicInteger>()
    private val png:ByteArray by lazy {
        val out=ByteArrayOutputStream()
        Bitmap.createBitmap(32,18,Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }.compress(Bitmap.CompressFormat.PNG,100,out)
        out.toByteArray()
    }
    private val images:(String)->ByteArray? = { id -> imageAsks.getOrPut(id) { AtomicInteger() }.incrementAndGet(); png }
    private val imageDir get()=File(ui.activity.cacheDir,"thumbnails")

    private fun forget()=runBlocking { StudyDb.get(ui.activity.application).channels().unfollow(a) }
    @Before fun before() { forget(); imageDir.deleteRecursively() }
    @After fun after() { forget(); imageDir.deleteRecursively() }

    /** A null size fills the real window, so "displayed" means visible on the device screen. */
    private fun show(width:Dp?=400.dp,height:Dp?=800.dp,fontScale:Float?=null) {
        ui.runOnUiThread {
            desk=Desk(ui.activity.application as Application,channelSource=source,hasNetwork={ true },thumbnailSource=images) { _,_->emptyList() }
        }
        ui.setContent {
            val base=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density,fontScale ?: base.fontScale)) {
                val frame=if(width==null || height==null) Modifier.fillMaxSize()
                    else Modifier.wrapContentSize(Alignment.TopStart,unbounded=true).requiredSize(width,height)
                Box(frame) { App(desk) }
            }
        }
        ui.onNode(hasText("Kênh") and tab).tap()
        ui.runOnIdle { assertEquals("channels",desk.page) }
    }

    /**
     * Activates a node the way an accessibility service does. The test frames are larger than the
     * 320x640 dp CI emulators, so injected touches can land outside the window.
     */
    private fun SemanticsNodeInteraction.tap()=performSemanticsAction(SemanticsActions.OnClick)
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    // The pages read channels and uploads from Room, which answers between test frames, so step a
    // frame before each look instead of asserting on the first composition.
    private fun present(m:SemanticsMatcher):Boolean {
        ui.mainClock.advanceTimeByFrame()
        return ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    }
    private fun waitFor(m:SemanticsMatcher)=ui.waitUntil(15_000) { present(m) }
    /** Waits until a lazy list can bring the node on screen; items below the fold are not composed yet. */
    private fun scrollTo(m:SemanticsMatcher)=ui.waitUntil(15_000) {
        runCatching { ui.onNode(hasScrollToIndexAction()).performScrollToNode(m) }.isSuccess
    }

    private fun shownImages():Int {
        ui.mainClock.advanceTimeByFrame()
        return ui.onAllNodes(hasTestTag(THUMBNAIL_TAG),useUnmergedTree=true).fetchSemanticsNodes().size
    }

    private fun followFixture() {
        button("Thêm kênh").tap()
        ui.onNode(hasSetTextAction()).performTextInput("youtube.com/@fixtureenglish")
        button("Theo dõi").tap()
        ui.waitUntil(15_000) { ui.runOnIdle { desk.page=="channel" && !desk.channels.busy } }
    }

    @Test fun emptyPageOffersAddAndImportWithoutRefresh() {
        show()
        waitFor(hasText("Chưa theo dõi kênh nào"))
        button("Làm mới").assertIsNotEnabled()
        button("Thêm kênh").assertIsEnabled()
        button("Nhập danh sách kênh từ tệp").assertIsEnabled()
        ui.onNode(hasText("Chỉ video có phụ đề tiếng Anh") and switch).assertIsOff()
        assertEquals(0,source.calls.get())
    }

    @Test fun addDialogRejectsVideoLinksBeforeAnyRequest() {
        show()
        button("Thêm kênh").tap()
        ui.onNode(hasSetTextAction()).performTextInput("https://youtu.be/dQw4w9WgXcQ")
        button("Theo dõi").tap()
        ui.onNodeWithText(ChannelBoard.NOT_A_CHANNEL).assertExists()
        assertEquals(0,source.calls.get())
        button("Hủy").tap()
    }

    @Test fun followListsUploadsWithCaptionMarksAndUnfollowReturns() {
        show()
        followFixture()
        waitFor(hasText("Fixture English") and isHeading())
        ui.onNodeWithText("Đã theo dõi Fixture English.").assertExists()
        // One button per upload; screen readers hear length, date, captions and the mark.
        val first=hasText("Phrasal verbs at work") and hasClickAction()
        waitFor(first)
        ui.onNode(first).assert(hasText("12:34, 3 giờ trước, có phụ đề tiếng Anh thủ công"))
        ui.onNode(hasText("Weather words") and hasClickAction()).assert(hasText("5:00, khoảng 5 ngày trước, không có phụ đề tiếng Anh"))
        // The short visual tag is replaced by the spoken words above for screen readers.
        ui.onNodeWithText("EN · thủ công",useUnmergedTree=true).assertExists()
        ui.onNode(hasText("Kiểm tra phụ đề tiếng Anh: News review") and hasClickAction()).assertIsEnabled()

        // Back to the feed: the filter keeps only the upload known to have English captions.
        ui.runOnIdle { desk.back() }
        ui.runOnIdle { assertEquals("channels",desk.page) }
        // The feed lists uploads below its header, so a lazy row may not be composed until scrolled to.
        scrollTo(hasText("Weather words") and hasClickAction())
        ui.onNode(hasText("Chỉ video có phụ đề tiếng Anh") and switch).tap().assertIsOn()
        waitFor(hasText("Phrasal verbs at work"))
        ui.onAllNodes(hasText("Weather words")).assertCountEquals(0)
        ui.onNode(hasText("Kiểm tra phụ đề của 1 video mới nhất chưa rõ") and hasClickAction()).assertExists()

        // Unfollowing asks first, then leaves the channel page.
        ui.runOnIdle { desk.openChannel(a) }
        // The channel page draws nothing until Room has answered with the followed channels.
        waitFor(hasText("Bỏ theo dõi Fixture English") and hasClickAction())
        button("Bỏ theo dõi Fixture English").tap()
        ui.onNodeWithText("Bỏ theo dõi kênh?").assertExists()
        ui.onAllNodes(hasText("Bỏ theo dõi") and hasClickAction()).filterToOne(hasAnyAncestor(isDialog())).tap()
        ui.waitUntil(10_000) { runBlocking { desk.channels.dao.channel(a)==null } }
        ui.runOnIdle { assertEquals("channels",desk.page) }
    }

    @Test fun uploadsShowTheirImageFetchedOnceAndKeptOnDisk() {
        show()
        followFixture()
        // The channel page lists three uploads, each with its own image in place of the placeholder.
        ui.waitUntil(15_000) { shownImages()==3 }
        ui.runOnIdle { desk.back() }
        scrollTo(hasText("News review") and hasClickAction())
        ui.waitUntil(15_000) { shownImages()>=1 }
        // The feed reuses what the channel page loaded: one request per upload in all.
        assertEquals(setOf("fixtvid0001","fixtvid0002","fixtvid0003"),imageAsks.keys)
        assertTrue(imageAsks.values.all { it.get()==1 })
        assertTrue(File(imageDir,"fixtvid0001.jpg").length()>0)
    }

    @Test fun aSlotGivenAnotherVideoDropsTheOldImage() {
        // A refresh can hand a list slot a different upload; it must not keep the previous one's image.
        val thumbs=Thumbnails(ThumbnailStore(imageDir,{ id -> if(id=="fixtvid0001") png else null }))
        val id=mutableStateOf("fixtvid0001")
        ui.setContent { VideoThumbnail(id.value,thumbs) }
        ui.waitUntil(15_000) { shownImages()==1 }
        ui.runOnIdle { id.value="fixtvid0009" }
        ui.waitForIdle()
        assertEquals("the new upload has no image, so the placeholder shows",0,shownImages())
        ui.runOnIdle { id.value="fixtvid0001" }
        ui.waitUntil(15_000) { shownImages()==1 }
    }

    @Test fun expandedWindowShowsChannelsBesideTheFeed() {
        show(width=1000.dp,height=760.dp)
        followFixture()
        ui.runOnIdle { desk.back() }
        waitFor(hasText("Kênh đang theo dõi (1)"))
        // The frame is wider than the test screen, so compare positions instead of visibility.
        val channels=ui.onNode(hasText("Fixture English") and hasClickAction()).assertExists().getUnclippedBoundsInRoot()
        val upload=ui.onNode(hasText("Phrasal verbs at work") and hasClickAction()).assertExists().getUnclippedBoundsInRoot()
        val heading=ui.onNodeWithText("Video mới").assertExists().getUnclippedBoundsInRoot()
        assertTrue("uploads sit right of the channel list",upload.left>=channels.right && heading.left>=channels.right)
        assertTrue("both lists start at the same height",upload.top<channels.bottom && channels.top<upload.bottom)
        // No segmented switch on wide windows: both lists are already visible.
        ui.onAllNodes(hasText("Kênh (1)")).assertCountEquals(0)
    }

    @Test fun doubleFontKeepsEveryActionReachable() {
        show(width=null,height=null,fontScale=2f)
        followFixture()
        // Large text drops the image and wraps the title instead of clipping the row.
        val first=hasText("Phrasal verbs at work") and hasClickAction()
        scrollTo(first)
        ui.onNode(first).assertIsDisplayed()
        assertEquals(0,shownImages())
        assertTrue(imageAsks.isEmpty())
        ui.runOnIdle { desk.back() }
        for(label in listOf("Làm mới","Thêm kênh","Nhập danh sách kênh từ tệp")) {
            scrollTo(hasText(label) and hasClickAction())
            // Refresh is off until Room reports the followed channel to the page it came back to.
            waitFor(hasText(label) and hasClickAction() and isEnabled())
            button(label).assertIsDisplayed().assertIsEnabled()
        }
        val channelsTab=hasText("Kênh (1)") and hasClickAction()
        scrollTo(channelsTab)
        ui.onNode(channelsTab).assertIsDisplayed().tap()
        waitFor(hasText("Fixture English") and hasClickAction())
        assertEquals(ChannelProblem.NONE,runBlocking { desk.channels.dao.channel(a)?.problem })
    }

    @Test fun shortWideWindowScrollsTheHeaderWithTheLists() {
        show(width=900.dp,height=300.dp)
        followFixture()
        ui.runOnIdle { desk.back() }
        // The follow banner stays up; the lists are still reachable because everything scrolls together.
        waitFor(hasText("Đã theo dõi Fixture English."))
        val upload=hasText("Phrasal verbs at work") and hasClickAction()
        scrollTo(upload)
        ui.onNode(upload).assertIsDisplayed()
        val channelsTab=hasText("Kênh (1)") and hasClickAction()
        scrollTo(channelsTab)
        ui.onNode(channelsTab).tap()
        val row=hasText("Fixture English") and hasClickAction()
        scrollTo(row)
        ui.onNode(row).assertIsDisplayed().tap()
        ui.runOnIdle { assertEquals("channel",desk.page) }
    }

    @Test fun channelOpenedFromThePlayerReturnsToTheLesson() {
        show()
        ui.runOnIdle {
            desk.navigate("search")
            desk.watch()
            desk.openChannel(a)
            assertEquals("channel",desk.page)
            desk.back()
            assertEquals("watch",desk.page)
            // The player keeps its own way back to where the lesson was opened.
            desk.back()
            assertEquals("search",desk.page)
        }
    }

    /**
     * The strip under a channel page returns to the player that opened the channel the way Back does, so
     * Back from the player still goes straight to where the lesson was opened; from any other channel it
     * opens the player above the channel.
     */
    @Test fun stripReturnsToThePlayerThatOpenedTheChannelWithoutStackingIt() {
        show()
        ui.runOnIdle {
            desk.navigate("search")
            desk.watch()
            desk.openChannel(a)
            desk.returnToPlayer()
            assertEquals("watch",desk.page)
            desk.back()
            assertEquals("search",desk.page)

            desk.navigate("channels")
            desk.openChannel(a)
            desk.returnToPlayer()
            assertEquals("watch",desk.page)
            desk.back()
            assertEquals("channel",desk.page)
            desk.back()
            assertEquals("channels",desk.page)
        }
    }

    @Test fun channelReopenedFromItsOwnUploadKeepsTheFeedAsBack() {
        show()
        ui.runOnIdle {
            desk.navigate("channels")
            desk.openChannel(a)
            desk.watch()
            // "Open channel" in a player that the channel page opened pops the player.
            desk.openChannel(a)
            assertEquals("channel",desk.page)
            desk.back()
            assertEquals("channels",desk.page)
        }
    }

    @Test fun sharedChannelLinkWaitsForConfirmation() {
        show()
        ui.runOnIdle { desk.receiveSharedText("https://www.youtube.com/@fixtureenglish") }
        ui.onNodeWithText("Theo dõi kênh được chia sẻ?").assertExists()
        ui.onNodeWithText("https://www.youtube.com/@fixtureenglish").assertExists()
        assertEquals(0,source.calls.get())
        button("Hủy").tap()
        ui.onAllNodes(hasText("Theo dõi kênh được chia sẻ?")).assertCountEquals(0)
        assertEquals(0,source.calls.get())
        assertEquals(null,runBlocking { desk.channels.dao.channel(a) })

        ui.runOnIdle { desk.receiveSharedText("https://www.youtube.com/@fixtureenglish") }
        ui.onAllNodes(hasText("Theo dõi") and hasClickAction()).filterToOne(hasAnyAncestor(isDialog())).tap()
        ui.waitUntil(15_000) { ui.runOnIdle { desk.page=="channel" && !desk.channels.busy } }
        waitFor(hasText("Fixture English") and isHeading())
    }

    private val intro="Video mới từ các kênh bạn theo dõi"

    /** True when [inner]'s vertical centre lies within [outer]'s top and bottom, so they share a row. */
    private fun sameRow(outer:androidx.compose.ui.unit.DpRect,inner:androidx.compose.ui.unit.DpRect)=
        (inner.top+inner.bottom)/2 in outer.top..outer.bottom

    @Test fun headerActionsShareTheTitleRowAndTheIntroLeavesOnceFollowing() {
        show()
        waitFor(hasText("Chưa theo dõi kênh nào"))
        val title=ui.onNode(hasText("Kênh của tôi") and isHeading()).getUnclippedBoundsInRoot()
        for(label in listOf("Làm mới","Thêm kênh","Nhập danh sách kênh từ tệp"))
            assertTrue("$label sits on the title row",sameRow(title,button(label).getUnclippedBoundsInRoot()))
        ui.onNodeWithText(intro,substring=true).assertExists()
        followFixture()
        ui.runOnIdle { desk.back() }
        waitFor(hasText("Phrasal verbs at work") and hasClickAction())
        ui.onAllNodesWithText(intro,substring=true).assertCountEquals(0)
    }

    @Test fun captionFilterShowsOnlyWithTheUploads() {
        show()
        followFixture()
        ui.runOnIdle { desk.back() }
        waitFor(hasText("Chỉ video có phụ đề tiếng Anh") and switch)
        val channelsTab=hasText("Kênh (1)") and hasClickAction()
        scrollTo(channelsTab)
        ui.onNode(channelsTab).tap()
        waitFor(hasText("Fixture English") and hasClickAction())
        ui.onAllNodes(hasText("Chỉ video có phụ đề tiếng Anh") and switch).assertCountEquals(0)
    }

    @Test fun channelPageKeepsNameAndActionsInItsBar() {
        show()
        followFixture()
        waitFor(hasText("Fixture English") and isHeading())
        val back=button("Quay lại").getUnclippedBoundsInRoot()
        val name=ui.onNode(hasText("Fixture English") and isHeading()).getUnclippedBoundsInRoot()
        assertTrue("the name sits on the back button's row",sameRow(back,name))
        assertTrue("the handle line shares the bar",
            sameRow(back,ui.onNodeWithText("@fixtureenglish",substring=true).getUnclippedBoundsInRoot()))
        for(label in listOf("Làm mới kênh này","Bỏ theo dõi Fixture English"))
            assertTrue("$label sits on the bar",sameRow(back,button(label).getUnclippedBoundsInRoot()))
    }

    private fun closeBesideText():Boolean {
        waitFor(hasText("Đã theo dõi Fixture English."))
        val text=ui.onNodeWithText("Đã theo dõi Fixture English.").getUnclippedBoundsInRoot()
        return sameRow(text,button("Đóng").getUnclippedBoundsInRoot())
    }

    @Test fun wideBannerKeepsItsActionsOnTheMessageLine() {
        show(width=700.dp,height=800.dp)
        followFixture()
        assertTrue("a wide banner keeps Đóng on the message line",closeBesideText())
    }

    @Test fun phoneBannerGivesItsActionsTheirOwnLine() {
        show()
        followFixture()
        assertTrue("a phone banner gives Đóng its own line",!closeBesideText())
    }
}
