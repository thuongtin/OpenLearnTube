package org.openlearntube

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.openlearntube.ui.AppIcons

/** The lazy key of [ClearNotebook], the last row of Sổ từ. */
internal const val CLEAR_ALL_KEY="clear-all"

/**
 * The action that deletes every card, kept below the last card behind a divider and a line that says what it removes.
 * At the head of the page it sat between search and the first card, where a stray tap could reach it.
 */
@Composable internal fun ClearNotebook(clear:()->Unit) {
    Column(Modifier.fillMaxWidth().padding(top=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Text("Xóa mọi thẻ cùng lịch ôn của chúng. Lịch sử xem và bài đã tải vẫn được giữ.",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        StudyButton("Xóa toàn bộ thẻ và lịch ôn",AppIcons.DeleteOutline,Emphasis.Text,danger=true,onClick=clear)
    }
}
