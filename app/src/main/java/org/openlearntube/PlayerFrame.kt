package org.openlearntube

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import org.openlearntube.ui.AppIcons

/** The frame shape used before the first video frame reports its size. */
internal const val DEFAULT_VIDEO_ASPECT=16f/9f

/** Width over height of a decoded video, with its pixel ratio, or null before a frame is known. */
internal fun videoAspect(width:Int,height:Int,pixelRatio:Float):Float? =
    if(width<=0 || height<=0) null else (width*(if(pixelRatio>0f) pixelRatio else 1f)/height).takeIf { it.isFinite() && it>0f }

/**
 * The player frame for an available width and height limit. The frame takes the video's own shape,
 * so it never draws black bands beside or above the picture: a frame limited by height narrows.
 */
internal fun videoFrame(maxWidth:Dp,maxHeight:Dp,aspect:Float):Pair<Dp,Dp> {
    val fullHeight=maxWidth/aspect
    return if(fullHeight<=maxHeight) maxWidth to fullHeight else maxHeight*aspect to maxHeight
}

/**
 * Height of an audio-only player: the controller with no picture area. Media3 drops to its minimal
 * controller, without the bottom bar (speed, settings) or the skip buttons, at about 192 dp, so the
 * frame keeps room for the full controller.
 */
internal val AUDIO_FRAME_HEIGHT=220.dp

/**
 * The in-app player. A video fills a frame of its own shape; an audio-only pack shows its kind
 * and keeps the controller on screen instead of an empty black picture area.
 */
// Shutter colour and controller timing are PlayerView settings that Media3 still marks unstable.
@OptIn(UnstableApi::class)
@Composable internal fun PlayerFrame(pl:Player,v:Video,problem:Boolean,waiting:Boolean,maxWidth:Dp,maxHeight:Dp,studying:Boolean=false) {
    var size by remember(pl) { mutableStateOf(pl.videoSize) }
    DisposableEffect(pl) {
        val listener=object:Player.Listener { override fun onVideoSizeChanged(videoSize:VideoSize) { size=videoSize } }
        pl.addListener(listener)
        size=pl.videoSize
        onDispose { pl.removeListener(listener) }
    }
    val audioOnly=v.video==null
    val shutter=MaterialTheme.colorScheme.surfaceContainerHighest.toArgb()
    // While studying, a pause at the end of a sentence or behind the lookup must not leave the
    // controls over the picture; a tap still shows them.
    val autoShow=!studying || audioOnly
    Column(Modifier.fillMaxWidth()) {
        if(audioOnly) Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextIcon(AppIcons.Headphones,20.dp,tint=MaterialTheme.colorScheme.primary)
            Text("Gói chỉ âm thanh: không có hình",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val (w,h)=if(audioOnly) maxWidth to minOf(AUDIO_FRAME_HEIGHT,maxHeight)
            else videoFrame(maxWidth,maxHeight,videoAspect(size.width,size.height,size.pixelWidthHeightRatio) ?: DEFAULT_VIDEO_ASPECT)
        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
            AndroidView(
                // Setting the player may show the controls, so the auto-show choice has to be made first.
                factory={ c-> PlayerView(c.inAppLanguage()).apply { controllerAutoShow=autoShow; player=pl; contentDescription="Trình phát video" } },
                update={
                    it.controllerAutoShow=autoShow
                    it.player=pl
                    it.useController=!problem
                    it.setShutterBackgroundColor(if(audioOnly) shutter else android.graphics.Color.BLACK)
                    // Without a picture the controls are the whole player, so they stay visible.
                    it.controllerShowTimeoutMs=if(audioOnly) 0 else CONTROLS_TIMEOUT_MS
                    it.controllerHideOnTouch=!audioOnly
                    if(audioOnly && !problem) it.showController()
                },
                onRelease={ it.player=null },
                modifier=Modifier.size(w,h).testTag("player-frame"),
            )
        }
        // Keep buffering feedback next to the player even deep in the transcript.
        if(!problem && waiting) {
            Text("Đang đệm video…",Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp)
                .testTag("playback-buffering-status")
                .semantics { liveRegion=LiveRegionMode.Polite })
        }
    }
}

/** PlayerControlView's default auto-hide delay. */
private const val CONTROLS_TIMEOUT_MS=5000
