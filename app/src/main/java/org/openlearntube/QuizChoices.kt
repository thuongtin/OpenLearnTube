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
    private val parenthesized = Regex("""\(([^()]*)\)""")
    private val separators = Regex("""[,;/:.()\[\]!?…]|\s(?:hoặc|hay|or)\s""")

    /**
     * Register, region, grammar and subject labels of the bundled EN-VI senses, such as "(từ Mỹ, nghĩa Mỹ)".
     * They describe a sense instead of translating it, so two words that share only a label are not synonyms.
     * Qualifiers such as "(xe lửa, xe điện)" are not listed and still count as meanings.
     */
    private val usageLabels = setOf(
        "gerund", "thuộc", "cũng", "như", "thường", "xem", "nói chung", "số nhiều", "số ít",
        "ngoại động từ", "nội động từ", "viết tắt", "thành ngữ tính",
        "từ mỹ", "nghĩa mỹ", "mỹ", "anh", "từ lóng", "nghĩa bóng", "nghĩa đen", "thông tục", "không trang trọng",
        "văn", "văn học", "thơ ca", "đùa cợt", "từ cổ", "nghĩa cổ", "cổ xưa", "từ hiếm", "nghĩa hiếm", "hiếm", "không còn dùng",
        "quân sự", "tôn giáo", "pháp lý", "hàng hải", "chính trị", "thể thao", "thể dục", "kỹ thuật", "kinh tế", "âm nhạc",
        "y học", "hoá học", "hóa học", "vật lý", "toán học", "sinh vật học", "thực vật học", "động vật học",
        "thiên văn học", "sử học", "giải phẫu học", "ngôn ngữ học", "triết học",
    )

    private fun isUsageLabel(group: String) =
        group.split(',', ';').map { it.trim().trimEnd('.', '…', ' ') }.let { items -> items.any { it.isNotEmpty() } && items.all { it.isEmpty() || it in usageLabels } }

    /** The short meanings inside one gloss, normalized, e.g. "Rộng, lớn, to." to rộng / lớn / to. */
    fun fragments(gloss: String): Set<String> =
        normalizeStudyText(gloss).replace(bracketed, " ")
            // A dropped label still ends the meaning before it, as its parentheses did.
            .replace(parenthesized) { if (isUsageLabel(it.groupValues[1])) "," else it.value }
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
        val candidates = all.asSequence()
            .filter { key(it) != key(target) }
            .sortedBy { it.id }.distinctBy { key(it) }.toList()
            .shuffled(kotlin.random.Random(target.id)).take(MAX_CANDIDATES)
        // Every vetted candidate stays available, so an early clash never hides a later valid pair.
        val vetted = mutableListOf<Pair<Card, Set<String>>>()
        for (candidate in candidates) {
            val label = fragments(candidate.gloss)
            if (label.isEmpty() || conflict(label, targetMeanings)) continue
            // A repeated meaning can pair only where its first copy already could, so skip its lookup.
            if (vetted.any { it.second == label }) continue
            val other = meanings(candidate) ?: continue
            // Saved or bundled, no meaning of the target may also be a meaning of the distractor.
            if (conflict(targetMeanings, other)) continue
            val partner = vetted.firstOrNull { !conflict(label, it.second) }
            if (partner != null) {
                return listOf(partner.first.gloss, candidate.gloss, target.gloss).shuffled(kotlin.random.Random(target.id))
            }
            vetted += candidate to label
        }
        return emptyList()
    }
}
