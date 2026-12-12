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

// Kept by Desk for one lookup only. Never put API credentials in saved state.
internal class TutorSession(private val scope:CoroutineScope) {
    var expanded by mutableStateOf(false)
    var provider by mutableStateOf(Tutor.OpenAI)
    var suggest by mutableStateOf(false)
    var proposal by mutableStateOf<CardDraft?>(null)
    var draft by mutableStateOf("")
    var model by mutableStateOf("")
    var answer by mutableStateOf("")
    var loading by mutableStateOf(false)
        private set

    fun submit(block:suspend ()->String) {
        if(loading) return
        loading=true
        answer=""
        scope.launch {
            try { answer=withContext(Dispatchers.IO) { block() } }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { answer="Không hoàn tất. Kiểm tra khóa, model và kết nối." }
            finally { loading=false }
        }
    }
}

@Composable internal fun TutorPanel(term:String,line:String,session:TutorSession,onSuggestion:((CardDraft)->Unit)?=null) {
    val expanded=session.expanded
    StudyButton(if(expanded) "Đóng trợ giảng" else "Trợ giảng AI"){ session.expanded=!expanded }
    if(!expanded) return
    val provider=session.provider
    Text("Tắt mặc định. Chỉ gửi khi bạn xác nhận từng lần. Dịch vụ có thể tính phí.")
    for(option in Tutor.entries) {
        StudyButton(option.name,enabled=option!=provider && !session.loading){ session.draft=""; session.provider=option; session.model=""; session.answer="" }
    }
    key(provider,term,line) {
        val model=session.model
        Text("Tới ${provider.host}: từ hoặc cụm «$term» và câu sau, theo tác vụ đã chọn. Không gửi âm thanh.")
        Text(line)
        OutlinedTextField(model,{ session.model=it; session.answer="" },Modifier.fillMaxWidth(),enabled=!session.loading,singleLine=true,label={Text("Model ID")})
        val suggest=session.suggest
        if(onSuggestion!=null) StudyButton(if(suggest) "Quay lại hội thoại" else "Gợi ý thẻ bằng AI",enabled=!session.loading) {
            session.suggest=!suggest
            session.answer=""
        }
        if(suggest && onSuggestion!=null) {
            Text("Chỉ gửi từ và câu trên để xin nghĩa, ví dụ và ghi chú. Không gửi hội thoại hoặc ghi chú riêng. AI có thể sai.")
            AiConsent(provider.host,"Xác nhận gửi tới ${provider.name}",validModelId(model),session) { secret ->
                val body=provider.request(model,term,line,question=CARD_REQUEST)
                val proposal=parseDraft(provider.ask(secret,body))
                withContext(Dispatchers.Main) { onSuggestion(proposal) }
                "Xem bản nháp ở trên. Chưa lưu."
            }
        } else {
            Conversation(term,line,session,provider,model)
        }
    }
}

@Composable private fun Conversation(term:String,line:String,session:TutorSession,provider:Tutor,model:String) {
        val context=LocalContext.current.applicationContext
        val prefs=remember { context.getSharedPreferences("tutor_dialogs",0) }
        val id=remember { org.json.JSONArray().put(provider.name).put(term).put(line).toString() }
        var raw by remember { mutableStateOf("[]") }
        var ready by remember { mutableStateOf(false) }
        DisposableEffect(id) {
            val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener { store, changed ->
                if(changed==id) raw=store.getString(id,null) ?: "[]"
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        LaunchedEffect(id) {
            withContext(Dispatchers.IO) { prefs.contains(id) }
            raw=prefs.getString(id,null) ?: "[]"
            ready=true
        }
        val history=remember(raw) { decodeTurns(raw) }
        Text("Lưu trên máy tối đa 5 lượt cho từ và câu này theo nhà cung cấp. Khi xác nhận, gửi cả các lượt hiển thị và câu hỏi mới. AI có thể sai.")
        for(turn in history) {
            Text("Bạn: "+turn.question.ifBlank { "Giải nghĩa, dịch và ngữ pháp" })
            Text("AI: "+turn.reply)
        }
        if(history.isNotEmpty()) StudyButton("Xóa hội thoại",enabled=!session.loading) {
            synchronized(prefs) { prefs.edit().remove(id).apply() }
            session.answer=""
            session.draft=""
        }
        NoSuggestions {
            OutlinedTextField(session.draft,{ if(it.length<=800) session.draft=it },Modifier.fillMaxWidth(),
                enabled=!session.loading,label={Text("Hỏi thêm (tối đa 800 ký tự)")})
        }
        val question=session.draft.trim()
        val snapshot=raw
        val selected=provider
        val requestedModel=model
        AiConsent(provider.host,"Gửi tới ${provider.name}",ready && validModelId(model),session) { secret ->
            val reply=selected.ask(secret,selected.request(requestedModel,term,line,history,question))
            withContext(Dispatchers.Main) {
                synchronized(prefs) {
                    if((prefs.getString(id,null) ?: "[]")!=snapshot) "Hội thoại đã thay đổi. Vui lòng thử lại."
                    else {
                        prefs.edit().putString(id,encodeTurns(history+Turn(question,reply))).apply()
                        session.draft=""
                        ""
                    }
                }
            }
        }
}

@Composable internal fun AiConsent(host:String,label:String,enabled:Boolean,session:TutorSession?=null,send:suspend (String)->String) {
    val ctx=LocalContext.current
    val vault=remember(host) { AiVault(ctx.applicationContext,host) }
    var saved by remember { mutableStateOf(false) }
    var secret by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(true) }
    val busy=working || session?.loading==true
    var result by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    LaunchedEffect(vault) {
        saved=withContext(Dispatchers.IO){ vault.exists() }
        working=false
    }
    fun runTask(block:suspend ()->String) {
        if(busy) return
        working=true
        result=""
        scope.launch {
            try { result=withContext(Dispatchers.IO){ block() } }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { result="Không hoàn tất. Kiểm tra khóa, model và kết nối." }
            finally { working=false }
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
        StudyButton(label,enabled=enabled && !busy){ result=""
            if(session==null) runTask { send(vault.read()) }
            else session.submit { send(vault.read()) }
         }
        StudyButton("Xóa khóa",enabled=!busy){ session?.answer=""; runTask { vault.forget(); saved=false; "Đã xóa khóa." } }
    }
    if(busy) Text("Đang xử lý…")
    if(result.isNotEmpty()) Text(result)
    session?.answer?.takeIf { it.isNotEmpty() }?.let { Text(it) }
}
