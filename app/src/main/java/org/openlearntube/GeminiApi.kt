package org.openlearntube

import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

// Every Gemini model ID and the API revision live here so they can be changed in one place.
internal object GeminiModels {
    const val FAST="gemini-3.5-flash-lite"
    const val BETTER="gemini-helium"
    const val TRANSCRIBE="gemini-transcribe-1"
    const val SPEECH="gemini-3.8-flash-lite-tts"
    const val LIVE="gemini-live-1"
}
internal const val GEMINI_HOST="generativelanguage.googleapis.com"
internal const val GEMINI_API_REVISION="2026-05-20"
internal const val GEMINI_DATA_USE="Với khóa miễn phí, Google dùng dữ liệu bạn gửi để cải thiện sản phẩm. Với khóa trả phí thì không."

/**
 * A stateless Interactions API request. Roles are "user" or "assistant"; the whole history is
 * sent each time and `store=false` keeps Google from retaining the interaction.
 * [thoughts] holds, per assistant message in order, the thought steps returned with it (a JSON array
 * or ""). Stateless mode requires resending them unchanged, also after switching models.
 */
internal fun interactionRequest(model:String,messages:List<Pair<String,String>>,schema:JSONObject?=null,
    thoughts:List<String> = emptyList()):JSONObject {
    require(validModelId(model))
    val input=JSONArray()
    var answered=0
    for((role,text) in messages) {
        if(role=="assistant") thoughts.getOrNull(answered++)?.takeIf { it.isNotEmpty() }?.let {
            val steps=JSONArray(it)
            for(i in 0 until steps.length()) input.put(steps.getJSONObject(i))
        }
        input.put(JSONObject()
            .put("type",if(role=="assistant") "model_output" else "user_input")
            .put("content",JSONArray().put(JSONObject().put("type","text").put("text",text))))
    }
    val body=JSONObject().put("model",model).put("store",false).put("input",input)
        .put("generation_config",JSONObject().put("max_output_tokens",4000))
    if(schema!=null) body.put("response_format",
        JSONObject().put("type","text").put("mime_type","application/json").put("schema",schema))
    return body
}

/** The model's text. A blocked, failed or cut-off interaction is never shown as an answer. */
internal fun interactionText(body:JSONObject):String {
    if(body.getString("status")!="completed") throw AiIncomplete()
    val steps=body.getJSONArray("steps")
    val text=buildString {
        for(i in 0 until steps.length()) {
            val step=steps.getJSONObject(i)
            if(step.getString("type")!="model_output") continue
            val content=step.getJSONArray("content")
            for(j in 0 until content.length()) {
                val part=content.getJSONObject(j)
                if(part.getString("type")=="text") append(part.getString("text"))
            }
        }
    }
    if(text.isBlank()) throw AiIncomplete()
    return text
}

/** The response's thought steps as a JSON array, or "" when there are none. */
internal fun interactionThoughts(body:JSONObject):String {
    val steps=body.getJSONArray("steps")
    val thoughts=JSONArray()
    for(i in 0 until steps.length()) {
        val step=steps.getJSONObject(i)
        if(step.getString("type")=="thought") thoughts.put(step)
    }
    return if(thoughts.length()==0) "" else thoughts.toString()
}

internal fun objectSchema(vararg fields:Pair<String,JSONObject>)=JSONObject().put("type","object")
    .put("properties",JSONObject().apply { for((name,type) in fields) put(name,type) })
    .put("required",JSONArray(fields.map { it.first }))

internal fun stringSchema()=JSONObject().put("type","string")

internal class AiHttpError(val code:Int):IOException("HTTP $code")
internal class AiIncomplete:IOException("Incomplete interaction")

// Messages name the likely fix and never include the key, the request or the response body.
internal fun aiFailureMessage(e:Exception)=when(e) {
    is AiHttpError -> when(e.code) {
        400,401,403 -> "Yêu cầu bị từ chối. Kiểm tra khóa API và model."
        404 -> "Không tìm thấy model này. Kiểm tra Model ID."
        429 -> "Đã hết hạn mức hoặc gọi quá nhanh. Thử lại sau."
        in 500..599 -> "Dịch vụ AI đang lỗi. Thử lại sau."
        else -> "Không hoàn tất (mã ${e.code})."
    }
    is LiveRefused -> "Gemini không mở phiên nói. Kiểm tra khóa API và hạn mức."
    is AiIncomplete -> "AI không trả lời trọn vẹn, có thể nội dung bị chặn."
    is org.json.JSONException,is IllegalArgumentException -> "Câu trả lời hoặc yêu cầu không đúng định dạng."
    is IOException -> "Không kết nối được hoặc quá thời gian. Kiểm tra mạng."
    else -> "Không hoàn tất. Kiểm tra khóa, model và kết nối."
}
