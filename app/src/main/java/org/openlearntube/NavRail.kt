package org.openlearntube

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.openlearntube.ui.Dimens

/** The most of the window the rail may take when large text widens it. */
internal const val RAIL_MAX_SHARE=.2f

/**
 * The rail's width: [Dimens.rail] at the default text size, and [scaled], the rail width grown with
 * the learner's font size, above it, so the labels are not cut. It never takes more than
 * [RAIL_MAX_SHARE] of [window]; longer labels wrap instead.
 */
internal fun railWidth(scaled:Dp,window:Dp):Dp=scaled.coerceAtMost(window*RAIL_MAX_SHARE).coerceAtLeast(Dimens.rail)

/** The size of the rail labels, Material's labelMedium, which the rail grows with. */
private const val RAIL_LABEL_SP=12

/**
 * [Dimens.rail] grown by as much as the rail labels grow. Android scales large text sizes less
 * than small ones, so the rail follows the label size rather than scaling 88 as if it were text.
 */
internal fun Density.scaledRail():Dp=Dimens.rail*(RAIL_LABEL_SP.sp.toDp()/RAIL_LABEL_SP.dp)

/** The rail width for the current font size in a window [window] wide. */
@Composable internal fun railWidth(window:Dp):Dp=railWidth(LocalDensity.current.scaledRail(),window)

/**
 * One rail destination: the Material rail item's look, with its indicator and icon grown with the
 * label. Material's own item keeps them at a fixed size, so with large text they look tiny beside
 * the label. [modifier] carries the destination's semantics.
 */
@Composable internal fun RailItem(label:String,icon:ImageVector,selected:Boolean,modifier:Modifier,onClick:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    val (width,height)=with(LocalDensity.current) { textIconSize(56.dp) to textIconSize(32.dp) }
    Column(
        modifier.fillMaxWidth().heightIn(min=Dimens.touch).clickable(onClick=onClick).padding(horizontal=4.dp,vertical=6.dp),
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(width=width,height=height).clip(CircleShape)
            .background(if(selected) scheme.primaryContainer else Color.Transparent),contentAlignment=Alignment.Center) {
            TextIcon(icon,24.dp,tint=if(selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
        }
        Text(label,style=MaterialTheme.typography.labelMedium,textAlign=TextAlign.Center,
            color=if(selected) scheme.onSurface else scheme.onSurfaceVariant)
    }
}
