package org.openlearntube

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Whether a header row of [width] has room for labelled actions next to its title. The rest get
 * icon buttons that keep the full label for screen readers.
 */
@Composable internal fun labelledHeaderActions(width:Dp,needs:Dp=560.dp):Boolean {
    val scale=LocalDensity.current.fontScale
    return scale<LARGE_TEXT_SCALE && width>=needs*scale.coerceAtLeast(1f)
}

/**
 * An action on a title row: a labelled [StudyButton] when [labelled], otherwise a 48dp icon
 * button. Both carry [semantic] as their single spoken label.
 */
@Composable internal fun HeaderAction(
    label:String,
    icon:ImageVector,
    labelled:Boolean,
    enabled:Boolean=true,
    emphasis:Emphasis=Emphasis.Outlined,
    semantic:String=label,
    danger:Boolean=false,
    onClick:()->Unit,
) {
    if(labelled) {
        StudyButton(label,icon,emphasis,enabled,semantic=semantic,danger=danger,onClick=onClick)
        return
    }
    val scheme=MaterialTheme.colorScheme
    IconButton(onClick=onClick,enabled=enabled,
        modifier=Modifier.buttonSemantics(semantic,enabled,remember { ButtonFocus() },onClick=onClick)) {
        Icon(icon,contentDescription=null,tint=when {
            !enabled -> scheme.onSurface.copy(alpha=.38f)
            danger -> scheme.error
            else -> scheme.onSurfaceVariant
        })
    }
}

/** The current time, read again every minute so "vừa xong" and "3 giờ trước" stay true on an open page. */
@Composable internal fun rememberMinuteClock():Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while(true) {
            delay(60_000-now%60_000)
            now=System.currentTimeMillis()
        }
    }
    return now
}
