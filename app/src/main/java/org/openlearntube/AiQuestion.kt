package org.openlearntube

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.openlearntube.ui.Dimens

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
        if(picked==null) StudyButton(option) { pick(index) }
        else AnsweredOption(option,correct=index==question.answer,chosen=index==picked)
    }
    if(picked!=null) {
        Text(if(picked==question.answer) "Đúng!" else "Chưa đúng.")
        Text(question.explanation)
    }
}

/** An option after the pick: not a button any more, and told apart by icon and words, not colour alone. */
@Composable private fun AnsweredOption(option:String,correct:Boolean,chosen:Boolean) {
    val scheme=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(14.dp)
    val mark=when {
        correct && chosen -> " (bạn chọn, đúng)"
        correct -> " (đáp án đúng)"
        chosen -> " (bạn chọn, chưa đúng)"
        else -> ""
    }
    val edge=when { correct -> BorderStroke(2.dp,scheme.primary); chosen -> BorderStroke(2.dp,scheme.error)
        else -> BorderStroke(1.dp,scheme.outlineVariant) }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants=true) { selected=chosen }
            .heightIn(min=Dimens.touch).clip(shape).border(edge,shape)
            .background(if(correct) scheme.primaryContainer.copy(alpha=.35f) else scheme.surface)
            .padding(horizontal=16.dp,vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp),
    ) {
        // Keeps every label aligned, marked or not.
        Box(Modifier.size(24.dp),contentAlignment=Alignment.Center) {
            if(correct) TextIcon(Icons.Outlined.Check,24.dp,tint=scheme.primary)
            else if(chosen) TextIcon(Icons.Outlined.Close,24.dp,tint=scheme.error)
        }
        Text(option+mark,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge,
            fontWeight=if(correct || chosen) FontWeight.Bold else null)
    }
}
