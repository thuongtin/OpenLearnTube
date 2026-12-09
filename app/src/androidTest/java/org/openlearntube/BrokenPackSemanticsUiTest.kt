package org.openlearntube

import android.util.Log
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
 * The Pad TalkBack session (e2b8f35) also found an unlabelled, enabled `android.widget.Button`
 * under the action; the action must now be a single labelled Button node.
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

    @Test fun brokenPackActionIsDisabledForAccessibility() {
        assertFalse(File(ctx.noBackupFilesDir,"packs/${pack.directory}").exists())
        runBlocking { dao.record(pack) }
        ui.openTab("Thư viện")
        val tag="offline-pack-open-${pack.kind}-${pack.source}"
        val action=hasTestTag(tag)
        // A wide window also has a scrollable navigation rail, so name the library list.
        ui.onNodeWithTag("library-list").performScrollToNode(action)
        ui.waitUntil(15_000) {
            ui.onAllNodes(action and isNotEnabled()).fetchSemanticsNodes().size==1 &&
                ui.onAllNodesWithText("Gói hỏng hoặc thiếu file").fetchSemanticsNodes().size==1
        }

        ui.onNode(action).assertIsDisplayed().assertIsNotEnabled()
        // The label belongs to the disabled action itself; A11yProbe checks the real tree below.
        assertEquals(1,ui.onAllNodes(hasText("Học gói")).fetchSemanticsNodes().size)
        ui.onNode(hasText("Học gói") and action).assertIsNotEnabled()

        var windows=emptyList<String>()
        val labels=A11yProbe().use { probe -> probe.nodes { it.label()=="Học gói" }.also { if(it.isEmpty()) windows=probe.windows() } }
        assertTrue("Học gói must be exposed to accessibility: windows=$windows",labels.isNotEmpty())
        val report=labels.map { n ->
            generateSequence(n){it.parent}.take(3).joinToString(" > ") { it.describe() } +
                " / children="+n.descendants().drop(1).map { it.describe() }.toList()
        }
        Log.i("OLT-A11y","brokenPackLabels=$report")
        val label=labels.single()
        assertEquals(report.toString(),"android.widget.Button",label.className)
        assertFalse("Label node reports enabled: $report",label.isEnabled)
        generateSequence(label){it.parent}.take(4).filter { it.isClickable }
            .forEach { assertFalse("Clickable ancestor reports enabled: $report",it.isEnabled) }
        assertTrue("Empty Button under the action: $report",label.descendants().drop(1).none { it.isEmptyButton() })
        // TalkBack reads the reason with the disabled action, not only from the status line above it.
        ui.onNode(action).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Gói hỏng hoặc thiếu file"))
    }
}
