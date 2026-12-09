package org.openlearntube

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The quiz choice order follows the day each question was first asked, not the day the page was first opened. */
class QuizDayUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun reopeningTheQuizOnALaterDaySeedsNewQuestionsWithThatDay() {
        var clock = 100L
        var shown by mutableStateOf(true)
        var question by mutableIntStateOf(0)
        var seen = -1L
        ui.setContent {
            // The same holder App uses for its pages: leaving keeps the quiz's saved state for its return.
            val pages = rememberSaveableStateHolder()
            if (shown) pages.SaveableStateProvider("quiz") { seen = rememberQuizDay(question) { clock } }
        }
        ui.runOnIdle { assertEquals(100L, seen) }

        ui.runOnIdle { shown = false }
        ui.waitForIdle()
        clock = 101L
        ui.runOnIdle { shown = true }
        // The question left on screen keeps its order.
        ui.runOnIdle { assertEquals(100L, seen) }

        ui.runOnIdle { question = 1 }
        ui.runOnIdle { assertEquals(101L, seen) }
    }

    @Test fun recreationKeepsTheDayOfTheQuestionOnScreen() {
        var clock = 200L
        var seen = -1L
        val restore = StateRestorationTester(ui)
        restore.setContent { seen = rememberQuizDay(3) { clock } }
        ui.runOnIdle { assertEquals(200L, seen) }
        clock = 201L
        restore.emulateSavedInstanceStateRestore()
        ui.runOnIdle { assertEquals(200L, seen) }
    }
}
