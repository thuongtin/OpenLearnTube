package org.openlearntube

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable

/** A transcript position saved with the lesson it belongs to. */
internal data class LessonScroll(val lesson:String,val index:Int,val offset:Int)

/** The saved position for [lesson], or null when it was saved for another lesson. */
internal fun LessonScroll.forLesson(lesson:String):LessonScroll?=takeIf { it.lesson==lesson }

internal fun lessonScrollSaver(lesson:String):Saver<LazyListState,Any> = listSaver(
    save={ listOf(lesson,it.firstVisibleItemIndex,it.firstVisibleItemScrollOffset) },
    restore={ saved ->
        LessonScroll(saved[0] as String,saved[1] as Int,saved[2] as Int).forLesson(lesson)
            ?.let { LazyListState(it.index,it.offset) }
    },
)

/**
 * The transcript list state for one lesson. Every lesson shares the Watch page's saved-state
 * slot, and rememberSaveable restores whatever that slot last held without checking its keys,
 * so the saved position names its lesson and another lesson starts at its first line.
 */
@Composable internal fun rememberLessonListState(lesson:String):LazyListState =
    rememberSaveable(lesson,saver=lessonScrollSaver(lesson)) { LazyListState() }
