package org.openlearntube

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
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

/**
 * A text [field] with its [button] at the end of the same line when [fitsBeside] allows it, else the
 * button under the field, [below] apart and full width when [fillBelow].
 *
 * One plain layout places both whichever way they land, so the field keeps its node, focus and input
 * session; a BoxWithConstraints branch would compose the field again in another place, in a subcomposition.
 */
@Composable internal fun FieldWithButton(
    field:@Composable ()->Unit,
    button:@Composable ()->Unit,
    modifier:Modifier=Modifier,
    needs:Dp=480.dp,
    below:Dp=12.dp,
    fillBelow:Boolean=false,
) {
    val fontScale=LocalDensity.current.fontScale
    Layout(listOf(field,button),modifier) { (fields,buttons),constraints ->
        val f=fields.single(); val b=buttons.single()
        val loose=constraints.copy(minWidth=0,minHeight=0)
        if(constraints.hasBoundedWidth && fitsBeside(constraints.maxWidth.toDp(),fontScale,needs)) {
            val width=constraints.maxWidth
            val bp=b.measure(loose)
            val fieldWidth=(width-bp.width-12.dp.roundToPx()).coerceAtLeast(0)
            val fp=f.measure(loose.copy(minWidth=fieldWidth,maxWidth=fieldWidth))
            // The outlined field's label notch sits above its box, so the button centres a little lower.
            val drop=4.dp.roundToPx()
            val height=maxOf(fp.height,bp.height+2*drop)
            layout(width,height) {
                fp.placeRelative(0,(height-fp.height)/2)
                bp.placeRelative(width-bp.width,(height-bp.height)/2+drop)
            }
        } else {
            val fp=f.measure(if(constraints.hasBoundedWidth) loose.copy(minWidth=constraints.maxWidth) else loose)
            val width=if(constraints.hasBoundedWidth) constraints.maxWidth else fp.width
            val bp=b.measure(if(fillBelow) loose.copy(minWidth=width,maxWidth=width) else loose)
            val gap=below.roundToPx()
            layout(width,fp.height+gap+bp.height) {
                fp.placeRelative(0,0)
                bp.placeRelative(0,fp.height+gap)
            }
        }
    }
}
