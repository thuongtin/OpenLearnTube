package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * V3: the lookup panel printed "trān" for "train" (the respelling listed first) and "ˈtɪk.ɪt" for
 * "ticket" without slashes. Each now shows one IPA transcription between one pair of slashes.
 */
class LookupIpaUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun press(label:String)=button(label).scrollIntoView().performClick()

    @Test fun theLookupPanelAndWordChipsShowOneIpaBetweenSlashes() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        press("Học thử bài mẫu")
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        // "Can you pick up my ticket?" then "The train is on time."
        for((at,word,ipa) in listOf(Triple(4000L,"ticket","/ˈtɪk.ɪt/"),Triple(7000L,"train","/tɹeɪn/"))) {
            ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(at) } }
            // Lessons open in study mode, so the switch offers to leave it.
            button("Tắt chế độ Học").assertExists()
            ui.waitUntil(10000) { ui.onAllNodes(hasText(word) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            press(word)
            ui.waitUntil(15000) { ui.onAllNodesWithText(ipa).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText(ipa).assertIsDisplayed()
            ui.onAllNodesWithText("trān",substring=true).assertCountEquals(0)
            ui.onAllNodesWithText("/$ipa/",substring=true).assertCountEquals(0)
            press("Đóng bảng tra")
        }
        // The chip line under each word reads the same transcription.
        press("Hiện IPA")
        ui.waitUntil(15000) { ui.runOnIdle { "train" in desk.wordIpa } }
        assertEquals("tɹeɪn",ui.runOnIdle { desk.wordIpa["train"] })
        ui.waitUntil(10000) { ui.onAllNodesWithText("/tɹeɪn/",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
        press("Ẩn IPA")
    }
}
