package org.openlearntube

import android.graphics.Rect
import android.view.View
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LookupOutsideTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun touchingDimmedLessonKeepsDraft() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("outsideLookup")=="1")
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish") && android.os.Build.VERSION.SDK_INT>=30)
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        // The voice lookup modes run first and save a card, so Today shows its review row above the sample.
        ui.onNodeWithText("Học thử bài mẫu").performScrollTo().performClick()
        ui.waitUntil(15000) {ui.runOnIdle {desk.video?.id==Sample.id && Playback.running.value?.engine!=null}}
        ui.runOnIdle {
            // A lesson status banner leaves a genuine dimmed area wider than window touch slop.
            desk.message="Fixture lesson status"
            desk.pick(Line(3000,6000,"Can you pick up my ticket?"),5)
        }
        ui.waitUntil(15000) {ui.runOnIdle {!desk.lookupBusy && desk.selection!=null}}
        val field=ui.onNode(hasSetTextAction() and hasText("Nghĩa đã chọn hoặc ghi riêng"))
        field.performScrollTo().performTextReplacement("fixture draft")
        val panel=ui.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle,"Bảng tra từ"))
        val root=(panel.fetchSemanticsNode().root as ViewRootForTest).view.rootView
        fun imeVisible()=root.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())==true
        ui.runOnIdle {root.windowInsetsController?.hide(android.view.WindowInsets.Type.ime())}
        ui.waitUntil(5000){ui.runOnIdle{!imeVisible()}}
        fun bounds(v:View):Rect {
            val xy=IntArray(2);v.getLocationOnScreen(xy)
            return Rect(xy[0],xy[1],xy[0]+v.width,xy[1]+v.height)
        }
        val point=ui.runOnIdle {
            val screen=Rect().also {ui.activity.window.decorView.getWindowVisibleDisplayFrame(it)}
            val dialog=bounds(root)
            // Choose a point in the uncovered lesson, not the status bar or the dialog.
            val gaps=listOf(Rect(screen.left,screen.top,screen.right,dialog.top),
                Rect(screen.left,dialog.bottom,screen.right,screen.bottom))
            val gap=gaps.maxBy {it.height()}
            require(gap.height()>android.view.ViewConfiguration.get(root.context).scaledWindowTouchSlop+3) {"No dimmed lesson strip: app=$screen dialog=$dialog"}
            val y=if(gap.top==screen.top) gap.top+2 else gap.bottom-3
            android.util.Log.i("OLT-Lookup","activity=$screen dialog=$dialog tapY=$y")
            "${gap.centerX()} $y"
        }
        val fd=InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input tap $point")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
        ui.waitForIdle()
        panel.assertExists()
        field.assertTextContains("fixture draft")
        ui.runOnIdle {assertEquals("fixture draft",desk.gloss);assertNotNull(desk.selection)}
        ui.onNodeWithText("Lưu từ và câu").assertIsDisplayed().performClick()
        ui.waitUntil(5000) {ui.runOnIdle {desk.selection==null}}
        assertTrue(runBlocking {desk.dao.cards().first()}.any {it.source==Sample.id && it.gloss=="fixture draft"})
    }
}
