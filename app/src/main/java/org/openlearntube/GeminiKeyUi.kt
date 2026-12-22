package org.openlearntube

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Leads to the key entry on Settings from a place that needs a Gemini key; null where there is no way there. */
internal val LocalOpenSettings=staticCompositionLocalOf<(()->Unit)?> { null }

/** Enter, replace or delete the one Gemini key every Gemini feature uses. The saved key is never shown. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun GeminiKeySetting() {
    val ctx=LocalContext.current.applicationContext
    val vault=remember(ctx) { AiVault(ctx,GEMINI_HOST) }
    var saved by remember { mutableStateOf<Boolean?>(null) }
    var secret by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    // The result of the last action, with whether a key should exist for it to still be true.
    var result by remember { mutableStateOf<Pair<String,Boolean?>?>(null) }
    var version by remember { mutableIntStateOf(0) }
    val scope=rememberCoroutineScope()
    val progress by CaptionJobs.progress.collectAsState()
    // "Delete all keys" below writes the same store, so the status follows the store itself.
    DisposableEffect(ctx) {
        val prefs=ctx.getSharedPreferences("ai",Context.MODE_PRIVATE)
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { _,_ -> version++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(version) { saved=withContext(Dispatchers.IO) { vault.exists() } }
    fun run(done:String,exists:Boolean,block:()->Unit) {
        working=true
        result=null
        // Report on the main thread, so the result is drawn even when nothing else changes.
        scope.launch(Dispatchers.Main) {
            result=withContext(Dispatchers.IO) {
                try { block(); done to exists }
                catch(_:IllegalArgumentException) { "Khóa không hợp lệ. Hãy dán lại đúng khóa API." to null }
                catch(_:Exception) { "Chưa thực hiện được. Hãy thử lại." to null }
            }
            working=false
        }
    }
    Column(Modifier.padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Khóa Gemini",style=MaterialTheme.typography.titleSmall)
        Text(when(saved) { null->"Đang kiểm tra…"; true->"Đã lưu khóa Gemini trên máy."; false->"Chưa có khóa Gemini." })
        Text("Dùng chung cho trợ giảng, phụ đề và giọng nói. Khóa lưu mã hóa trên máy. Lưu khóa không gửi dữ liệu, không bật tính năng nào; mỗi lần gửi vẫn hỏi bạn xác nhận.",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        NoSuggestions {
            OutlinedTextField(secret,{ secret=it },Modifier.fillMaxWidth(),enabled=!working && saved!=null,singleLine=true,
                label={Text(if(saved==true) "Khóa API Gemini mới" else "Khóa API Gemini")},
                visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            StudyButton(if(saved==true) "Thay khóa Gemini" else "Lưu khóa Gemini",enabled=!working && saved!=null && secret.isNotBlank()) {
                val value=secret.trim()
                secret=""
                run("Đã lưu khóa.",true) { vault.save(value) }
            }
            if(saved==true) StudyButton("Xóa khóa Gemini",enabled=!working && progress==null,danger=true) { confirm=true }
        }
        result?.let { (text,exists) -> if(exists==null || exists==saved) Text(text) }
    }
    if(confirm) ConfirmDialog("Xóa khóa Gemini?","Xóa khóa Gemini đã lưu trên máy.","Xóa",true,
        onConfirm={ confirm=false; if(!CaptionJobs.running) run("Đã xóa khóa.",false) { vault.forget() } },
        onDismiss={ confirm=false },detail="Bạn cần nhập lại khóa để sử dụng dịch vụ.")
}
