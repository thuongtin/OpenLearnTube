package org.openlearntube

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Turning study mode off belongs to one lesson; the next lesson opens for study again. */
class StudyModeLessonUiTest {
    // The real activity starts the playback service; its content is replaced by a Desk whose resolver
    // answers any lesson id with the bundled sample media, so a second lesson needs no network.
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private lateinit var desk:Desk
    private fun button(label:String)=ui.onNode(hasText(label) and hasClickAction())
    private fun shown(label:String)=ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().size==1

    /** The fixture lessons leave history and cached captions; remove them so other tests see the app's own data. */
    @After fun forget() {
        val db=StudyDb.get(ui.activity.application).openHelper.writableDatabase
        for(table in listOf("Lesson","CaptionTrack","Cue")) {
            val key=if(table=="Lesson") "id" else "source"
            db.execSQL("DELETE FROM $table WHERE $key LIKE 'study-mode-%'")
        }
    }

    private fun open(id:String) {
        ui.runOnUiThread { desk.open(id) }
        ui.waitUntil(15000) { ui.runOnIdle { desk.page=="watch" && !desk.busy && Playback.running.value?.source?.id==id } }
    }

    @Test fun anotherLessonOpensInStudyModeAndTheSameLessonKeepsTheChoice() {
        ui.runOnUiThread {
            desk=Desk(ui.activity.application,resolveSource={ id -> Sample.read(ui.activity).copy(id=id,title="Fixture $id") }) { _,_->emptyList() }
            ui.activity.setContent { App(desk) }
        }
        open("study-mode-a")
        ui.waitUntil(10000) { shown("Tắt chế độ Học") }
        button("Tắt chế độ Học").performClick()
        ui.waitUntil(10000) { shown("Bật chế độ Học") }
        // Opening the same lesson again keeps plain watching.
        open("study-mode-a")
        assertFalse(ui.runOnIdle { desk.learning })
        ui.waitUntil(10000) { shown("Bật chế độ Học") }
        // A different lesson opens in study mode.
        open("study-mode-b")
        assertTrue(ui.runOnIdle { desk.learning })
        ui.waitUntil(10000) { shown("Tắt chế độ Học") }
        ui.runOnIdle { Playback.running.value?.engine?.pause() }
    }
}
