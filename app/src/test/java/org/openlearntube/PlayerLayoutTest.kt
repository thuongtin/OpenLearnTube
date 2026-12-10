package org.openlearntube

import androidx.compose.ui.unit.dp
import io.kotest.property.Arb
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PlayerLayoutTest {
    @Test fun aspectNeedsAKnownFrame() {
        assertNull(videoAspect(0,0,1f))
        assertNull(videoAspect(1920,0,1f))
        assertEquals(16f/9f,videoAspect(1920,1080,1f)!!,1e-4f)
        // Anamorphic video reports its pixel ratio separately from the stored size.
        assertEquals(16f/9f,videoAspect(1440,1080,4f/3f)!!,1e-4f)
        // An unknown pixel ratio counts as square pixels.
        assertEquals(4f/3f,videoAspect(640,480,0f)!!,1e-4f)
    }

    @Test fun frameKeepsTheVideoShapeWithinItsLimits() { runBlocking {
        checkAll(Arb.int(120..2000),Arb.int(80..2000),Arb.float(.4f,3f)) { w,h,aspect ->
            val (fw,fh)=videoFrame(w.dp,h.dp,aspect)
            assertTrue("$fw > $w",fw.value<=w+.01f)
            assertTrue("$fh > $h",fh.value<=h+.01f)
            // No black bands: the frame has the video's own shape.
            assertEquals(aspect,fw.value/fh.value,aspect*1e-3f)
            // And it is as large as the limits allow: one side touches its limit.
            assertTrue(abs(fw.value-w)<.01f || abs(fh.value-h)<.01f)
        } }
    }

    @Test fun padPortraitVideoTakesTheFullWidth() {
        // Xiaomi Pad portrait is about 668dp wide; the study layout gives the player 40% of the lesson height.
        val (w,h)=videoFrame(668.dp,(960*STUDY_PLAYER_SHARE).dp,DEFAULT_VIDEO_ASPECT)
        assertEquals(668f,w.value,.01f)
        assertEquals(375.75f,h.value,.01f)
    }

    @Test fun aHandScrollHoldsTheListUntilTheLearnerGivesItBack() {
        val hold=FollowHold()
        assertFalse(hold.held)
        hold.dragStarted();hold.scrollChanged(true,false)
        assertTrue(hold.held)
        // Resting away from the playing line keeps the hold, however long the lesson waits.
        hold.scrollChanged(false,playingOnScreen=false)
        assertTrue(hold.held)
        // Playback reaching a line the resting list shows is not the learner giving it back.
        hold.scrollChanged(false,playingOnScreen=true)
        assertTrue(hold.held)
        // A scroll that ends with the playing line in view is.
        hold.dragStarted();hold.scrollChanged(true,false);hold.scrollChanged(false,playingOnScreen=true)
        assertFalse(hold.held)
        hold.dragStarted();hold.resume()
        assertFalse(hold.held)
    }

    @Test fun onlyTheLearnerReleasesAHold() { runBlocking {
        // 0 drag, 1 a scroll ends away from the playing line, 2 the list reports rest with the line in view,
        // 3 the chip or a chosen line.
        checkAll(Arb.list(Arb.int(0..3),0..20)) { events ->
            val hold=FollowHold()
            var moving=false
            var released=-1
            events.forEachIndexed { i,e -> when(e) {
                0 -> { hold.dragStarted(); hold.scrollChanged(true,false); moving=true }
                1 -> { hold.scrollChanged(false,false); moving=false }
                2 -> { if(moving) released=i; hold.scrollChanged(false,true); moving=false }
                else -> { hold.resume(); released=i }
            } }
            assertEquals(events.lastIndexOf(0)>released,hold.held)
        } }
    }

    @Test fun followMovesOnlyWhenThePlayingRowLeavesTheMiddle() {
        // Rows 3..9 are wholly on screen.
        assertFalse(followNeeded(-1,3,9))
        assertFalse(followNeeded(5,3,9))
        assertTrue(followNeeded(2,3,9))
        // The last visible place scrolls on so the next line is in view.
        assertTrue(followNeeded(9,3,9))
        assertTrue(followNeeded(12,3,9))
        // Nothing measured yet.
        assertTrue(followNeeded(0,-1,-1))
    }

    @Test fun followKeepsOneLineOfContextAbove() {
        assertEquals(1,followIndex(0,1))
        assertEquals(1,followIndex(1,1))
        assertEquals(5,followIndex(5,1))
        for(row in 0..200) assertTrue(followIndex(row,1) in 1..row+1)
    }

    @Test fun aPinnedCardAlwaysLeavesTheTranscriptItsRoom() { runBlocking {
        checkAll(Arb.int(300..1600),Arb.int(0..1600),Arb.int(80..400),Arb.int(60..300)) { lesson,space,transcript,card ->
            val max=pinnedCardMax(lesson.dp,space.dp,transcript.dp,card.dp) ?: return@checkAll
            assertTrue("$lesson tall lesson pinned",lesson.dp>=PIN_CARD_HEIGHT)
            assertTrue("$max leaves under $transcript in $space",space.dp-max>=transcript.dp)
            assertTrue("$max under $card",max>=card.dp)
            assertTrue("$max over 40% of $lesson",max<=lesson.dp*.4f)
        } }
    }

    @Test fun theNarrowAudioLessonScrollsItsCardWithTheTranscript() {
        // A 400 x 600 dp study pane at 130% text: the audio frame and its label take about 257 dp
        // and the footer about 114 dp, so pinning a 240 dp card would leave the transcript nothing.
        assertNull(pinnedCardMax(600.dp,229.dp,(160*1.3f).dp,(120*1.3f).dp))
        // A Pad in portrait still pins the card under its video.
        assertEquals(440.dp,pinnedCardMax(1100.dp,800.dp,160.dp,120.dp))
        assertEquals(400.dp,pinnedCardMax(1100.dp,560.dp,160.dp,120.dp))
        assertNull(pinnedCardMax(599.dp,1000.dp,160.dp,120.dp))
    }
}
