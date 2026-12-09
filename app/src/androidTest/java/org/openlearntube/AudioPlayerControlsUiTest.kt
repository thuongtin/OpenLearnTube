package org.openlearntube

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.OpenLearnTubeTheme

/** An audio-only pack keeps Media3's full controller: speed, settings and the skip buttons. */
class AudioPlayerControlsUiTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private var player:ExoPlayer?=null

    @After fun release() { ui.runOnUiThread { player?.release() } }

    private fun playerView(v:View):PlayerView? = v as? PlayerView
        ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { playerView(g.getChildAt(it)) } }

    @Test fun audioOnlyPlayerShowsTheFullController() {
        val engine=ui.runOnUiThread<ExoPlayer> { ExoPlayer.Builder(ui.activity).build() }.also { player=it }
        val audio=Video("audio-pack","Audio pack",video=null,audio="file:///audio.m4a",split=false,en=null,vi=null)
        // A phone-sized lesson: 400 dp wide, the study share of 650 dp.
        ui.setContent {
            OpenLearnTubeTheme(dark=false) {
                PlayerFrame(engine,audio,problem=false,waiting=false,maxWidth=400.dp,maxHeight=650.dp*WATCH_PLAYER_SHARE)
            }
        }
        ui.waitForIdle()
        ui.runOnIdle {
            val view=checkNotNull(playerView(ui.activity.window.decorView))
            for(id in listOf(androidx.media3.ui.R.id.exo_bottom_bar,androidx.media3.ui.R.id.exo_settings,
                androidx.media3.ui.R.id.exo_rew_with_amount,androidx.media3.ui.R.id.exo_ffwd_with_amount)) {
                val control=view.findViewById<View>(id)
                assertTrue("${view.resources.getResourceEntryName(id)} is hidden",control!=null && control.isShown)
            }
        }
    }
}
