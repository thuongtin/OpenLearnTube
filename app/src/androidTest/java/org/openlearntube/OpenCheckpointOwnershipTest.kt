package org.openlearntube

import android.app.Application
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class OpenCheckpointOwnershipTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun cancelBeforeCaptionPersistenceKeepsOriginalHistoryAndPlayback() {
        val invalid="https://example.invalid/watch"
        val app=ui.activity.application as Application
        val fixture=Sample.read(app)
        val previous=fixture.copy(id="old-player-fixture")
        val entered=CompletableDeferred<Unit>()
        val mayWrite=CompletableDeferred<Unit>()
        val desk=ui.runOnIdle {
            Desk(app,persistTranscript={ dao,id,track ->
                entered.complete(Unit)
                mayWrite.await()
                dao.transcript(id,track)
            }) { _,_->emptyList() }
        }
        val saved=Lesson(fixture.id,"Original history title",6700,42)
        try {
            ui.waitUntil(10_000){Playback.running.value!=null}
            val service=checkNotNull(Playback.running.value)
            ui.runOnIdle {
                service.open(previous,3200)
                service.engine.pause()
            }
            // The preceding suite may have used this same sample. Wait for that
            // player's in-flight checkpoint before seeding the history under test.
            runBlocking { service.withCheckpointBarrier { desk.dao.visit(saved) } }
            val job=ui.runOnIdle {
                val scope=desk.viewModelScope.coroutineContext[Job]!!
                val existing=scope.children.toSet()
                desk.open(fixture.id,at=3000,fresh=true)
                scope.children.single { it !in existing }
            }
            runBlocking { withTimeout(10_000){entered.await()} }
            val beforeCancellation=runBlocking { desk.dao.lesson(fixture.id) }
            assertEquals("The fixture must be intact before cancellation",saved,beforeCancellation)
            ui.runOnIdle {
                assertEquals(previous.id,service.source?.id)
                desk.receiveSharedText(invalid)
            }
            mayWrite.complete(Unit)
            runBlocking { withTimeout(10_000){job.join()} }
            val actual=runBlocking { desk.dao.lesson(fixture.id) }
            android.util.Log.i("OLT-OpenRace","beforeCancellation=${beforeCancellation?.position} afterCancellation=${actual?.position} expected=${saved.position}")
            ui.runOnIdle {
                assertEquals(previous.id,service.source?.id)
                assertEquals("search",desk.page)
                assertEquals(invalid,desk.query)
                assertEquals("Liên kết chia sẻ không phải video YouTube.",desk.message)
                assertNull(desk.retry)
            }
            assertEquals("A canceled open must not change the target lesson's history",saved,actual)
        } finally {
            mayWrite.complete(Unit)
            ui.runOnIdle { desk.viewModelScope.cancel() }
        }
    }
}
