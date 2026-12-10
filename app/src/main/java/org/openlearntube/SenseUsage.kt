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
// "[out]" in "to wring [out] water" and "(to)" in "for (to) somebody" may be left out of the sentence.
private val optional=Regex("""\[[^\]]*]|\([^)]*\)""")
// Forms of "be" (and "get") that make the participle after them passive: "to be beset with cares".
private val passiveMarkers=setOf("be","is","are","am","was","were","been","being","get","gets","got","gotten","getting")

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
        // An optional word is read as left out: "to wring [out] water" wrings water.
        val words=wordPattern.findAll(optional.replace(example.lowercase(Locale.ROOT)," ")).map { it.value }.toList()
        val at=words.indexOfFirst { it in spellings }
        if(at<0 || passive(words,at)) null else complementOf(words.getOrNull(at+1))
    }
    return if(found.size<USAGE_EXAMPLES) emptySet() else found.toSet()
}

/**
 * True when the verb at [at] is a passive participle, as in "to be beset with foes": what follows
 * it says nothing about the object the active verb takes. "is providing for" is not passive.
 */
private fun passive(words:List<String>,at:Int):Boolean {
    if(words[at].endsWith("ing")) return false
    val before=words.getOrNull(at-1) ?: return false
    // One adverb may stand between: "to be much beset", "was badly wrung".
    return before in passiveMarkers ||
        ((before.endsWith("ly") || before in passiveAdverbs) && words.getOrNull(at-2) in passiveMarkers)
}
private val passiveAdverbs=setOf("much","so","too","very","often","always","never","also","not","still","already","well")

/**
 * The complement the word at [index] in [words] is seen with, only when it is clearly a direct
 * object: an article, a determiner or an object pronoun ("provides a system", "gave them").
 * Anything else, including "that", which may be a determiner or open a clause, says nothing.
 */
internal fun complementAt(words:List<String>,index:Int):Complement? {
    fun word(at:Int)=words.getOrNull(at)?.lowercase(Locale.ROOT)?.replace('’','\'')?.trim { !it.isLetter() && it!='\'' }
    val next=word(index+1) ?: return null
    if(next=="that" || next !in objectStarts) return null
    // "every afternoon", "this morning", "the next day" say when, not what: "I rest every afternoon".
    if(word(index+2) in timeWords || word(index+3) in timeWords) return null
    return Complement.OBJECT
}

private val objectStarts=setOf("a","an","the","this","these","those","my","your","his","her","its","our","their",
    "some","any","every","each","many","several","another","me","him","them","us")
// Nouns that make a phrase opened by a determiner a time adjunct rather than an object.
internal val timeWords=setOf("day","days","night","nights","morning","mornings","afternoon","afternoons","evening","evenings",
    "week","weeks","weekend","weekends","month","months","year","years","hour","hours","minute","minutes","moment",
    "time","times","while","season","seasons","summer","summers","winter","winters","spring","autumn","decade","decades",
    "century","monday","tuesday","wednesday","thursday","friday","saturday","sunday","today","tonight")

/**
 * True when [next] is a direct object and every example of this verb meaning shows it without one,
 * as "Chuẩn bị đầy đủ, dự phòng" for "provide for", "provide against". Such a meaning is listed
 * after the others; it is never removed.
 */
internal fun Entry.unfitFor(next:Complement?)=
    next==Complement.OBJECT && pos=="verb" && usage.isNotEmpty() && Complement.OBJECT !in usage
