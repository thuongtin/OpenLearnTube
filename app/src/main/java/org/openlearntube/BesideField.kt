package org.openlearntube

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Whether a labelled button fits at the end of the row it acts on, such as "Tìm hoặc mở" beside the
 * search field, instead of taking a row of its own: the row is at least [needs] wide at the current
 * text size, and the text is below the large scale, where the field and its button need the whole width.
 */
internal fun fitsBeside(width:Dp,fontScale:Float,needs:Dp=480.dp)=
    fontScale<LARGE_TEXT_SCALE && width>=needs*fontScale.coerceAtLeast(1f)

/** [fitsBeside] at the window's own text size. */
@Composable internal fun besideField(width:Dp,needs:Dp=480.dp)=fitsBeside(width,LocalDensity.current.fontScale,needs)
