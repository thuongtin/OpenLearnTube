package org.openlearntube

import android.os.FileObserver
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.media3.common.C
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class PackViewportUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Suppress("DEPRECATION") // FileObserver(File,mask) requires API 29.
    @Test fun completedPackValidationSurvivesOffscreenRow() {
        assumeTrue(InstrumentationRegistry.getArguments().containsKey("g4Viewport"))
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val ctx=ui.activity.applicationContext
        val dao=StudyDb.get(ctx).dao()
        val repo=DownloadRepository(ctx,dao)
        val source=Sample.read(ctx).copy(id="g4-viewport-fixture")
        val historyCount=40
        val pack=runBlocking {
            check(dao.lesson("g4-viewport-0")==null)
            for(i in 0 until historyCount) dao.visit(Lesson("g4-viewport-$i","G4 history $i",0,i.toLong()))
            repo.download(source,"audio",true){}
        }
        val path=File(ctx.noBackupFilesDir,"packs/"+pack.directory)
        val media=AtomicInteger()
        val manifest=AtomicInteger()
        val observer=object:FileObserver(path.absolutePath,FileObserver.OPEN) {
            override fun onEvent(event:Int,path:String?) {
                if(event and FileObserver.OPEN == 0) return
                if(path=="audio")media.incrementAndGet()
                if(path=="lesson.json")manifest.incrementAndGet()
            }
        }
        observer.startWatching()
        try {
            ui.onNode(hasText("Thư viện") and hasClickAction()).performClick()
            val list=ui.onNode(hasScrollAction())
            val open=hasTestTag("offline-pack-open-audio-"+source.id)
            ui.waitUntil(10000){ui.onAllNodesWithText("G4 history 39",substring=true).fetchSemanticsNodes().size==1}
            fun packAtViewport() {
                list.performScrollToIndex(historyCount+3)
                ui.waitUntil(15000){ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size==1}
                ui.onNode(open).assertIsDisplayed()
            }
            packAtViewport()
            Log.i("OLT-PackViewport","atViewport manifest="+manifest.get()+" media="+media.get())
            ui.waitUntil(8000){manifest.get()>=1 && media.get()>=1}
            // Wait for prior inotify callbacks before measuring a new viewport.
            SystemClock.sleep(250)
            val before=manifest.get()
            val mediaBefore=media.get()
            list.performScrollToIndex(0)
            ui.onNode(open).assertDoesNotExist()
            packAtViewport()
            Log.i("OLT-PackViewport","atViewport manifest="+manifest.get()+" media="+media.get())
            SystemClock.sleep(250)
            val after=manifest.get()
            val mediaAfter=media.get()
            Log.i("OLT-PackViewport","manifestBefore=$before manifestAfter=$after mediaBefore=$mediaBefore mediaAfter=$mediaAfter")
            assertEquals("A completed validation should not re-read the exact same manifest on scroll",before,after)
            assertEquals("A completed validation should not re-hash the exact same media on scroll",mediaBefore,mediaAfter)

            observer.stopWatching()
            val audio=File(path,"audio")
            val original=audio.readBytes()
            packAtViewport()
            val cachedOpen=checkNotNull(ui.onNode(open and isEnabled()).fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            audio.writeBytes(byteArrayOf(1,2,3))
            // Run the action captured from a ready row, even if lazy relayout has since recycled it.
            ui.runOnIdle { assertTrue(cachedOpen()) }
            ui.waitUntil(10000){ui.onAllNodesWithText("Lỗi nguồn hoặc gói bài. Các thẻ đã lưu vẫn còn.")
                .fetchSemanticsNodes().size==1}
            assertNull(Playback.activeSource.value)
            // The visible action must reflect a rejected full check without scrolling off and back.
            try {
                ui.waitUntil(6000){ui.onAllNodesWithText("Gói hỏng hoặc thiếu file").fetchSemanticsNodes().size==1}
            } catch (e:ComposeTimeoutException) {
                val ready=ui.onAllNodes(open and isEnabled()).fetchSemanticsNodes().size
                throw AssertionError("Rejected open did not invalidate the visible ready action: enabled=$ready",e)
            }
            ui.onNode(open).assertIsDisplayed().assertIsNotEnabled()
            Log.i("OLT-PackViewport","rejectedOpenChangedVisibleRow=true withoutScroll=true")
            list.performScrollToIndex(0)
            ui.onNode(open).assertDoesNotExist()
            list.performScrollToIndex(historyCount+3)
            ui.waitUntil(15000){ui.onAllNodesWithText("Gói hỏng hoặc thiếu file").fetchSemanticsNodes().size==1}
            ui.onNode(open).assertIsNotEnabled()
            list.performScrollToIndex(0)
            audio.writeBytes(original)
            packAtViewport()
            ui.onNode(open).performClick()
            ui.waitUntil(15000){ui.runOnIdle {
                val player=Playback.running.value
                player?.source?.id==source.id && player.source?.audio?.startsWith("file:")==true &&
                    player.engine.isPlaying &&
                    player.engine.currentTracks.groups.any{it.type==C.TRACK_TYPE_AUDIO && it.isSelected}
            }}
            Log.i("OLT-PackViewport","playbackRecheckedCorruption=true corruptRowDisabled=true restoredPackLocalAudio=true")
        } finally {
            observer.stopWatching()
            runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                repo.remove(pack)
                val db=StudyDb.get(ctx).openHelper.writableDatabase
                for(i in 0 until historyCount) db.execSQL("DELETE FROM Lesson WHERE id=?", arrayOf("g4-viewport-$i"))
            }
        }
    }
}
