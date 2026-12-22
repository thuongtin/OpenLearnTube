package org.openlearntube

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

/**
 * Word timing in the lesson: the word being said lights up in the sentence card and in the
 * transcript without moving anything, at normal and at 200% text, and screen readers still hear
 * the plain sentence. Captions written by the device model carry their own label and note, and a
 * lesson the model can hear offers to do it and shows the job's progress.
 */
class WordHighlightUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun exists(m:SemanticsMatcher)=ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    private val desk get()=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }

    /** Lays the app out in a Pad-sized portrait frame with [scale] text, as LargeTextPlayerUiTest does. */
    private fun show(scale:Float) {
        val d=desk
        ui.runOnUiThread { ui.activity.setContent {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val width=668.dp; val height=1069.dp
                val fit=LocalDensity.current.density*minOf(1f,maxWidth/width,maxHeight/height)
                CompositionLocalProvider(LocalDensity provides Density(fit,scale)) {
                    Box(Modifier.wrapContentSize(Alignment.TopStart,unbounded=true).requiredSize(width,height)) { App(d) }
                }
            }
        } }
    }

    /** Opens the sample lesson in study mode, paused at the start. */
    private fun openSample() {
        button("Học thử bài mẫu").performScrollTo().performClick()
        ui.waitUntil(15_000) { exists(hasText("Tắt chế độ Học") and hasClickAction()) }
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(0) } }
        ui.waitUntil(10_000) { exists(hasText("learn") and hasClickAction()) }
    }

    /** The open lesson with evenly spaced word timing on each cue, as an aligned result would have. */
    private fun timed(model:String?=null):Video = ui.runOnIdle {
        val v=Playback.activeSource.value!!
        val en=v.en!!
        val lines=en.lines.map { l ->
            val n=tokens.findAll(l.text).count()
            val step=(l.end-l.start)/n
            l.copy(words=List(n) { WordTime(l.start+it*step,l.start+(it+1)*step-1) })
        }
        v.copy(en=en.copy(lines=lines,model=model))
    }

    private fun publish(v:Video) {
        ui.runOnIdle { Playback.activeSource.value=v }
        settle()
    }

    private fun seek(time:Long) {
        ui.runOnIdle { Playback.running.value!!.engine.seekTo(time) }
        settle()
    }

    /** The samplers and the colour fade run on the test clock. */
    private fun settle() {
        ui.mainClock.advanceTimeBy(400)
        ui.waitForIdle()
    }

    // captureToImage copies the window with PixelCopy, which API 24 and 25 do not have. There the
    // test still checks that nothing moves and that screen readers hear the sentence.
    private val drawable=Build.VERSION.SDK_INT>=26

    private fun colours(n:SemanticsNodeInteraction):Map<Int,Int> {
        if(!drawable) return emptyMap()
        val map=n.captureToImage().toPixelMap()
        val c=HashMap<Int,Int>()
        for(x in 0 until map.width) for(y in 0 until map.height) c.merge(map[x,y].hashCode(),1,Int::plus)
        return c
    }

    /** Colours that cover a good part of [after] but hardly any of [before]. */
    private fun added(before:Map<Int,Int>,after:Map<Int,Int>):Set<Int> {
        val total=after.values.sum()
        return after.filter { (k,v) -> v>=total/100 && (before[k] ?: 0)<total/1000 }.keys
    }

    /** A word chip of the sentence card, which is pinned above the transcript when there is room for it. */
    private fun card(list:SemanticsNodeInteraction,chip:SemanticsMatcher):SemanticsNodeInteraction {
        val pinned=chip and !hasAnyAncestor(hasTestTag("lesson-list"))
        if(exists(pinned)) return ui.onNode(pinned).performScrollTo()
        list.performScrollToNode(chip)
        return ui.onNode(chip)
    }

    private fun highlightFollowsTheClock(scale:Float) {
        if(scale!=1f) show(scale)
        openSample()
        val v=timed()
        val first=v.en!!.lines.first()
        val words=tokens.findAll(first.text).toList()
        val learn=words.indexOfFirst { it.value=="learn" }
        assertTrue("the first cue says learn",learn>=0)
        val other=if(learn==0) 1 else 0
        seek(first.words[learn].start+1)
        val list=ui.onNodeWithTag("lesson-list")
        val chipMatch=hasText("learn") and hasClickAction()
        val rowMatch=hasText(first.text) and hasClickAction() and isSelected()
        // A short window scrolls the card with the transcript, so bring each into view before drawing it.
        fun chip()=card(list,chipMatch)
        fun row()=list.performScrollToNode(rowMatch).let { ui.onNode(rowMatch) }
        val chipSize=chip().getUnclippedBoundsInRoot().let { it.width to it.height }
        val chipPlain=colours(chip())
        val rowSize=row().getUnclippedBoundsInRoot().let { it.width to it.height }
        val rowPlain=colours(row())
        // The timing arrives while the playhead is on the word.
        publish(v)
        val chipLit=added(chipPlain,colours(chip()))
        assertTrue("the spoken chip changes colour",!drawable || chipLit.isNotEmpty())
        // Highlighting changes colours only: nothing grows or wraps.
        assertEquals(chipSize,chip().getUnclippedBoundsInRoot().let { it.width to it.height })
        val rowLit=added(rowPlain,colours(row()))
        assertTrue("the spoken word changes colour in the transcript",!drawable || rowLit.isNotEmpty())
        assertEquals(rowSize,row().getUnclippedBoundsInRoot().let { it.width to it.height })
        // Screen readers hear the same sentence.
        row().assert(hasText(first.text))
        // Another word of the cue takes the colour away from this chip.
        seek(first.words[other].start+1)
        assertTrue("the chip goes back",added(chipPlain,colours(chip())).isEmpty())
        Log.i("OLT-WordHighlight","scale=$scale drawn=$drawable chipLit=${chipLit.size} rowLit=${rowLit.size} stable=true")
    }

    @Test fun theSpokenWordLightsUpWithoutMovingAnything() = highlightFollowsTheClock(1f)

    @Test fun theSpokenWordLightsUpAtLargeText() = highlightFollowsTheClock(2f)

    @Test fun aLoopedSentenceLightsItsLastWordUntilTheNextOneBegins() {
        openSample()
        // The first sentence's caption stays up to 4.5 s, past the start of the second at 3 s.
        val base=ui.runOnIdle { Playback.activeSource.value!! }
        val lines=base.en!!.lines.mapIndexed { i,l -> if(i==0) l.copy(end=4_500) else l }
        val untimed=base.copy(en=base.en!!.copy(lines=lines))
        publish(untimed)
        val first=lines.first()
        // Loop it and hold the playhead in its last word, just before the second sentence is said.
        val stop=CueStop.of(lines,first)
        ui.runOnIdle { Playback.running.value!!.apply { listen(first,true);engine.pause();engine.seekTo(stop-70) } }
        settle()
        val chipMatch=hasText("word") and hasClickAction()
        val rowMatch=hasText(first.text) and hasClickAction() and isSelected()
        val list=ui.onNodeWithTag("lesson-list")
        fun chip()=card(list,chipMatch)
        fun row()=list.performScrollToNode(rowMatch).let { ui.onNode(rowMatch) }
        val chipPlain=colours(chip())
        val rowPlain=colours(row())
        // Word timing as alignment places it: inside each cue's speech, which ends where the next cue starts.
        publish(untimed.copy(en=untimed.en!!.copy(lines=lines.mapIndexed { i,l ->
            val n=tokens.findAll(l.text).count()
            val step=(CueStop.speechEnd(lines,i)-l.start)/n
            l.copy(words=List(n) { WordTime(l.start+it*step,l.start+(it+1)*step-1) })
        })))
        ui.runOnIdle { assertEquals(first.text,Playback.running.value!!.studied?.text) }
        assertTrue("the looped sentence's word lights up on the card",!drawable || added(chipPlain,colours(chip())).isNotEmpty())
        assertTrue("and in the transcript",!drawable || added(rowPlain,colours(row())).isNotEmpty())
        // Past the stop the second sentence is being said, though the first caption is still up.
        seek(3_700)
        ui.runOnIdle { assertNull(Playback.running.value!!.studied) }
        ui.runOnIdle { Playback.running.value!!.continuous() }
    }

    @Test fun captionSetupOpenedFromALessonGoesBackToIt() {
        assumeTrue("this build carries no caption runner",File(context.applicationInfo.nativeLibraryDir,CrispAsr.BINARY).isFile)
        openSample()
        val d=desk
        val sample=ui.runOnIdle { Playback.activeSource.value!! }
        ui.runOnIdle { Playback.activeSource.value=sample.copy(id="olt-heard-back",title="Heard back",en=null) }
        val setup=hasText("Tạo lời EN bằng phụ đề trên máy") and hasClickAction()
        ui.waitUntil(5_000) { exists(setup) }
        ui.onNode(setup).performScrollTo().performClick()
        ui.waitUntil(5_000) { ui.runOnIdle { d.page=="captions" } }
        fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
        // Back lands on the lesson, where captioning can start, and the lesson keeps its own way back.
        back()
        ui.runOnIdle { assertEquals("watch",d.page) }
        ui.waitUntil(5_000) { exists(setup) }
        back()
        ui.runOnIdle { assertEquals("home",d.page) }
        // Opened from Settings, it goes back to Settings.
        ui.runOnIdle { d.navigate("settings");d.openCaptions() }
        ui.waitForIdle()
        back()
        ui.runOnIdle { assertEquals("settings",d.page) }
    }

    @Test fun aLookupStaysOpenWhenTheTimingArrives() {
        openSample()
        val v=timed()
        button("learn").performScrollTo().performClick()
        ui.waitUntil(10_000) { exists(hasText("Đóng bảng tra") and hasClickAction()) }
        val d=desk
        publish(v)
        assertTrue(exists(hasText("Đóng bảng tra") and hasClickAction()))
        ui.runOnIdle { assertEquals(v.en!!.lines.first(),d.selection?.cue) }
        button("Đóng bảng tra").performClick()
    }

    @Test fun captionsFromTheDeviceModelAreLabelled() {
        openSample()
        publish(timed(model=AsrModel.Q8.id))
        ui.waitUntil(5_000) { exists(hasText("Phụ đề tạo trên máy",substring=true)) }
        ui.onNodeWithText(DEVICE_TRACK_NOTE).performScrollTo().assertIsDisplayed()
    }

    private fun seed(dir:File,model:AsrModel) {
        dir.mkdirs()
        RandomAccessFile(File(dir,model.file),"rw").use { it.setLength(model.bytes) }
        File(dir,model.file+".verified").writeText(model.sha256)
    }

    @Suppress("UNCHECKED_CAST")
    private val progress get()=CaptionJobs::class.java.getDeclaredField("_progress")
        .apply { isAccessible=true }.get(CaptionJobs) as MutableStateFlow<CaptionProgress?>

    @Test fun aLessonTheModelCanHearOffersCaptionsAndShowsTheJob() {
        assumeTrue("this build carries no caption runner",File(context.applicationInfo.nativeLibraryDir,CrispAsr.BINARY).isFile)
        val prefs=context.getSharedPreferences("olt-asr",Context.MODE_PRIVATE)
        val dir=File(context.filesDir,"models")
        openSample()
        // The sample sentence is not something the model listens to.
        assertTrue(!exists(hasText("Highlight từng từ") and hasClickAction()))
        val d=desk
        val sample=ui.runOnIdle { Playback.activeSource.value!! }
        val lesson=sample.copy(id="olt-heard-test",title="Heard test")
        try {
            // Off and without a model: a lesson with captions offers nothing, one without links to the page.
            ui.runOnIdle { Playback.activeSource.value=lesson }
            ui.waitUntil(5_000) { ui.runOnIdle { d.video?.id==lesson.id } }
            ui.waitForIdle()
            assertTrue(!exists(hasTestTag("heard-offer")))
            ui.runOnIdle { Playback.activeSource.value=lesson.copy(en=null) }
            ui.waitUntil(5_000) { exists(hasText("Tạo lời EN bằng phụ đề trên máy") and hasClickAction()) }

            seed(dir,AsrModel.Q8)
            ui.runOnIdle { d.captions.turn(true);d.captions.refresh() }
            ui.waitUntil(5_000) { exists(hasText("Tạo phụ đề trên máy") and hasClickAction()) }
            ui.runOnIdle { Playback.activeSource.value=lesson }
            ui.waitUntil(5_000) { exists(hasText("Highlight từng từ") and hasClickAction()) }
            ui.onNode(hasText("Highlight từng từ") and hasClickAction()).performScrollTo().assertIsEnabled()

            // Another lesson's job holds the runner.
            progress.value=CaptionProgress("other","Other lesson",CaptionProgress.Stage.LISTEN,.5f)
            ui.waitUntil(5_000) { exists(hasText("Other lesson",substring=true)) }
            ui.onNode(hasText("Highlight từng từ") and hasClickAction()).assertIsNotEnabled()

            // This lesson's job: its stage, a bar and a way to stop.
            progress.value=CaptionProgress(lesson.id,lesson.title,CaptionProgress.Stage.LISTEN,.4f)
            ui.waitUntil(5_000) { exists(hasTestTag("heard-progress")) }
            ui.onNodeWithText("Model trên máy đang nghe…").performScrollTo().assertIsDisplayed()
            button("Hủy tạo phụ đề").assertIsDisplayed()
            progress.value=progress.value!!.copy(cooling=Cooling.HOT)
            ui.waitUntil(5_000) { exists(hasText("Máy đang nóng",substring=true)) }
            Log.i("OLT-WordHighlight","offerHiddenUntilOptIn=true offerShown=true busyDisabled=true progressShown=true")
        } finally {
            progress.value=null
            dir.deleteRecursively()
            prefs.edit().clear().commit()
            ui.runOnIdle { d.captions.turn(false);d.captions.refresh() }
        }
    }
}
