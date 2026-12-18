package org.openlearntube

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.openlearntube.ui.*

class TranslationLineUiTest {
    @get:Rule val ui=createComposeRule()

    @Test fun breaksFollowCardWidthAndTranslationMeetsAA() {
        val narrow=mutableStateOf(false)
        val dark=mutableStateOf(false)
        val raw="trong khi cùng một \n\n chẩn đoán có thể biểu hiện khác nhau"
        ui.setContent {
            OpenLearnTubeTheme(dark.value) {
                Box(Modifier.requiredWidth(if(narrow.value) 260.dp else 640.dp)) {
                    TranslationLine(raw,large=!narrow.value)
                }
            }
        }
        for(n in listOf(false,true)) for(d in listOf(false,true)) {
            ui.runOnIdle { narrow.value=n; dark.value=d }
            val layouts=mutableListOf<TextLayoutResult>()
            ui.onNodeWithText("trong khi cùng một chẩn đoán có thể biểu hiện khác nhau")
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout=layouts.single()
            assertFalse(layout.hasVisualOverflow)
            if(n) assertTrue(layout.lineCount>1) else assertEquals(1,layout.lineCount)
            val scheme=if(d) DarkColors else LightColors
            val color=layout.layoutInput.style.color
            assertEquals(scheme.secondary,color)
            val a=color.luminance()
            val b=scheme.surfaceContainerLow.luminance()
            assertTrue((maxOf(a,b)+0.05)/(minOf(a,b)+0.05)>=4.5)
        }
    }
}
