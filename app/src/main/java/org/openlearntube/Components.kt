package org.openlearntube

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens

/**
 * The shared M3 dialog frame: 328dp at most, 28dp corners, a title, scrollable content and an
 * action row. Content scrolls so 200% text never pushes the actions off screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun AppDialog(
    title:String,
    onDismiss:()->Unit,
    actions:@Composable RowScope.()->Unit,
    content:@Composable ColumnScope.()->Unit,
) {
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.padding(24.dp).widthIn(max=Dimens.dialogMax).fillMaxWidth(),shape=RoundedCornerShape(28.dp),
            color=MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(top=24.dp,start=24.dp,end=24.dp,bottom=16.dp)) {
                Text(title,Modifier.semantics { heading() },style=MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f,fill=false).padding(top=16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
                FlowRow(Modifier.fillMaxWidth().padding(top=16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.End),
                    content={ actions() })
            }
        }
    }
}

/** A confirmation with "Hủy" and one confirm action, drawn in the error colour when it deletes. */
@Composable internal fun ConfirmDialog(
    title:String,
    text:String,
    confirmLabel:String,
    destructive:Boolean,
    onConfirm:()->Unit,
    onDismiss:()->Unit,
    detail:String?=null,
) = AppDialog(title,onDismiss,actions={
    StudyButton("Hủy",emphasis=Emphasis.Text,onClick=onDismiss)
    StudyButton(confirmLabel,emphasis=if(destructive) Emphasis.Text else Emphasis.Filled,danger=destructive) { onConfirm();onDismiss() }
}) {
    Text(text,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    if(detail!=null) Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * A row of mutually exclusive buttons. Each segment is a button that reports whether it is
 * selected; the group is read with its label first.
 */
@Composable internal fun SegmentedButtons(groupLabel:String,options:List<String>,selected:Int,modifier:Modifier=Modifier,enabled:Boolean=true,onSelect:(Int)->Unit) {
    val scheme=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(50)
    Row(modifier.fillMaxWidth().semantics { isTraversalGroup=true;contentDescription=groupLabel }
        .clip(shape).border(1.dp,scheme.outline,shape).height(IntrinsicSize.Min)) {
        options.forEachIndexed { index,label ->
            val on=index==selected
            val click={ onSelect(index) }
            if(index>0) Box(Modifier.width(1.dp).fillMaxHeight().background(scheme.outline))
            Row(
                Modifier.weight(1f).semantics { this.selected=on }
                    .buttonSemantics(label,enabled,remember { ButtonFocus() },onClick=click)
                    .heightIn(min=Dimens.touch).background(if(on) scheme.secondaryContainer else scheme.surface)
                    .clickable(enabled=enabled,onClick=click).padding(horizontal=8.dp,vertical=6.dp),
                verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterHorizontally),
            ) {
                val color=if(!enabled) scheme.onSurface.copy(alpha=.38f) else if(on) scheme.onSecondaryContainer else scheme.onSurface
                if(on) TextIcon(Icons.Outlined.Check,18.dp,tint=color)
                Text(label,style=MaterialTheme.typography.labelLarge,color=color,textAlign=TextAlign.Center)
            }
        }
    }
}

/** One answer in a single-choice group: a 52dp row with a radio mark. */
@Composable internal fun ChoiceRow(label:String,checked:Boolean,wrong:Boolean,modifier:Modifier=Modifier,onClick:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(14.dp)
    val edge=when { checked && wrong -> BorderStroke(2.dp,scheme.error); checked -> BorderStroke(2.dp,scheme.primary)
        else -> BorderStroke(1.dp,scheme.outlineVariant) }
    Row(
        modifier.fillMaxWidth().semantics { selected=checked }
            .buttonSemantics(label,true,remember { ButtonFocus() },Role.RadioButton,onClick=onClick)
            .heightIn(min=52.dp).clip(shape).border(edge,shape)
            .background(if(checked && !wrong) scheme.primaryContainer.copy(alpha=.35f) else scheme.surface)
            .clickable(onClick=onClick).padding(horizontal=16.dp,vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp),
    ) {
        TextIcon(if(checked) AppIcons.RadioButtonChecked else AppIcons.RadioButtonUnchecked,24.dp,
            tint=when { checked && wrong -> scheme.error; checked -> scheme.primary; else -> scheme.onSurfaceVariant })
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
    }
}

/** A single-choice group for [ChoiceRow]s. */
@Composable internal fun ChoiceGroup(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) =
    Column(modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)

/** A centred empty state with an icon disc, a title, a hint and optional actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun EmptyState(icon:ImageVector,title:String,hint:String,modifier:Modifier=Modifier,actions:@Composable RowScope.()->Unit={}) {
    val scheme=MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(scheme.surfaceContainerHigh),contentAlignment=Alignment.Center) {
            Icon(icon,null,Modifier.size(28.dp),tint=scheme.onSurfaceVariant)
        }
        Text(title,style=MaterialTheme.typography.titleMedium,textAlign=TextAlign.Center)
        Text(hint,style=MaterialTheme.typography.bodyMedium,color=scheme.onSurfaceVariant,textAlign=TextAlign.Center)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally),
            verticalArrangement=Arrangement.spacedBy(8.dp),content={ actions() })
    }
}

/** A tinted status chip, such as a pack's readiness; [checking] is the neutral state while a check runs. */
@Composable internal fun StatusChip(text:String,error:Boolean,modifier:Modifier=Modifier,checking:Boolean=false) {
    val scheme=MaterialTheme.colorScheme
    Surface(modifier,shape=RoundedCornerShape(8.dp),
        color=when { error -> scheme.errorContainer; checking -> scheme.surfaceContainerHigh; else -> scheme.primaryContainer },
        contentColor=when { error -> scheme.onErrorContainer; checking -> scheme.onSurfaceVariant; else -> scheme.onPrimaryContainer }) {
        Row(Modifier.padding(horizontal=10.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            TextIcon(when { error -> AppIcons.ErrorOutline; checking -> AppIcons.Schedule; else -> Icons.Outlined.Check },16.dp)
            Text(text,style=MaterialTheme.typography.labelLarge.copy(fontWeight=FontWeight.Medium))
        }
    }
}
