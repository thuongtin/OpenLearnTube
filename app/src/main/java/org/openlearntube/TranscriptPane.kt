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

/**
 * Whether the learner holds the transcript where they scrolled it. A drag takes the list from playback,
 * and only the learner gives it back: by asking for the playing line, by choosing a line, or by ending a
 * scroll with the playing line in view. No timer returns it, so a paused lesson stays where it was read,
 * and playback reaching a line the learner left on screen does not take the list back either.
 */
internal class FollowHold {
    var held by mutableStateOf(false)
        private set
    private var scrolling=false
    fun dragStarted() { held=true }
    /** The list started or stopped moving; only the end of a scroll can give the list back. */
    fun scrollChanged(inProgress:Boolean,playingOnScreen:Boolean) {
        if(scrolling && !inProgress && playingOnScreen) held=false
        scrolling=inProgress
    }
    fun resume() { held=false }
}

/**
 * Whether the row at [row] must move into view, given the first and last rows wholly on screen.
 * The playing row also moves up once it reaches the last visible place, so the next line shows.
 */
internal fun followNeeded(row:Int,firstFull:Int,lastFull:Int):Boolean =
    row>=0 && (firstFull<0 || row<firstFull || row>=lastFull)

/** Whether the item at [index] is laid out with its bottom inside the list's viewport. */
private fun wholeOnScreen(state:LazyListState,index:Int):Boolean = state.layoutInfo.let { info ->
    info.visibleItemsInfo.firstOrNull { it.index==index }?.let { it.offset>=info.viewportStartOffset && it.offset+it.size<=info.viewportEndOffset }==true
}

/** The list index to scroll to so one earlier line stays above the playing one for context. */
internal fun followIndex(row:Int,rowOffset:Int):Int = rowOffset+(row-1).coerceAtLeast(0)

/**
 * The lesson list: [header] as its first item, then the caption lines. When [follow] is on, the list
 * keeps the line in [playing] in view, except after the learner scrolls it away by hand.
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
    /** The word of the playing line being said now, or -1. */
    spoken:()->Int={ -1 },
    header:@Composable ()->Unit,
) {
    val hold=remember { FollowHold() }
    LaunchedEffect(state) {
        state.interactionSource.interactions.collect { if(it is DragInteraction.Start) hold.dragStarted() }
    }
    val row=if(showLines) playing?.let(lines::indexOf) ?: -1 else -1
    val playingRow by rememberUpdatedState(row)
    // Scrolling back to the playing line hands the list back to playback; a new playing line does not.
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }
            .collect { moving -> hold.scrollChanged(moving,playingRow>=0 && wholeOnScreen(state,playingRow+1)) }
    }
    // A screen reader keeps its place: moving the list under it would move its focus.
    val following=follow && !screenReader
    var resumed by remember { mutableIntStateOf(0) }
    LaunchedEffect(row,following,resumed) {
        if(!following || row<0 || hold.held) return@LaunchedEffect
        val full=state.layoutInfo.let { info ->
            info.visibleItemsInfo.filter { it.offset>=info.viewportStartOffset && it.offset+it.size<=info.viewportEndOffset }
        }
        if(followNeeded(row+1,full.firstOrNull()?.index ?: -1,full.lastOrNull()?.index ?: -1)) {
            state.animateScrollToItem(followIndex(row,1))
            // An earlier line taller than the list leaves no room: the playing line comes first.
            if(!wholeOnScreen(state,row+1)) state.animateScrollToItem(row+1)
        }
    }
    Box(modifier) {
        LazyColumn(Modifier.fillMaxSize().testTag("lesson-list"),state=state,contentPadding=PaddingValues(bottom=12.dp)) {
            item { header() }
            if(showLines) itemsIndexed(lines) { _,line ->
                TranscriptRow(line,line==playing,if(screenReader) "Nghe câu này một lần" else "Phát từ câu này",spoken) {
                    // Choosing a line is asking for it: the list follows from there.
                    hold.resume(); onChoose(line)
                }
            }
        }
        val offScreen by remember(row) {
            derivedStateOf { row>=0 && state.layoutInfo.visibleItemsInfo.none { it.index==row+1 } }
        }
        // Resuming scrolls at once instead of waiting for the next line.
        if(following && hold.held && offScreen) StudyButton("Về câu đang phát",AppIcons.GraphicEq,Emphasis.Tonal,
            modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=8.dp)) {
            hold.resume(); resumed++
        }
    }
}
