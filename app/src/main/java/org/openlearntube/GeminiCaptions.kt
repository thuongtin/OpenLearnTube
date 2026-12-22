package org.openlearntube

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Base64

/** True for captions Gemini wrote, including ones stored by an earlier model. */
internal fun geminiCaptions(model:String?)=model?.startsWith("gemini")==true

/** A verbatim transcription with word timestamps of one WAV clip, sent inline and not retained. */
internal fun transcriptionRequest(wav:ByteArray):JSONObject {
    val audio=JSONObject().put("type","audio").put("mime_type","audio/wav")
        .put("data",Base64.getEncoder().encodeToString(wav))
    val mode=JSONObject().put("type","verbatim").put("timestamp_granularities",JSONArray().put("word"))
    val config=JSONObject().put("language_codes",JSONArray().put("en-US")).put("mode",mode)
    return JSONObject().put("model",GeminiModels.TRANSCRIBE).put("store",false)
        .put("input",JSONArray().put(audio))
        .put("generation_config",JSONObject().put("transcription_config",config))
}

/** Milliseconds from a duration string such as "0.100s". */
private fun offsetMs(value:String):Long {
    require(value.endsWith("s"))
    val seconds=value.dropLast(1).toBigDecimal()
    require(seconds.signum()>=0 && seconds<=java.math.BigDecimal(3600))
    return seconds.movePointRight(3).toLong()
}

/**
 * The words of a transcription response, placed [offset] ms into the lesson. A word's text is cut
 * from the transcript up to the next word, so it keeps its punctuation; the cut points are the
 * API's UTF-8 byte offsets. A clip with no speech gives no words.
 */
internal fun transcriptionWords(body:JSONObject,offset:Long,duration:Long):List<HeardWord> {
    require(offset>=0 && duration in 1..MAX_CLIP_MS)
    if(body.getString("status")!="completed") throw AiIncomplete()
    val out=ArrayList<HeardWord>()
    val steps=body.getJSONArray("steps")
    for(i in 0 until steps.length()) {
        val step=steps.getJSONObject(i)
        if(step.getString("type")!="model_output") continue
        val content=step.optJSONArray("content") ?: continue
        for(j in 0 until content.length()) {
            val part=content.getJSONObject(j)
            if(part.getString("type")!="text") continue
            val text=part.getString("text")
            val annotations=part.optJSONArray("annotations")
            val words=(0 until (annotations?.length() ?: 0)).map { annotations!!.getJSONObject(it) }
                .filter { it.getString("type")=="word_info" }
            // Speech without word timing cannot be placed, so it is not quietly dropped.
            require(words.isNotEmpty() || text.isBlank())
            val bytes=text.toByteArray(Charsets.UTF_8)
            words.forEachIndexed { k,word ->
                val from=word.optInt("start_index",-1)
                val next=words.getOrNull(k+1)?.optInt("start_index",-1) ?: bytes.size
                val cut=if(from>=0 && next>from && next<=bytes.size) String(bytes,from,next-from,Charsets.UTF_8) else ""
                val spoken=cut.trim().ifEmpty { word.getString("text").trim() }
                require(spoken.isNotEmpty() && spoken.length<=200)
                val start=offsetMs(word.getString("start_offset"))
                val end=offsetMs(word.getString("end_offset"))
                require(start<=end && end<=duration+CLIP_SLACK_MS)
                out+=HeardWord(spoken,offset+minOf(start,duration),offset+minOf(end,duration))
                require(out.size<=MAX_CLIP_WORDS)
            }
        }
    }
    return out
}

private const val MAX_CLIP_MS=30_000L
/** Offsets may round just past the end of a clip. */
private const val CLIP_SLACK_MS=500L
private const val MAX_CLIP_WORDS=400

internal suspend fun transcribeWindow(file:File,offset:Long,key:String,client:OkHttpClient=aiClient):List<HeardWord> {
    val duration=(file.length()-Pcm.HEADER)*1000/(2*Pcm.RATE)
    require(duration in 1..MAX_CLIP_MS)
    val request=Request.Builder().url("https://$GEMINI_HOST/v1beta/interactions")
        .header("x-goog-api-key",key).header("Api-Revision",GEMINI_API_REVISION)
    return transcriptionWords(aiCall(request,transcriptionRequest(file.readBytes()),client),offset,duration)
}

@Composable internal fun GeminiOffer(m:Desk,v:Video) {
    var open by remember(v.id) { mutableStateOf(false) }
    StudyButton(if(open) "Đóng Gemini" else "Thử phụ đề Gemini"){ open=!open }
    if(!open) return
    val ctx=LocalContext.current
    val permission=rememberCaptionPermission()
    Text("Tắt mặc định. Khi xác nhận, âm thanh của cả bài «${v.title}» được chia đoạn gửi đến Google ($GEMINI_HOST), không gửi mic. Gemini viết lời EN và mốc từng từ, không cần model trên máy. Tối đa 60 phút. Hủy sẽ dừng các đoạn chưa gửi.")
    Text("Ước tính với khóa trả phí: khoảng 0,0032 USD mỗi phút âm thanh, bài 60 phút khoảng 0,19 USD. $GEMINI_DATA_USE")
    AiConsent(GEMINI_HOST,"Gửi âm thanh bài này đến Google",!CaptionJobs.running) {
        withContext(Dispatchers.Main) {
            permission {
                val audio=v.audio ?: v.video
                if(m.video!=v || audio==null || v.en!=null || CaptionJobs.running ||
                    !CaptionJobs.start(ctx,CaptionRequest(v.id,v.title,audio,null,gemini=true)))
                    m.message="Bài đã thay đổi hoặc đang bận."
            }
            ""
        }
    }
}

@Composable internal fun ForgetAiKeys() {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    val progress by CaptionJobs.progress.collectAsState()
    var confirm by remember { mutableStateOf(false) }
    StudyButton("Xóa mọi khóa AI trên máy",enabled=progress==null) { confirm=true }
    if(confirm) ConfirmDialog("Xóa khóa AI?","Xóa khóa OpenAI, Anthropic và Gemini đã lưu trên máy.","Xóa",true,
        onConfirm={
        confirm=false
        if(!CaptionJobs.running) scope.launch {
            message=try {
                withContext(Dispatchers.IO) {
                    (Tutor.entries.map { it.host }+GEMINI_HOST).distinct().forEach { AiVault(ctx,it).forget() }
                }
                "Đã xóa các khóa AI."
            } catch(_:Exception) { "Chưa xóa hết khóa." }
        }
    },onDismiss={ confirm=false },detail="Bạn cần nhập lại khóa để sử dụng dịch vụ.")
    if(message.isNotEmpty()) Text(message)
}
