package org.openlearntube

import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * While a card's sentence plays in place, the platform media session that the notification and
 * system controls read reports it playing at normal speed from a position inside the sentence.
 * The session publishes a position with its update time and speed, not a new position every
 * frame, so the position a controller sees moves on with the clock as the sentence plays.
 */
class SampleSessionPositionTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()
    private val cueStart = 3000L
    private val cueEnd = 6000L
    private var owned: Long? = null

    @After fun clean() {
        ui.runOnIdle { Playback.running.value?.let { it.engine.pause(); it.continuous() } }
        owned?.let { runBlocking { dao.delete(it) } }
    }

    /** Where a controller of the platform session places playback now. */
    private fun PlaybackState.positionNow() =
        position + ((SystemClock.elapsedRealtime() - lastPositionUpdateTime) * playbackSpeed).toLong()

    @Test fun theSessionFollowsTheSentence() {
        val card = runBlocking {
            check(dao.cards().first().isEmpty())
            val id = dao.save(Card(source = Sample.id, title = "Session fixture", start = cueStart, end = cueEnd,
                sentence = "Keep your ticket safe.", lo = 10, hi = 16, gloss = "Vé", createdDay = today()))
            owned = id
            checkNotNull(dao.card(id))
        }
        ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java].playCardSentence(card) }
        ui.waitUntil(15_000) { ui.runOnIdle {
            Playback.running.value?.engine?.let { it.isPlaying && it.currentPosition in cueStart + 300 until cueEnd - 1500 } == true
        } }
        val controller = MediaController(ui.activity, ui.runOnIdle { requireNotNull(Playback.running.value).platformToken })
        val first = requireNotNull(controller.playbackState)
        assertEquals(PlaybackState.STATE_PLAYING, first.state)
        assertEquals(1f, first.playbackSpeed, .01f)
        val before = first.positionNow()
        val engineBefore = ui.runOnIdle { requireNotNull(Playback.running.value).engine.currentPosition }
        assertTrue("session at $before ms while the sentence is at $engineBefore ms", kotlin.math.abs(before - engineBefore) < 400)
        Thread.sleep(800)
        val after = requireNotNull(controller.playbackState).positionNow()
        assertTrue("session stood at $before then $after ms", after - before in 500..1200)
        assertTrue("session at $after ms outside the sentence", after in cueStart until cueEnd)
    }
}
