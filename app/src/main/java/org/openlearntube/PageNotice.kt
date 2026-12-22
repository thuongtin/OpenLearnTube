package org.openlearntube

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.openlearntube.ui.Dimens

/** How long a floating notice stays before the accessibility timeout setting stretches it. */
internal const val NOTICE_MS=6000L

/** Keeps a floating notice above the lesson's footer controls, at the other end from the video. */
internal val NOTICE_CLEARANCE=96.dp

/**
 * A confirmation on the lesson page floats over it instead of taking a row above the player, so
 * saving a word never moves the video or the transcript. Failures, offline states and anything
 * with a retry keep the banner row: they need the learner's attention, not a passing note.
 */
internal fun floatsOverPage(page:String,error:Boolean,offline:Boolean,hasRetry:Boolean)=
    page=="watch" && !error && !offline && !hasRetry

/**
 * The status banner drawn over the page. It closes itself after [NOTICE_MS], or after the
 * learner's longer accessibility timeout, and the Close action still works before that. The
 * text is spoken by the status queue, so the notice adds no live region of its own.
 */
@Composable internal fun FloatingNotice(text:String,serial:Int,dismiss:(Int)->Unit,modifier:Modifier=Modifier) {
    val a11y=LocalAccessibilityManager.current
    val wait=remember(a11y) {
        a11y?.calculateRecommendedTimeoutMillis(NOTICE_MS,containsIcons=true,containsText=true,containsControls=true) ?: NOTICE_MS
    }
    val close by rememberUpdatedState(dismiss)
    LaunchedEffect(serial,wait) { delay(wait);close(serial) }
    StatusBanner(text,error=false,offline=false,retry=null,dismiss={ close(serial) },
        modifier=modifier.widthIn(max=Dimens.secondaryMax).fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),
        elevation=6.dp)
}
