package org.openlearntube

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/**
 * The size of an icon that sits beside text, read as sp: the learner's font size, including the
 * nonlinear scaling of Android 14 and later, grows it as it grows the label.
 */
internal fun Density.textIconSize(base:Dp):Dp=base.value.sp.toDp()

/**
 * A decorative icon in a row of text, such as a button's leading icon or a banner's mark. It
 * keeps its size relative to the label at any font size. Icons in fixed tiles keep their size.
 */
@Composable internal fun TextIcon(icon:ImageVector,base:Dp,modifier:Modifier=Modifier,tint:Color=LocalContentColor.current) =
    Icon(icon,null,modifier.size(with(LocalDensity.current) { textIconSize(base) }),tint=tint)
