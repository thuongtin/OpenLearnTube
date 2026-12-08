package org.openlearntube

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.openlearntube.ui.rememberKeptScrollState

@Composable internal fun RestorePage(m:Desk) {
    val ctx=LocalContext.current.applicationContext
    var picked by remember { mutableStateOf<android.net.Uri?>(null) }
    val running=m.restoreRunning
    val status=m.restoreStatus
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        picked=if(res.resultCode==Activity.RESULT_OK) res.data?.data?.takeIf { it.scheme=="content" } else null
    }
    Column(Modifier.verticalScroll(rememberKeptScrollState()).padding(16.dp)) {
        Heading("Khôi phục dữ liệu học")
        Text("Chỉ nhập bảng học schema v2 vào thư viện trống. Không hỗ trợ gói media, cài đặt hay bản sao toàn ứng dụng. Hãy chọn tài liệu cục bộ tin cậy.")
        Action("Chọn tài liệu cục bộ",!running){picker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_LOCAL_ONLY,true))}
        Action("Kiểm tra dữ liệu hiện tại",!running){m.restoreWork("Đã kiểm tra"){LocalRestore.inspect(StudyDb.get(ctx))}}
        if(status.isNotEmpty())Text(status)
    }
    picked?.let { uri -> AlertDialog(onDismissRequest={picked=null},title={Text("Nhập vào thư viện trống?")},text={Text("Ứng dụng sẽ kiểm định dạng, quan hệ và SHA-256. Nếu không hợp lệ sẽ không ghi thay đổi.")},confirmButton={Action("Xác nhận nhập"){picked=null;m.restoreWork("Đã nhập"){requireNotNull(ctx.contentResolver.openInputStream(uri)).use { LocalRestore.import(StudyDb.get(ctx),it) }}}},dismissButton={Action("Hủy"){picked=null}}) }
}
