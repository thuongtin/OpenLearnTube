package org.openlearntube

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * The date that seeds the choice order of quiz question [question].
 *
 * Taken when the question is first asked and kept with it, so crossing midnight, recreation or leaving and
 * reopening the quiz does not reorder the choices on screen. The quiz page keeps its saved state while
 * the learner is elsewhere, so a date fixed for the whole page would seed every later question with the
 * day of the first visit; each new question reads [clock] again instead.
 */
@Composable internal fun rememberQuizDay(question:Int,clock:()->Long=::today):Long=rememberSaveable(question) { clock() }
