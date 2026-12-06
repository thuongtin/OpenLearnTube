package org.openlearntube

import android.content.Context
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.C
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

class PackCaptionManifestUiTest {
    companion object {
        @JvmStatic @BeforeClass fun disposableOnly() {
            assumeTrue(InstrumentationRegistry.getArguments().containsKey("g4CaptionManifest"))
            check(android.os.Build.HARDWARE in setOf("goldfish", "ranchu"))
        }
    }

    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ctx: Context get()=ui.activity.applicationContext
    private val dao get()=StudyDb.get(ctx).dao()
    private val repository get()=DownloadRepository(ctx,dao)
    private val owned=mutableListOf<OfflinePack>()

    private fun seed(video:Video,kind:String)=runBlocking {
        repository.download(video,kind,includeVi=true){}.also {owned+=it}
    }
    private fun manifest(p:OfflinePack)=File(ctx.noBackupFilesDir,"packs/${p.directory}/lesson.json")
    private fun notification(text:String)=ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun enterLibrary()=ui.onNode(hasText("Thư viện") and hasClickAction()).performClick()
    private fun action(p:OfflinePack)=hasTestTag("offline-pack-open-${p.kind}-${p.source}")
    private fun declaredStatus(p:OfflinePack): Boolean {
        val btn=action(p)
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(btn)
        ui.waitUntil(10000){notification("Sẵn sàng học offline") || notification("Gói hỏng hoặc thiếu file")}
        return ui.onAllNodes(btn and isEnabled()).fetchSemanticsNodes().size==1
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
        enterLibrary()
        val ready=declaredStatus(p)
        Log.i("OLT-PackCaptions","case=$name kind=$kind opened=$reopened ready=$ready")
        assertFalse("Invalid included caption must fail load and disable Học gói (open=$reopened ready=$ready)",
            reopened || ready)
        ui.onNode(action(p)).assertIsNotEnabled()
        assertTrue(notification("Gói hỏng hoặc thiếu file"))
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
        enterLibrary()
        assertTrue(declaredStatus(pack))
        ui.onNode(action(pack)).assertIsDisplayed().performClick()
        ui.waitUntil(15000){ui.runOnIdle{
            val p=Playback.running.value
            p?.source?.id==s.id && p.source?.audio?.startsWith("file:")==true && p.engine.isPlaying &&
                p.engine.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}
        }}
        Log.i("OLT-PackCaptions","case=preserved ready=true audioPlaying=true enViUnchanged=true overlapsAccepted=true")
    }
}
