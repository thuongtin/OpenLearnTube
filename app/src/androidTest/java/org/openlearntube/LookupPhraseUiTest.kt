package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Rule
import org.junit.Test

/**
 * The lookup's phrase row offers only what the phrase allows: a single word cannot drop a word,
 * so "Bỏ từ đầu" and "Bỏ từ cuối" appear once the phrase has two words and go when it is one again.
 */
class LookupPhraseUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun press(label:String)=button(label).scrollIntoView().performClick()
    private fun shown(label:String)=ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()

    @Test fun dropButtonsAppearOnlyForAPhrase() {
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        press("Học thử bài mẫu")
        ui.waitUntil(15000) { ui.runOnIdle { desk.video?.id==Sample.id && Playback.running.value?.source?.id==Sample.id } }
        // "Can you pick up my ticket?"
        ui.runOnIdle { Playback.running.value!!.engine.apply { pause();seekTo(4000) } }
        ui.waitUntil(10000) { shown("ticket") }
        press("ticket")
        ui.waitUntil(15000) { shown("Thêm từ trước") }
        button("Bỏ từ đầu").assertDoesNotExist()
        button("Bỏ từ cuối").assertDoesNotExist()

        press("Thêm từ trước")
        ui.waitUntil(15000) { ui.runOnIdle { desk.selection?.term=="my ticket" } && shown("Bỏ từ cuối") }
        button("Bỏ từ đầu").assertExists()

        press("Bỏ từ đầu")
        ui.waitUntil(15000) { ui.runOnIdle { desk.selection?.term=="ticket" } && !shown("Bỏ từ đầu") }
        button("Bỏ từ cuối").assertDoesNotExist()
        press("Đóng bảng tra")
    }
}
