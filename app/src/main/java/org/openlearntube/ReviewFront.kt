package org.openlearntube

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.StudyType

/**
 * The prompt side of a review card: the gap, the meaning that names it and the saved sentence to hear.
 * The meaning hint matches the quiz cloze, so the learner recalls the English word from its meaning;
 * [onListen] plays only the saved sentence and leaves the card unflipped.
 */
@Composable internal fun ReviewFront(card:Card,cloze:String,onListen:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    SectionCard(padding=24.dp) {
        Eyebrow("Nhớ lại từ còn thiếu")
        Text(cloze,style=StudyType.cloze)
        if(card.gloss.isNotBlank()) Text("Nghĩa: ${card.gloss}",style=MaterialTheme.typography.bodyMedium,color=scheme.onSurfaceVariant)
        Text(card.sourceLine(),style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
        StudyButton("Nghe mẫu",AppIcons.VolumeUp,Emphasis.Tonal,onClick=onListen)
    }
}
