package org.openlearntube

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.openlearntube.ui.AppIcons

/** One line of the restore rules, with a leading mark. */
@Composable private fun Rule(icon:androidx.compose.ui.graphics.vector.ImageVector,text:String) =
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top) {
        Icon(icon,null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
    }

/** Restores the study tables from a local backup into an empty library, after the learner confirms. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun RestorePage(m:Desk) {
    val ctx=LocalContext.current.applicationContext
    var picked by remember { mutableStateOf<android.net.Uri?>(null) }
    val running=m.restoreRunning
    val status=m.restoreStatus
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        picked=if(res.resultCode==Activity.RESULT_OK) res.data?.data?.takeIf { it.scheme=="content" } else null
    }
    PageColumn {
        SectionCard {
            Rule(AppIcons.Book,"Chỉ nhập bảng học schema v2 vào thư viện trống.")
            Rule(AppIcons.WarningAmber,"Không hỗ trợ gói media, cài đặt hay bản sao toàn ứng dụng.")
            Rule(AppIcons.Shield,"Hãy chọn tài liệu cục bộ tin cậy.")
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            StudyButton("Chọn tài liệu cục bộ",AppIcons.Folder,Emphasis.Filled,enabled=!running) {
                picker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/octet-stream").putExtra(Intent.EXTRA_LOCAL_ONLY,true))
            }
            StudyButton("Kiểm tra dữ liệu hiện tại",enabled=!running) {
                m.restoreWork("Đã kiểm tra"){LocalRestore.inspect(StudyDb.get(ctx))}
            }
        }
        if(status.isNotEmpty()) SectionCard(Modifier.semantics { liveRegion=LiveRegionMode.Polite }) {
            Text(status,style=MaterialTheme.typography.bodyMedium)
        }
    }
    picked?.let { uri ->
        AppDialog("Nhập vào thư viện trống?",{ picked=null },actions={
            StudyButton("Hủy",emphasis=Emphasis.Text) { picked=null }
            StudyButton("Xác nhận nhập",emphasis=Emphasis.Filled) {
                picked=null
                m.restoreWork("Đã nhập"){requireNotNull(ctx.contentResolver.openInputStream(uri)).use { LocalRestore.import(StudyDb.get(ctx),it) }}
            }
        }) {
            Text("Ứng dụng sẽ kiểm định dạng, quan hệ và SHA-256. Nếu không hợp lệ sẽ không ghi thay đổi.",
                style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
