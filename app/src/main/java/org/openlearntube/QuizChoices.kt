package org.openlearntube

/**
 * Meaning-choice questions built only from the learner's own saved glosses.
 *
 * A distractor is offered only when the bundled dictionary gives no hint that it could also be a
 * meaning of the target word, in either direction. Every doubt (a failed lookup, a shared word in a
 * meaning, a gloss that is blank) falls back to fill-in, so a question never has two right answers.
 * Nothing is generated: every label is a gloss the learner saved, shown verbatim.
 */
internal object QuizChoices {
    /** Candidates looked up per question; enough for a large notebook without a long wait. */
    const val MAX_CANDIDATES = 40

    private val bracketed = Regex("""\[[^\]]*]""")
    private val separators = Regex("""[,;/:.()\[\]!?…]|\s(?:hoặc|hay|or)\s""")

    /** The short meanings inside one gloss, normalized, e.g. "Rộng, lớn, to." to rộng / lớn / to. */
    fun fragments(gloss: String): Set<String> =
        normalizeStudyText(gloss).replace(bracketed, " ")
            .split(separators).map { collapseStudyWhitespace(it) }.filter { it.isNotEmpty() }.toSet()

    private fun words(text: String) = text.split(' ')

    /** True when one meaning repeats the other whole word for word, as "xe" does inside "xe lửa". */
    fun overlaps(a: String, b: String): Boolean {
        val (short, long) = if (words(a).size <= words(b).size) words(a) to words(b) else words(b) to words(a)
        return (0..long.size - short.size).any { long.subList(it, it + short.size) == short }
    }

    fun conflict(a: Set<String>, b: Set<String>): Boolean = a.any { x -> b.any { y -> overlaps(x, y) } }

    private fun key(card: Card) = normalizeStudyText(card.word())

    /**
     * The target gloss and two distractors in a stable order, or an empty list for fill-in only.
     * [senses] returns every bundled gloss of a word, or null when the dictionary could not be read.
     */
    suspend fun choices(target: Card, all: List<Card>, senses: suspend (String) -> List<String>?): List<String> {
        val own = fragments(target.gloss)
        if (own.isEmpty()) return emptyList()
        val known = HashMap<String, Set<String>?>()
        suspend fun meanings(card: Card): Set<String>? {
            val word = key(card)
            if (word !in known) known[word] = senses(word)?.flatMapTo(HashSet()) { fragments(it) }
            return known[word]
        }
        val targetMeanings = (meanings(target) ?: return emptyList()) + own
        val picked = mutableListOf<Pair<Card, Set<String>>>()
        val candidates = all.asSequence()
            .filter { key(it) != key(target) }
            .sortedBy { it.id }.distinctBy { key(it) }.toList()
            .shuffled(kotlin.random.Random(target.id)).take(MAX_CANDIDATES)
        for (candidate in candidates) {
            val label = fragments(candidate.gloss)
            if (label.isEmpty() || conflict(label, targetMeanings)) continue
            if (picked.any { conflict(label, it.second) }) continue
            val other = meanings(candidate) ?: continue
            if (conflict(own, other + label)) continue
            picked += candidate to label
            if (picked.size == 2) break
        }
        if (picked.size != 2) return emptyList()
        return (picked.map { it.first.gloss } + target.gloss).shuffled(kotlin.random.Random(target.id))
    }
}
