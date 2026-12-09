package org.openlearntube

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.saveable.SaverScope
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LessonScrollTest {
    private val lessons=Arb.element("a","b","sample-local","dQw4w9WgXcQ")
    private val scope=SaverScope { true }

    @Test fun aSavedPositionComesBackOnlyForItsOwnLesson(): Unit = runBlocking {
        checkAll(PropTestConfig(seed=20261209,iterations=500),lessons,lessons,Arb.int(0..500),Arb.int(0..2000)) { saved,opened,index,offset ->
            val position=LessonScroll(saved,index,offset)
            assertEquals(if(saved==opened) position else null,position.forLesson(opened))
        }
    }

    @Test fun theSaverKeepsTheLessonsPlaceAndDropsAnotherLessons() {
        val saved=with(lessonScrollSaver("first")) { scope.save(LazyListState(40,12)) }!!
        val same=lessonScrollSaver("first").restore(saved)!!
        assertEquals(40,same.firstVisibleItemIndex)
        assertEquals(12,same.firstVisibleItemScrollOffset)
        assertNull(lessonScrollSaver("second").restore(saved))
    }
}
