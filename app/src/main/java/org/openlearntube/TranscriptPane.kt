package org.openlearntube

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.openlearntube.ui.AppIcons

/** How long the transcript stays where the learner scrolled it before it follows playback again. */
internal const val FOLLOW_PAUSE_MS=4000L

/**
 * When the transcript follows playback. A drag by the learner pauses following until the finger is
 * lifted and [pauseMs] have passed, so a fling and a moment of reading are not taken away.
 */
internal class FollowClock(private val pauseMs:Long=FOLLOW_PAUSE_MS) {
    private var dragging=false
    private var releasedAt:Long?=null
    fun dragStarted() { dragging=true }
    fun dragEnded(now:Long) { dragging=false; releasedAt=now }
    fun resume() { dragging=false; releasedAt=null }
    fun paused(now:Long):Boolean = dragging || releasedAt?.let { now-it<pauseMs }==true
}

/**
 * Whether the row at [row] must move into view, given the first and last rows wholly on screen.
 * The playing row also moves up once it reaches the last visible place, so the next line shows.
 */
internal fun followNeeded(row:Int,firstFull:Int,lastFull:Int):Boolean =
    row>=0 && (firstFull<0 || row<firstFull || row>=lastFull)

/** The list index to scroll to so one earlier line stays above the playing one for context. */
internal fun followIndex(row:Int,rowOffset:Int):Int = rowOffset+(row-1).coerceAtLeast(0)

/**
 * The lesson list: [header] as its first item, then the caption lines. When [follow] is on, the list
 * keeps the line in [playing] in view, except while the learner scrolls it by hand.
 */
@Composable internal fun TranscriptList(
    state:LazyListState,
    lines:List<Line>,
    playing:Line?,
    showLines:Boolean,
    follow:Boolean,
    screenReader:Boolean,
    onChoose:(Line)->Unit,
    modifier:Modifier=Modifier,
    header:@Composable ()->Unit,
) {
    val clock=remember { FollowClock() }
    var movedByHand by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        state.interactionSource.interactions.collect {
            when(it) {
                is DragInteraction.Start -> { clock.dragStarted(); movedByHand=true }
                is DragInteraction.Stop, is DragInteraction.Cancel -> clock.dragEnded(System.currentTimeMillis())
            }
        }
    }
    val row=if(showLines) playing?.let(lines::indexOf) ?: -1 else -1
    // A screen reader keeps its place: moving the list under it would move its focus.
    val following=follow && !screenReader
    var resumed by remember { mutableIntStateOf(0) }
    LaunchedEffect(row,following,resumed) {
        if(!following || row<0 || clock.paused(System.currentTimeMillis())) return@LaunchedEffect
        val full=state.layoutInfo.let { info ->
            info.visibleItemsInfo.filter { it.offset>=info.viewportStartOffset && it.offset+it.size<=info.viewportEndOffset }
        }
        if(followNeeded(row+1,full.firstOrNull()?.index ?: -1,full.lastOrNull()?.index ?: -1))
            state.animateScrollToItem(followIndex(row,1))
        movedByHand=false
    }
    Box(modifier) {
        LazyColumn(Modifier.fillMaxSize().testTag("lesson-list"),state=state,contentPadding=PaddingValues(bottom=12.dp)) {
            item { header() }
            if(showLines) itemsIndexed(lines) { _,line ->
                TranscriptRow(line,line==playing,if(screenReader) "Nghe câu này một lần" else "Phát từ câu này") { onChoose(line) }
            }
        }
        val offScreen by remember(row) {
            derivedStateOf { row>=0 && state.layoutInfo.visibleItemsInfo.none { it.index==row+1 } }
        }
        // Resuming scrolls at once instead of waiting for the next line.
        if(following && movedByHand && offScreen) StudyButton("Về câu đang phát",AppIcons.GraphicEq,Emphasis.Tonal,
            modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=8.dp)) {
            clock.resume(); resumed++
        }
    }
}
