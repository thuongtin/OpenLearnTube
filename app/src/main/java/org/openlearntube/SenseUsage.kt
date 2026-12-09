package org.openlearntube

import java.util.Locale

/**
 * What a verb takes straight after it: a direct object ([word] null), or a word such as "for",
 * "against" or "that" that opens a phrase or clause. The lexicon's examples show it per meaning:
 * "to provide for entertainment" and "to provide against an attack" mark a meaning that does not
 * take an object, which "Grammar provides a system of rules" does.
 */
data class Complement(val word:String?) {
    companion object { val OBJECT=Complement(null) }
}

// Words that open a phrase after a verb rather than being its object ("run away", "look after").
private val particles=setOf("in","on","at","of","for","with","by","from","about","into","onto","over","under","through",
    "between","after","before","without","during","against","among","around","like","than","via","per","within","across",
    "to","up","out","off","down","away","back","upon","along","that")
// Words after which nothing about the verb's object can be read.
private val unrelated=setOf("and","or","but","not","nor","so","then")
private val wordPattern=Regex("""[\p{L}']+""")

/** The complement that [next], the word after a verb in an example, opens; null when it says nothing. */
internal fun complementOf(next:String?):Complement? {
    val word=next?.lowercase(Locale.ROOT)?.replace('’','\'') ?: return null
    return when(word) {
        in particles -> Complement(word)
        in unrelated -> null
        else -> Complement.OBJECT
    }
}

// Spellings of [headword] an example may use: "provide", "provides", "provided", "providing".
private fun inflections(headword:String):Set<String> {
    val h=headword.lowercase(Locale.ROOT)
    return buildSet {
        addAll(listOf(h,h+"s",h+"es",h+"ed",h+"d",h+"ing"))
        if(h.endsWith("e")) add(h.dropLast(1)+"ing")
        if(h.endsWith("y")) { add(h.dropLast(1)+"ies"); add(h.dropLast(1)+"ied") }
    }
}

/** Fewer examples than this say too little about a meaning to move it. */
internal const val USAGE_EXAMPLES=2

/**
 * The complements [headword] takes in [examples]; empty when fewer than [USAGE_EXAMPLES] of them
 * show the word followed by something telling. "choose for yourself" alone does not make
 * "Chọn" a meaning without an object.
 */
internal fun usageOf(headword:String,examples:List<String>):Set<Complement> {
    val spellings=inflections(headword)
    val found=examples.mapNotNull { example ->
        val words=wordPattern.findAll(example.lowercase(Locale.ROOT)).map { it.value }.toList()
        val at=words.indexOfFirst { it in spellings }
        if(at<0) null else complementOf(words.getOrNull(at+1))
    }
    return if(found.size<USAGE_EXAMPLES) emptySet() else found.toSet()
}

/**
 * The complement the word at [index] in [words] is seen with, only when it is clearly a direct
 * object: an article, a determiner or an object pronoun ("provides a system", "gave them").
 * Anything else, including "that", which may be a determiner or open a clause, says nothing.
 */
internal fun complementAt(words:List<String>,index:Int):Complement? {
    val next=words.getOrNull(index+1)?.lowercase(Locale.ROOT)?.replace('’','\'') ?: return null
    return if(next!="that" && (next in objectStarts)) Complement.OBJECT else null
}

private val objectStarts=setOf("a","an","the","this","these","those","my","your","his","her","its","our","their",
    "some","any","every","each","many","several","another","me","him","them","us")

/**
 * True when [next] is a direct object and every example of this verb meaning shows it without one,
 * as "Chuẩn bị đầy đủ, dự phòng" for "provide for", "provide against". Such a meaning is listed
 * after the others; it is never removed.
 */
internal fun Entry.unfitFor(next:Complement?)=
    next==Complement.OBJECT && pos=="verb" && usage.isNotEmpty() && Complement.OBJECT !in usage
