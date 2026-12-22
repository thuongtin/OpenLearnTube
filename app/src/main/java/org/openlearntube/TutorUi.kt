package org.openlearntube

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

private const val DRAFT_NOTE="Xem bản nháp ở trên. Chưa lưu."

// Kept by Desk for one lookup only. Never put API credentials in saved state.
internal class TutorSession(private val scope:CoroutineScope) {
    var expanded by mutableStateOf(false)
    var provider by mutableStateOf(Tutor.Gemini)
    var suggest by mutableStateOf(false)
    var quiz by mutableStateOf(false)
    var question by mutableStateOf<AiQuestion?>(null)
    var picked by mutableStateOf<Int?>(null)
    private var draftCard by mutableStateOf<CardDraft?>(null)
    // Any change to the draft card retires the note that points at it.
    var proposal:CardDraft?
        get()=draftCard
        set(value) { draftCard=value; if(answer==DRAFT_NOTE) answer="" }
    var draft by mutableStateOf("")
    var model by mutableStateOf(GeminiModels.FAST)
    var answer by mutableStateOf("")
    var loading by mutableStateOf(false)
        private set

    private var job:Job?=null

    fun cancel() { job?.cancel() }

    fun clearResult() {
        answer=""
        question=null
        picked=null
    }

    fun submit(block:suspend ()->String) {
        if(loading) return
        loading=true
        answer=""
        job=scope.launch {
            try { answer=withContext(Dispatchers.IO) { block() } }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) { answer=aiFailureMessage(e) }
            finally { loading=false }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun TutorPanel(term:String,line:String,session:TutorSession,onSuggestion:((CardDraft)->Unit)?=null) {
    val expanded=session.expanded
    StudyButton(if(expanded) "Đóng trợ giảng" else "Trợ giảng AI"){ session.expanded=!expanded }
    if(!expanded) return
    val provider=session.provider
    Text("Tắt mặc định. Chỉ gửi khi bạn xác nhận từng lần. Dịch vụ có thể tính phí.")
    SegmentedButtons("Nhà cung cấp AI",Tutor.entries.map { it.name },provider.ordinal,enabled=!session.loading) { index ->
        val option=Tutor.entries[index]
        if(option!=provider) {
            session.draft=""; session.provider=option; session.clearResult()
            session.model=if(option==Tutor.Gemini) GeminiModels.FAST else ""
        }
    }
    key(provider,term,line) {
        val model=session.model
        Text("Tới ${provider.host}: từ hoặc cụm «$term» và câu sau, theo tác vụ đã chọn. Không gửi âm thanh.")
        Text(line)
        if(provider==Tutor.Gemini) {
            Text(GEMINI_DATA_USE)
            val better=model==GeminiModels.BETTER
            StudyButton(if(better) "Dùng model nhanh, rẻ hơn" else "Chất lượng cao hơn (tốn phí hơn)",enabled=!session.loading) {
                session.model=if(better) GeminiModels.FAST else GeminiModels.BETTER
                session.clearResult()
            }
        }
        OutlinedTextField(model,{ session.model=it; session.clearResult() },Modifier.fillMaxWidth(),enabled=!session.loading,singleLine=true,label={Text("Model ID")})
        val suggest=session.suggest && onSuggestion!=null
        val quiz=session.quiz && !suggest
        if(onSuggestion!=null && !quiz) StudyButton(if(suggest) "Quay lại hội thoại" else "Gợi ý thẻ bằng AI",enabled=!session.loading) {
            session.suggest=!suggest
            session.clearResult()
        }
        if(!suggest) StudyButton(if(quiz) "Quay lại hội thoại" else "Câu hỏi luyện tập bằng AI",enabled=!session.loading) {
            session.quiz=!quiz
            session.clearResult()
        }
        if(suggest && onSuggestion!=null) {
            Text("Chỉ gửi từ và câu trên để xin nghĩa, ví dụ và ghi chú. Không gửi hội thoại hoặc ghi chú riêng. AI có thể sai.")
            AiConsent(provider.host,"Xác nhận gửi tới ${provider.name}",validModelId(model),session) { secret ->
                val body=provider.request(model,term,line,question=CARD_REQUEST,schema=cardSchema())
                val proposal=parseDraft(provider.ask(secret,body))
                withContext(Dispatchers.Main) { onSuggestion(proposal) }
                DRAFT_NOTE
            }
        } else if(quiz) {
            Text("Chỉ gửi từ và câu trên để tạo một câu hỏi. Không ghi vào sổ từ hay lịch ôn. AI có thể sai.")
            session.question?.let { AiQuestionView(it,session.picked) { choice -> session.picked=choice } }
            AiConsent(provider.host,"Tạo câu hỏi với ${provider.name}",validModelId(model),session) { secret ->
                val body=provider.request(model,term,line,question=QUIZ_REQUEST,schema=questionSchema())
                val question=parseQuestion(provider.ask(secret,body))
                withContext(Dispatchers.Main) { session.picked=null; session.question=question }
                ""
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
            Text("AI:")
            MarkdownText(turn.reply)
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
            val turn=selected.turn(secret,selected.request(requestedModel,term,line,history,question),question)
            withContext(Dispatchers.Main) {
                synchronized(prefs) {
                    if((prefs.getString(id,null) ?: "[]")!=snapshot) "Hội thoại đã thay đổi. Vui lòng thử lại."
                    else {
                        prefs.edit().putString(id,encodeTurns(history+turn)).apply()
                        session.draft=""
                        ""
                    }
                }
            }
        }
}

@Composable internal fun AiConsent(host:String,label:String,enabled:Boolean,session:TutorSession?=null,
    cancelLabel:String="Hủy yêu cầu",busyLabel:String="Đang xử lý…",purpose:String="dùng tính năng này",send:suspend (String)->String) {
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
            catch(e:Exception) { result=aiFailureMessage(e) }
            finally { working=false }
        }
    }
    Text("Khóa API chỉ dùng cho $host, lưu mã hóa trên máy bằng Android Keystore.")
    val openSettings=LocalOpenSettings.current
    if(!saved) {
        // Without a key there is no start button, so say why.
        if(!working) Text("Cần khóa ${Tutor.entries.firstOrNull { it.host==host }?.name ?: host} để $purpose.")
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
        if(host==GEMINI_HOST && openSettings!=null && !working)
            StudyButton("Quản lý khóa Gemini trong Cài đặt",emphasis=Emphasis.Text,enabled=!busy,onClick=openSettings)
    } else {
        StudyButton(label,enabled=enabled && !busy){ result=""
            if(session==null) runTask { send(vault.read()) }
            else session.submit { send(vault.read()) }
         }
        // Settings owns the Gemini key, so no delete button sits next to the send button.
        if(host==GEMINI_HOST && openSettings!=null)
            StudyButton("Quản lý khóa Gemini trong Cài đặt",emphasis=Emphasis.Text,enabled=!busy,onClick=openSettings)
        else StudyButton("Xóa khóa",enabled=!busy){ session?.answer=""; runTask { vault.forget(); saved=false; "Đã xóa khóa." } }
    }
    if(busy) Text(busyLabel)
    if(session?.loading==true) StudyButton(cancelLabel) { session.cancel() }
    if(result.isNotEmpty()) Text(result)
    session?.answer?.takeIf { it.isNotEmpty() }?.let { Text(it) }
}
