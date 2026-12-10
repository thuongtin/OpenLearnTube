package org.openlearntube

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util

/** Spoken and shown on the control that starts playback. */
internal const val PLAY_LABEL="Phát"

/** Spoken and shown on the control that pauses playback. */
internal const val PAUSE_LABEL="Tạm dừng"

/**
 * Whether the play/pause control should offer Pause: playback is requested and not over. It follows
 * Media3's own rule, so the in-app control agrees with the notification and the system controls.
 */
@OptIn(UnstableApi::class)
internal fun Player.offersPause():Boolean=!Util.shouldShowPlayButton(this)

/** Starts or pauses playback as Media3's own play/pause button does, replaying from the start after the end. */
@OptIn(UnstableApi::class)
internal fun Player.togglePlay() { Util.handlePlayPauseButtonAction(this) }

/** [offersPause] for [player], kept current by the player's events. False with no player. */
@Composable internal fun rememberOffersPause(player:Player?):Boolean {
    var pause by remember(player) { mutableStateOf(player?.offersPause()==true) }
    DisposableEffect(player) {
        val p=player ?: return@DisposableEffect onDispose {}
        val listener=object:Player.Listener {
            override fun onEvents(player:Player,events:Player.Events) { pause=player.offersPause() }
        }
        p.addListener(listener)
        pause=p.offersPause()
        onDispose { p.removeListener(listener) }
    }
    return pause
}
