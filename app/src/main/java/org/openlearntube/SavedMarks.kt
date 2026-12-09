package org.openlearntube

/**
 * The words of [sentence], by their index among its [tokens], that are already in the notebook.
 *
 * A card saved from this very line marks its own span, even one that does not start or end on a
 * word. Every saved word or phrase is also marked wherever it occurs again, in any lesson, spelled
 * the same up to case, apostrophe style and subtitle line breaks.
 */
internal fun savedWordIndices(sentence:String,cards:List<Card>):Set<Int> {
    if(cards.isEmpty()) return emptySet()
    val words=tokens.findAll(sentence).toList()
    if(words.isEmpty()) return emptySet()
    val spelled=words.map { normalizeStudyText(it.value) }
    val marked=sortedSetOf<Int>()
    for(card in cards) {
        if(card.sentence==sentence && card.lo>=0 && card.hi<=sentence.length && card.lo<card.hi) {
            val span=card.lo until card.hi
            words.forEachIndexed { i,w -> if(w.range.first<=span.last && span.first<=w.range.last) marked.add(i) }
        }
        val term=card.term() ?: continue
        val n=term.size
        for(i in 0..spelled.size-n) if((0 until n).all { spelled[i+it]==term[it] }) for(j in i until i+n) marked.add(j)
    }
    return marked
}

/** The saved word or phrase as normalized words, or null for a span with no word in it. */
private fun Card.term():List<String>? {
    if(lo<0 || hi>sentence.length || lo>=hi) return null
    return tokens.findAll(sentence.substring(lo,hi)).map { normalizeStudyText(it.value) }.toList().ifEmpty { null }
}
