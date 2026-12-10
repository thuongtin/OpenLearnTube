package org.openlearntube

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import kotlinx.coroutines.delay

/** Where the lesson in the player is now, read from the running playback service. */
internal data class LiveStop(val id:String,val position:Long,val playing:Boolean,val ended:Boolean=false,val failed:Boolean=false)

/**
 * Whether Today's resume card for lesson [id] only repeats the "Đang mở" strip: the strip shows
 * that lesson ([open]) and continuing it would pick up the live place, which the strip already
 * returns to. A lesson heard to the end keeps its card, since continuing it starts over, and so does a
 * lesson whose player failed (an expired link, say): the strip can only retry that item, while
 * continuing opens the lesson again and can find a fresh link or an offline copy. So does a streamed
 * lesson with a saved pack ([packWaiting]), downloaded while it played: continuing opens the pack at the
 * live place, while the strip only returns to the stream. So does a lesson with a sentence [cue] (a loop,
 * say): the strip's Play resumes that sentence, while continuing plays the lesson on from the live place.
 */
internal fun resumeRepeatsStrip(id:String,open:String?,live:LiveStop?,packWaiting:Boolean=false,cue:Boolean=false)=
    open==id && live?.id==id && !live.ended && !live.failed && !packWaiting && !cue

/**
 * The resume line for a lesson. The stored stop is saved at checkpoints, so for the lesson that
 * is loaded in the player the live position wins, and a lesson that is still playing says so
 * instead of claiming it stopped.
 */
internal fun resumeLine(id:String,stored:Long,live:LiveStop?):String=when {
    live==null || live.id!=id -> "Dừng ở ${clock(stored)}"
    live.playing -> "Đang phát · ${clock(live.position)}"
    else -> "Dừng ở ${clock(live.position)}"
}

/**
 * The status line of the strip under every page: whether the open lesson plays and where it is,
 * in the words of [resumeLine], or only that a lesson is open while its place is unknown.
 */
internal fun stripLine(position:Long,playing:Boolean):String=when {
    position<0 -> "Đang mở"
    playing -> "Đang phát · ${clock(position)}"
    else -> "Dừng ở ${clock(position)}"
}

/**
 * Playing as the learner sees it: buffering after Play still counts, an ended lesson does not, and neither does one
 * held silent by a [suppression] such as a call taking audio focus, which keeps play requested while nothing moves.
 */
internal fun playingNow(playWhenReady:Boolean,state:Int,suppression:Int=Player.PLAYBACK_SUPPRESSION_REASON_NONE)=
    playWhenReady && suppression==Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
        (state==Player.STATE_READY || state==Player.STATE_BUFFERING)

/**
 * Whether opening lesson [id] again continues from the player's live position rather than the saved stop:
 * only for the lesson [loaded] in the player, before it ended, and not when the player holds only a card's
 * sentence heard in place ([sample]), whose position says nothing about where the learner stopped.
 */
internal fun resumesLive(loaded:String?,id:String,ended:Boolean,sample:Boolean)=loaded==id && !ended && !sample

/**
 * Whether opening lesson [id] again starts over because the learner heard it to the end: only when the
 * player holds that lesson [ended], and not when what ended was a card's sentence heard in place
 * ([sample]), which says nothing about where the learner stopped in the lesson.
 */
internal fun restartsCompleted(loaded:String?,id:String,ended:Boolean,sample:Boolean)=loaded==id && ended && !sample

/** The live stop of the lesson in the player, refreshed every second while shown. */
@Composable internal fun rememberLiveStop():LiveStop? {
    val service by Playback.running.collectAsState()
    // Read once while composing too, so the first frame already knows the live lesson.
    var live by remember(service) { mutableStateOf(service.liveStop()) }
    LaunchedEffect(service) {
        while(true) {
            live=service.liveStop()
            delay(1000)
        }
    }
    return live
}

private fun Playback?.liveStop():LiveStop? {
    val running=this ?: return null
    // A card's sentence heard in place is not the lesson's live place.
    if(running.sample) return null
    val source=running.source ?: return null
    return runCatching {
        val engine=running.engine
        LiveStop(source.id,engine.currentPosition,playingNow(engine.playWhenReady,engine.playbackState,engine.playbackSuppressionReason),
            engine.playbackState==Player.STATE_ENDED,engine.playerError!=null)
    }.getOrNull()
}
