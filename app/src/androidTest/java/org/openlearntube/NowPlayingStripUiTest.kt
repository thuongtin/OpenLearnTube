package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.MediaItem
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Leaving the player keeps the open lesson in a strip under every other page, with play or pause and a
 * way back (U4), and Today does not repeat that lesson as a resume card while the strip shows it (U9).
 */
class NowPlayingStripUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val dao get() = StudyDb.get(ui.activity).dao()

    /** Read on the main thread only, inside [runOnIdle]. */
    private val desk get() = ViewModelProvider(ui.activity)[Desk::class.java]

    private fun engine() = requireNotNull(Playback.running.value).engine

    @Before fun noLessonLoaded() {
        ui.runOnIdle {
            Playback.running.value?.let { it.engine.pause(); it.continuous(); it.engine.clearMediaItems() }
            Playback.activeSource.value = null
        }
        runBlocking { Playback.running.value?.withCheckpointBarrier {} }
    }

    @After fun clean() {
        ui.runOnIdle {
            if (Playback.running.value?.source?.id == Sample.id) Playback.running.value?.engine?.pause()
        }
        runBlocking { dao.clearHistory() }
    }

    private fun press(label: String) {
        ui.waitUntil(10_000) { ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    private fun strip(label: String) = ui.onNode(hasText(label) and hasClickAction())

    private fun awaitLabel(label: String) =
        ui.waitUntil(10_000) { ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }

    private fun back() = ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun leavingThePlayerKeepsPauseAndAWayBackWithoutARepeatedResumeCard() {
        press("Học thử bài mẫu cục bộ")
        ui.waitUntil(15_000) { ui.runOnIdle {
            engine().let { it.isPlaying && it.currentMediaItem?.mediaId == Sample.id }
        } }
        // The sample is a few seconds long; hold it mid lesson so it cannot reach its end during the test.
        ui.runOnIdle { engine().pause() }
        back()
        ui.waitUntil(10_000) { ui.runOnIdle { desk.page == "home" } }

        // Today: the strip already offers the unfinished lesson, so no second card repeats it.
        strip("Về trình phát").assertIsDisplayed()
        // The state and place sit on the short label line, where a long title cannot push them out of view.
        ui.waitUntil(5_000) { ui.onAllNodesWithText("Dừng ở 0:0", substring = true).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
        ui.onAllNodes(hasText("Tiếp tục: Bài mẫu cục bộ", substring = true)).assertCountEquals(0)

        ui.openTab("Thư viện")
        strip("Về trình phát").assertIsDisplayed()
        strip(PLAY_LABEL).assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { ui.runOnIdle { engine().isPlaying } }
        awaitLabel(PAUSE_LABEL)
        strip(PAUSE_LABEL).assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { ui.runOnIdle { !engine().isPlaying } }
        awaitLabel(PLAY_LABEL)

        strip("Về trình phát").performClick()
        ui.waitUntil(10_000) { ui.runOnIdle { desk.page == "watch" } }
        ui.onAllNodes(hasText("Về trình phát") and hasClickAction()).assertCountEquals(0)
    }

    /**
     * A lesson whose player failed (an expired link, say) keeps Today's resume card: the strip can only
     * retry the failed item, while Continue opens the lesson again and loads a healthy source.
     */
    @Test fun aFailedLessonKeepsTheResumeCardThatOpensItAgain() {
        press("Học thử bài mẫu cục bộ")
        ui.waitUntil(15_000) { ui.runOnIdle {
            engine().let { it.isPlaying && it.currentMediaItem?.mediaId == Sample.id }
        } }
        // Stand in for an expired stream: the loaded lesson's item now points at a source that cannot be read.
        ui.runOnIdle {
            engine().run {
                pause()
                setMediaItem(MediaItem.Builder().setMediaId(Sample.id)
                    .setUri("file:///data/local/tmp/openlearntube-missing-source.mp4").build())
                prepare()
            }
        }
        ui.waitUntil(15_000) { ui.runOnIdle { engine().playerError != null } }
        back()
        ui.waitUntil(10_000) { ui.runOnIdle { desk.page == "home" } }

        strip("Về trình phát").assertIsDisplayed()
        val resume = hasText("Tiếp tục: Bài mẫu cục bộ", substring = true) and hasClickAction()
        ui.waitUntil(5_000) { ui.onAllNodes(resume).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(resume).performScrollTo().performClick()
        ui.waitUntil(15_000) { ui.runOnIdle {
            engine().let { it.playerError == null && it.currentMediaItem?.mediaId == Sample.id &&
                it.currentMediaItem?.localConfiguration?.uri?.toString()?.contains("openlearntube-missing-source") == false }
        } }
        ui.waitUntil(10_000) { ui.runOnIdle { desk.page == "watch" } }
    }

    /**
     * A pack saved while the lesson streamed keeps Today's resume card: Continue opens that pack at the live
     * place, while the strip only returns to the stream. The sample plays from its bundled asset, as a stream does.
     */
    @Test fun aPackSavedForTheStreamedLessonKeepsTheResumeCard() {
        press("Học thử bài mẫu cục bộ")
        ui.waitUntil(15_000) { ui.runOnIdle {
            engine().let { it.isPlaying && it.currentMediaItem?.mediaId == Sample.id }
        } }
        ui.runOnIdle { engine().pause() }
        back()
        ui.waitUntil(10_000) { ui.runOnIdle { desk.page == "home" } }
        strip("Về trình phát").assertIsDisplayed()
        val resume = hasText("Tiếp tục: Bài mẫu cục bộ", substring = true) and hasClickAction()
        ui.waitForIdle()
        ui.onAllNodes(resume).assertCountEquals(0)

        val pack = OfflinePack(Sample.id, "audio", "strip-pack-${System.nanoTime()}", "Bài mẫu cục bộ")
        runBlocking { dao.record(pack) }
        try {
            ui.waitUntil(5_000) { ui.onAllNodes(resume).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(resume).performScrollTo().assertIsDisplayed()
        } finally {
            runBlocking { dao.forget(pack.source, pack.kind, pack.directory) }
        }
    }
}
