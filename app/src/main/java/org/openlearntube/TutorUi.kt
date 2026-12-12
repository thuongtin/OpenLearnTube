package org.openlearntube

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.*

@Composable internal fun TutorPanel(term:String,line:String) {
    var expanded by remember { mutableStateOf(false) }
    StudyButton(if(expanded) "Đóng trợ giảng" else "Trợ giảng AI"){ expanded=!expanded }
    if(!expanded) return
    var provider by remember { mutableStateOf(Tutor.OpenAI) }
    Text("Tắt mặc định. Chỉ gửi khi bạn xác nhận từng lần. Dịch vụ có thể tính phí.")
    for(option in Tutor.entries) {
        StudyButton(option.name,enabled=option!=provider){ provider=option }
    }
    key(provider,term,line) {
        var model by remember { mutableStateOf("") }
        Text("Tới ${provider.host}: từ hoặc cụm «$term» và câu sau, kèm yêu cầu giải nghĩa, dịch và giải thích ngữ pháp. Không gửi âm thanh.")
        Text(line)
        OutlinedTextField(model,{ model=it },Modifier.fillMaxWidth(),singleLine=true,label={Text("Model ID")})
        val selected=provider
        val requestedModel=model
        AiConsent(provider.host,"Gửi tới ${provider.name}",model.matches(Regex("[A-Za-z0-9._-]{1,100}"))) { secret ->
            "AI có thể sai.\n"+selected.ask(secret,selected.request(requestedModel,term,line))
        }
    }
}

@Composable internal fun AiConsent(host:String,label:String,enabled:Boolean,send:suspend (String)->String) {
    val ctx=LocalContext.current
    val vault=remember(host) { AiVault(ctx.applicationContext,host) }
    var saved by remember { mutableStateOf(false) }
    var secret by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    LaunchedEffect(vault) {
        saved=withContext(Dispatchers.IO){ vault.exists() }
        busy=false
    }
    fun runTask(block:suspend ()->String) {
        if(busy) return
        busy=true
        result=""
        scope.launch {
            try { result=withContext(Dispatchers.IO){ block() } }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { result="Không hoàn tất. Kiểm tra khóa, model và kết nối." }
            finally { busy=false }
        }
    }
    Text("Khóa API chỉ dùng cho $host, lưu mã hóa trên máy bằng Android Keystore.")
    if(!saved) {
        NoSuggestions {
            OutlinedTextField(secret,{ secret=it },Modifier.fillMaxWidth(),enabled=!busy,
                label={Text("Khóa API")},singleLine=true,visualTransformation=PasswordVisualTransformation(),
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
        }
        StudyButton("Lưu khóa trên máy",enabled=!busy && secret.isNotBlank()){
            val value=secret
            secret=""
            runTask { vault.save(value); saved=true; "Đã lưu. Chưa gửi dữ liệu." }
        }
    } else {
        StudyButton(label,enabled=enabled && !busy){ runTask { send(vault.read()) } }
        StudyButton("Xóa khóa",enabled=!busy){ runTask { vault.forget(); saved=false; "Đã xóa khóa." } }
    }
    if(busy) Text("Đang xử lý…")
    if(result.isNotEmpty()) Text(result)
}
