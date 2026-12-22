package org.openlearntube

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.openlearntube.ui.AppIcons

/** Pages that Settings opens; Back from any of them returns to Settings. */
internal val settingsPages=setOf("restore","captions","licenses")

/**
 * Settings: the occasional tools that used to sit on Today beside the daily study. Each row says
 * what the page is for, so a new learner can tell they are not part of the study flow.
 */
@Composable internal fun SettingsPage(m:Desk) = PageColumn {
    // Grouped by what the learner came to change; a clearing button sits under the data it clears.
    SettingsGroup("Phụ đề và AI") {
        ListRow("Phụ đề trên máy","Tạo phụ đề cho video không có phụ đề tiếng Anh.",AppIcons.ClosedCaption) { m.openCaptions() }
        Inset { GeminiKeySetting(); ForgetAiKeys() }
    }
    SettingsGroup("Dữ liệu học") {
        ListRow("Khôi phục dữ liệu học","Nhập lại sổ từ và lịch ôn từ bản sao lưu.",AppIcons.History) { m.navigate("restore") }
        Inset { ClearPractice() }
    }
    SettingsGroup("Giới thiệu") {
        ListRow("Quyền riêng tư và giấy phép","Dữ liệu nào ở trên máy, nguồn từ điển và giấy phép.",AppIcons.Shield) { m.navigate("licenses") }
    }
}

@Composable private fun SettingsGroup(title:String,rows:@Composable ColumnScope.()->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        SectionCard(padding=0.dp) { Column(Modifier.padding(vertical=8.dp),content=rows) }
    }
}

/** Lines a button up with the text of the rows above it. */
@Composable private fun Inset(content:@Composable ColumnScope.()->Unit) = Column(Modifier.padding(horizontal=16.dp),content=content)
