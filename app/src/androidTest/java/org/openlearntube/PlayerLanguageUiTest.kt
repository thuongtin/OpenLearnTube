package org.openlearntube

import android.app.NotificationManager
import android.view.View
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test

class PlayerLanguageUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    // Pad QA with TalkBack: on an English device the player controls read "Play", "Settings" and
    // "Hide player controls" among the Vietnamese interface.
    @Test fun playerControlsAndNotificationLabelsFollowTheAppLanguage() {
        val device=ui.activity.resources.configuration.locales[0]
        // On a Vietnamese device Media3 is Vietnamese anyway, so this test proves nothing there.
        assumeFalse(device.language==APP_LOCALE.language)
        ui.onNode(hasText("Học thử bài mẫu cục bộ") and hasClickAction()).performClick()
        ui.waitUntil(15000) { ui.onAllNodes(hasText("Bật chế độ Học") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle { Playback.running.value!!.engine.pause() }
        ui.waitForIdle()
        val label={ id:Int -> ui.runOnIdle { ui.activity.findViewById<View>(id).contentDescription?.toString() } }
        assertEquals("Phát",label(androidx.media3.ui.R.id.exo_play_pause))
        assertEquals("Cài đặt",label(androidx.media3.ui.R.id.exo_settings))
        assertEquals("Trước",label(androidx.media3.ui.R.id.exo_prev))
        // The posted media notification, whose Media3 provider reads its labels from its own context.
        val notifications=ui.activity.getSystemService(NotificationManager::class.java)
        val actions={ notifications.activeNotifications.flatMap { it.notification.actions.orEmpty().map { a -> a.title.toString() } } }
        // The notification is posted while playing and catches up with the pause a moment later.
        runCatching { ui.waitUntil(10_000) { "Phát" in actions() } }
        assertTrue("Notification actions ${actions()}",actions().contains("Phát"))
        // Without the app's provider this read [Seek to previous item, Play] on an English API 36 device.
        val english=setOf("Play","Pause","Seek to previous item","Seek to next item")
        assertFalse("Notification actions ${actions()}",actions().any { it in english })
        // Only the language changes: the activity keeps the device locale for anything else it formats.
        assertEquals(device,ui.activity.resources.configuration.locales[0])
    }
}
