package org.openlearntube

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import org.json.JSONObject

internal const val QUIZ_REQUEST="Write one multiple choice question that checks the meaning or use of the term. Return only a JSON object: question (Vietnamese, with any example sentence in English), options (exactly four different strings), answer (0-based index of the correct option), explanation (Vietnamese)."

internal data class AiQuestion(val question:String,val options:List<String>,val answer:Int,val explanation:String)

internal fun questionSchema()=objectSchema("question" to stringSchema(),
    "options" to JSONObject().put("type","array").put("items",stringSchema()),
    "answer" to JSONObject().put("type","integer"),"explanation" to stringSchema())

internal fun parseQuestion(raw:String):AiQuestion {
    val obj=JSONObject(raw.trim().removePrefix("```json").removeSuffix("```").trim())
    fun text(value:Any):String {
        require(value is String && value.isNotBlank() && value.length<=1200)
        return value.trim()
    }
    val array=obj.getJSONArray("options")
    require(array.length()==4)
    val options=List(4) { text(array.get(it)) }
    require(options.toSet().size==4)
    val answer=obj.get("answer")
    require(answer is Int && answer in options.indices)
    return AiQuestion(text(obj.get("question")),options,answer,text(obj.get("explanation")))
}

// Practice only: the answer is not written to the notebook or the review schedule.
@Composable internal fun AiQuestionView(question:AiQuestion,picked:Int?,pick:(Int)->Unit) {
    Text(question.question)
    question.options.forEachIndexed { index,option ->
        val mark=when {
            picked==null -> ""
            index==question.answer -> " (đáp án đúng)"
            index==picked -> " (bạn chọn, chưa đúng)"
            else -> ""
        }
        StudyButton(option+mark,enabled=picked==null) { pick(index) }
    }
    if(picked!=null) {
        Text(if(picked==question.answer) "Đúng!" else "Chưa đúng.")
        Text(question.explanation)
    }
}
