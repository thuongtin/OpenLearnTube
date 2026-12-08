package org.openlearntube

import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/**
 * Regression for Pad G4.5: a broken pack greyed out "Học gói", yet its label node still
 * reported enabled=true to accessibility services. Every node of the action must be disabled.
 */
class BrokenPackSemanticsUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val ctx get()=instrumentation.targetContext
    private val dao get()=StudyDb.get(ctx).dao()
    // A row whose directory never existed: the manifest read fails, as with a lost pack file.
    private val pack=OfflinePack("a11y-broken-${UUID.randomUUID()}","audio",UUID.randomUUID().toString(),"A11y broken pack")

    @After fun forget() {
        runBlocking { dao.forget(pack.source,pack.kind,pack.directory) }
    }

    private fun AccessibilityNodeInfo.descendants(depth:Int=0):Sequence<AccessibilityNodeInfo> = sequence {
        yield(this@descendants)
        if(depth<30) for(i in 0 until childCount) getChild(i)?.let { yieldAll(it.descendants(depth+1)) }
    }

    @Test fun brokenPackActionIsDisabledForAccessibility() {
        assertFalse(File(ctx.noBackupFilesDir,"packs/${pack.directory}").exists())
        runBlocking { dao.record(pack) }
        ui.onNode(hasText("Thư viện") and hasClickAction()).performClick()
        val tag="offline-pack-open-${pack.kind}-${pack.source}"
        val action=hasTestTag(tag)
        ui.onNode(hasScrollAction()).performScrollToNode(action)
        ui.waitUntil(15_000) {
            ui.onAllNodes(action and isNotEnabled()).fetchSemanticsNodes().size==1 &&
                ui.onAllNodesWithText("Gói hỏng hoặc thiếu file").fetchSemanticsNodes().size==1
        }

        ui.onNode(action).assertIsDisplayed().assertIsNotEnabled()
        // The label is its own node in the unmerged tree that accessibility services read.
        ui.onNode(hasText("Học gói") and hasAnyAncestor(action),useUnmergedTree=true).assertIsNotEnabled()

        val automation=instrumentation.uiAutomation
        var labels=emptyList<AccessibilityNodeInfo>()
        val deadline=SystemClock.elapsedRealtime()+10_000
        while(SystemClock.elapsedRealtime()<deadline) {
            if(Build.VERSION.SDK_INT>=33) automation.clearCache()
            labels=automation.rootInActiveWindow?.descendants()
                ?.filter { it.text?.toString()=="Học gói" || it.contentDescription?.toString()=="Học gói" }
                ?.toList().orEmpty()
            if(labels.isNotEmpty()) break
            SystemClock.sleep(100)
        }
        assertTrue("Học gói must be exposed to accessibility",labels.isNotEmpty())
        val report=labels.map { n ->
            generateSequence(n){it.parent}.take(3).joinToString(" > ") { "${it.className} enabled=${it.isEnabled} click=${it.isClickable}" }
        }
        Log.i("OLT-A11y","brokenPackLabels=$report")
        for(label in labels) {
            assertFalse("Label node reports enabled: $report",label.isEnabled)
            generateSequence(label){it.parent}.take(4).filter { it.isClickable }
                .forEach { assertFalse("Clickable ancestor reports enabled: $report",it.isEnabled) }
        }
        // TalkBack reads the reason with the disabled action, not only from the status line above it.
        ui.onNode(action).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Gói hỏng hoặc thiếu file"))
    }
}
