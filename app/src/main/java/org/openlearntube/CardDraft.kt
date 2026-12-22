package org.openlearntube

import org.json.JSONObject

internal const val CARD_REQUEST="Return only a JSON object with three nonempty string fields: meaning (Vietnamese meaning in context), example (new English example), note (Vietnamese usage tip)."

internal fun cardSchema()=objectSchema("meaning" to stringSchema(),"example" to stringSchema(),"note" to stringSchema())

internal data class CardDraft(val meaning:String,val example:String,val note:String,val sense:Entry?=null) {
    fun details()=listOf("Ví dụ: $example",note).filter(String::isNotBlank).joinToString("\n")
}

internal fun offlineDraft(entry:Entry,line:String)=CardDraft(entry.gloss,line,
    listOf(entry.pos,entry.ipa,entry.note,entry.source).filter(String::isNotBlank).joinToString(" · "),entry)

internal fun parseDraft(raw:String):CardDraft {
    val obj=JSONObject(raw.trim().removePrefix("```json").removeSuffix("```").trim())
    fun field(key:String):String {
        val value=obj.get(key)
        require(value is String && value.isNotBlank() && value.length<=1200)
        return value.trim()
    }
    return CardDraft(field("meaning"),field("example"),field("note"))
}
