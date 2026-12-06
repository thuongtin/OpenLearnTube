package org.openlearntube

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.media3.common.C
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test

class PackCaptionManifestUiTest {
    companion object {
        @JvmStatic @BeforeClass fun disposableOnly() {
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("g4CaptionManifest"))
            check(android.os.Build.HARDWARE in setOf("goldfish", "ranchu"))
        }
    }

    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val ctx: Context get()=instrumentation.targetContext
    private val dao get()=StudyDb.get(ctx).dao()
    private val repository get()=DownloadRepository(ctx,dao)
    private val owned=mutableListOf<OfflinePack>()

    private fun seed(video:Video,kind:String)=runBlocking {
        repository.download(video,kind,includeVi=true){}.also {owned+=it}
    }
    private fun manifest(p:OfflinePack)=File(ctx.noBackupFilesDir,"packs/${p.directory}/lesson.json")
    private fun waitFor(label: String, probe: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 15_000
        do {
            if (probe()) return
            SystemClock.sleep(50)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("Timed out waiting for $label")
    }

    /** Observe the real window without a Compose test frame clock or synthetic scroll. */
    private inner class PackWindow {
        private val automation = instrumentation.uiAutomation

        private fun descendants(node: AccessibilityNodeInfo, depth: Int = 0): Sequence<AccessibilityNodeInfo> =
            sequence {
                yield(node)
                if (depth < 20) for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { yieldAll(descendants(it, depth + 1)) }
                }
            }

        private fun nodes(): List<AccessibilityNodeInfo> {
            if (Build.VERSION.SDK_INT >= 33) automation.clearCache()
            return automation.rootInActiveWindow
                ?.takeIf { it.packageName?.toString() == ctx.packageName }
                ?.let { descendants(it).filter { n -> n.isVisibleToUser }.toList() }.orEmpty()
        }

        private fun AccessibilityNodeInfo.hasLabel(label: String): Boolean =
            text?.toString() == label || contentDescription?.toString() == label

        private fun clickable(label: String): AccessibilityNodeInfo? = nodes()
            .filter { it.hasLabel(label) }
            .mapNotNull { n -> generateSequence(n) { it.parent }.take(5).firstOrNull { it.isClickable && it.isEnabled } }
            .distinct().singleOrNull()

        private fun click(node: AccessibilityNodeInfo) {
            assertTrue("Android rejected visible action", node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        }

        fun enterLibrary() {
            var target: AccessibilityNodeInfo? = null
            waitFor("Library tab") { clickable("Thư viện").also { target = it } != null }
            click(checkNotNull(target))
        }

        private fun row(pack: OfflinePack, expectedStatus: String, enabled: Boolean): AccessibilityNodeInfo? {
            val kind = if (pack.kind == "audio") "âm thanh" else "video có tiếng"
            val visible = nodes()
            // Each test owns exactly one pack. Require its title, its final verdict and a unique visible button.
            if (visible.count { it.hasLabel("${pack.title} · $kind") } != 1 ||
                visible.count { it.hasLabel(expectedStatus) } != 1) return null
            return visible.filter { it.hasLabel("Học gói") }
                .mapNotNull { n -> generateSequence(n) { it.parent }.take(5).firstOrNull {
                    // Compose exposes the action on the parent View, including when disabled.
                    it.isClickable && it.isVisibleToUser
                } }.distinct().singleOrNull()?.takeIf { it.isEnabled == enabled }
        }

        fun awaitRow(pack: OfflinePack, expectedStatus: String, enabled: Boolean, open: Boolean = false) {
            val action = "pack ${pack.kind}: $expectedStatus, enabled=$enabled"
            for (attempt in 1..5) {
                val target = row(pack, expectedStatus, enabled)
                if (target != null) {
                    if (open) click(target)
                    return
                }
                val current = nodes()
                if (current.any { it.hasLabel("Học gói") }) break
                val scroll = current.singleOrNull { n -> n.isScrollable &&
                    n.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD } }
                if (scroll?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) == true) SystemClock.sleep(400)
                else SystemClock.sleep(150)
            }
            var target: AccessibilityNodeInfo? = null
            try {
                waitFor(action) { row(pack, expectedStatus, enabled).also { target = it } != null }
            } catch (e: IllegalStateException) {
                val view = nodes().mapNotNull { node ->
                    (node.text ?: node.contentDescription)?.let { label ->
                        val hierarchy = generateSequence(node) { it.parent }.take(4).joinToString(" > ") {
                            "${it.className} enabled=${it.isEnabled} click=${it.isClickable}"
                        }
                        "$label [$hierarchy]"
                    }
                }.take(28)
                throw AssertionError("${e.message}; fixture window=$view", e)
            }
            if (open) click(checkNotNull(target))
        }
    }

    @After fun clearFixtures()=runBlocking {
        owned.forEach { repository.remove(it) }
    }

    private fun readPack(p:OfflinePack)=runBlocking(Dispatchers.IO) { repository.open(p) }

    private fun checkDamaged(name:String,kind:String,corrupt:(JSONObject)->Unit){
        val p=seed(Sample.read(ctx).copy(id="caption-$name"),kind)
        val original=readPack(p)
        checkNotNull(original.en)
        checkNotNull(original.vi)
        val file=manifest(p)
        val manifest=JSONObject(file.readText())
        val declaredMediaHash=manifest.getString(kind)
        corrupt(manifest)
        assertEquals(declaredMediaHash,manifest.getString(kind))
        file.writeText(manifest.toString())
        val reopened=runCatching {readPack(p)}.isSuccess
        assertFalse("Invalid included caption must fail load", reopened)
        ActivityScenario.launch(MainActivity::class.java).use {
            val window = PackWindow()
            window.enterLibrary()
            window.awaitRow(p, "Gói hỏng hoặc thiếu file", enabled = false)
        }
        Log.i("OLT-PackCaptions","case=$name kind=$kind opened=$reopened ready=false driver=android-window")
        assertEquals(p, runBlocking {dao.forId(p.source).single()})
    }

    @Test fun nonPositiveEnglishIntervalsAreNotReadyEvenWithMatchingAudioHash()=
        checkDamaged("en-interval","audio") { j ->
            val lines=j.getJSONObject("en").getJSONArray("lines")
            for(i in 0 until lines.length()) {
                val line=lines.getJSONArray(i)
                line.put(1,line.getLong(0))
            }
        }

    @Test fun damagedOptionalVietnameseCannotSilentlyBecomeNoCaptions()=
        checkDamaged("vi-shape","video") { it.put("vi",false) }

    @Test fun badSourceTracksDoNotReplaceTheOldPackButValidOverlapsStillPlay(){
        val s=Sample.read(ctx).copy(id="caption-preserved")
        val en=checkNotNull(s.en)
        val a=en.lines.first()
        val valid=s.copy(en=en.copy(lines=listOf(a,a.copy(end=a.end+1)) + en.lines.drop(1)))
        val pack=seed(valid,"audio")
        val file=manifest(pack)
        val original=file.readBytes()
        val vi=checkNotNull(valid.vi)
        val bad=listOf(
            valid.copy(en=valid.en?.copy(lines=listOf(Line(-5,4,"Negative")))),
            valid.copy(en=valid.en?.copy(lines=listOf(Line(200,300,"Later"),Line(0,100,"Earlier")))),
            valid.copy(en=valid.en?.copy(lines=listOf(Line(0,500,"   ")))),
            valid.copy(vi=vi.copy(language="fr"))
        )
        val accepted=bad.count { candidate ->
            runCatching { seed(candidate,"audio") }.isSuccess
        }
        Log.i("OLT-PackCaptions","case=invalid-source accepted=$accepted attempted=${bad.size}")
        assertEquals("Invalid source must be rejected before replacing a usable pack",0,accepted)
        assertArrayEquals(original,file.readBytes())
        assertEquals(pack,runBlocking {dao.forId(pack.source).single()})
        val reopened=readPack(pack)
        assertEquals(valid.en,reopened.en)
        assertEquals(valid.vi,reopened.vi)
        ActivityScenario.launch(MainActivity::class.java).use {
            val window = PackWindow()
            window.enterLibrary()
            window.awaitRow(pack, "Sẵn sàng học offline", enabled = true, open = true)
            waitFor("preserved pack playing selected local audio") {
                var playing = false
                instrumentation.runOnMainSync {
                    val p = Playback.running.value
                    playing = p?.source?.id == s.id && p.source?.audio?.startsWith("file:") == true &&
                        p.engine.isPlaying && p.engine.currentTracks.groups.any { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                }
                playing
            }
            Log.i("OLT-PackCaptions","case=preserved ready=true audioPlaying=true enViUnchanged=true overlapsAccepted=true driver=android-window")
        }
    }
}
