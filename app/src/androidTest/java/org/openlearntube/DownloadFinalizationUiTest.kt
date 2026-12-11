package org.openlearntube

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DownloadFinalizationUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun cancellationCannotReportAnAlreadyFinalizingPackAsCanceled() {
        val ctx=ui.activity.applicationContext
        val room=StudyDb.get(ctx)
        val dao=room.dao()
        val root=File(ctx.noBackupFilesDir,"packs")
        val id="g4-finalization-fixture"
        val media=Sample.read(ctx).copy(id=id)
        val desk=ui.runOnIdle { ViewModelProvider(ui.activity)[Desk::class.java] }
        fun sql(statement:String)=runBlocking(Dispatchers.IO) { room.openHelper.writableDatabase.execSQL(statement) }
        val oldDirectories=root.listFiles().orEmpty().map { it.name }.toSet()
        val oldPack=runBlocking { dao.forId(id).firstOrNull { it.kind=="audio" } }
        // This test runs in a disposable Android profile. Never replace an existing pack.
        assertNull(oldPack)
        sql("""CREATE TRIGGER olt_pause_audio_finalization BEFORE INSERT ON OfflinePack
            WHEN NEW.source='$id' AND NEW.kind='audio' BEGIN
            SELECT (WITH RECURSIVE series(i) AS (SELECT 0 UNION ALL SELECT i+1 FROM series WHERE i<25000000) SELECT sum(i) FROM series);
            END""")
        try {
            ui.waitUntil(12_000) { Playback.running.value!=null }
            ui.runOnIdle {
                // Point the actual player at bundled media under an isolated fixture identity.
                checkNotNull(Playback.running.value).open(media,0)
                desk.watch()
            }
            ui.waitUntil(12_000) { ui.runOnIdle { desk.video?.id==id && !desk.busy } }
            // A lesson opens in study mode; the watch view lists the download choices in place.
            if(ui.runOnIdle { desk.learning }) ui.onNodeWithText("Tắt chế độ Học").performClick()
            ui.waitUntil(12_000) { ui.onAllNodesWithText("Tải chỉ âm thanh").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Tải chỉ âm thanh").performScrollTo().performClick()
            ui.waitUntil(12_000) { root.listFiles().orEmpty().any { it.name !in oldDirectories && !it.name.endsWith(".part") && File(it,"lesson.json").isFile } }
            val cancel=ui.onAllNodesWithText("Hủy tải").fetchSemanticsNodes()
            val finish=ui.onAllNodesWithText("Đang hoàn tất gói đã tải…").fetchSemanticsNodes()
            assertTrue("The test reached the transfer while it was still running",ui.runOnIdle { desk.transfer!=null })
            if(cancel.isNotEmpty()) {
                ui.onNodeWithText("Hủy tải").performScrollTo().performClick()
            } else {
                // Emulate delivery of a click from just before the handle was removed.
                ui.runOnIdle { desk.cancelDownload() }
            }
            ui.waitUntil(30_000) { ui.runOnIdle { desk.transfer==null } }
            val pack=runBlocking { dao.forId(id).single { it.kind=="audio" } }
            val installed=runBlocking(Dispatchers.IO) { desk.downloads.open(pack) }
            assertTrue(installed.audio?.startsWith("file:")==true && !installed.en?.lines.isNullOrEmpty())
            assertTrue(root.listFiles().orEmpty().none { it.name.endsWith(".part") })
            val msg=ui.runOnIdle { desk.message }
            android.util.Log.i("OLT-G4Final","cancelVisible=${cancel.isNotEmpty()} finishingVisible=${finish.isNotEmpty()} ready=true message=$msg")
            assertEquals("Gói đã tải và kiểm tra đủ thành phần.",msg)
            assertTrue("The finalizing UI should not offer a cancel action",cancel.isEmpty() && finish.isNotEmpty())
        } finally {
            sql("DROP TRIGGER IF EXISTS olt_pause_audio_finalization")
            runBlocking { dao.forId(id).firstOrNull { it.kind=="audio" }?.let { desk.downloads.remove(it) } }
        }
    }
}
