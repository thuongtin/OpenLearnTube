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
    private val separators = Regex("""[,;/:.()\[\]!?…&"“”«»]|\s(?:hoặc|hay|or)\s""")

    /** Stands for an object slot such as "(ai)"; it matches up to [MAX_SLOT_WORDS] words, as "ai đó" does. */
    const val SLOT = "\uE000"
    private const val MAX_SLOT_WORDS = 4
    private const val MAX_REFERENCE_HOPS = 2

    /** "(nghĩa đen) & (nghĩa bóng)" and its spellings say a sense is both literal and figurative. */
    private val literalAndFigurative = Regex("""[(<]\s*(?:nghĩa\s+)?đen\s*\)?\s*&\s*\(?\s*(?:nghĩa\s+)?bóng\s*[)>]*""")
    private val nonWord = Regex("""[^\p{L}\p{N}]+""")
    /** Where a referenced headword ends; unlike [separators], "/" and "." may sit inside it, as in "C/N" or "e.g.". */
    private val headwordEnd = Regex("""[,;:()\[\]!?…&"“”«»]|\s(?:hoặc|hay|or)\s""")
    /** "Xem café", "Như beautician.", "(như) centre.": 6,000 bundled glosses only send the reader to another entry. */
    private val alias = Regex("""^[^\p{L}\p{N}(]*(?:\(\s*(?:như|xem)\s*\)|xem|giống như|cũng như|như)\s+""")
    private val otherSpelling = Regex("""^[^\p{L}\p{N}]*cách viết khác\s*:""")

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

    /** Object slots such as "(ai)" in "cho (ai) mượn": part of the meaning around them, not a meaning. */
    private val placeholders = setOf(
        "ai", "ai đó", "người", "người nào", "người khác", "một người", "cái gì", "vật gì", "việc gì", "một việc gì",
        "điều gì", "nơi nào", "cho ai", "với ai", "của ai", "một vấn đề",
    )

    /**
     * Whole inflection and spelling notes of the bundled EN-VI senses, as in "Dạng phân từ hiện tại và danh động từ
     * (gerund) của add". Thousands of words share each note, so it says nothing about what either word means.
     */
    private val referenceNotes = setOf(
        "động từ chia ở ngôi thứ ba số ít", "động từ chia ở ngôi thứ hai số ít", "số nhiều", "dạng số nhiều", "danh từ số nhiều",
        "dạng phân từ hiện tại và danh động từ", "danh động từ", "phân từ hiện tại", "quá khứ và phân từ quá khứ",
        "quá khứ và quá khứ phân từ", "dạng quá khứ và phân từ quá khứ", "dạng quá khứ đơn và phân từ quá khứ", "dạng quá khứ đơn",
        "dạng phân từ quá khứ", "dạng quá khứ phân từ", "quá khứ phân từ", "quá khứ", "động từ quá khứ", "thời quá khứ", "quá khứ cổ",
        "quá khứ ở ngôi thứ hai", "dạng trần thuật hiện tại đơn ở ngôi thứ ba số ít", "dạng trần thuật hiện tại đơn ở ngôi thứ hai số ít",
        "dạng trần thuật quá khứ đơn ở ngôi thứ hai số ít", "dạng ngôi thứ ba số ít hiện tại đơn trần thuật",
        "dạng hiện tại đơn số ít ngôi thứ ba", "ngôi thứ ba số ít thời hiện tại", "so sánh hơn", "so sánh nhất",
        "dạng viết tắt", "viết tắt", "từ viết tắt", "cách viết tắt", "từ tắt", "từ viết tắt từ chữ đầu với cách đọc từng chữ cái",
        "dạng thay thế", "dạng viết khác", "cách viết khác", "cách viết cổ xưa", "dạng viết phân biệt chữ hoa chữ thường",
        "đồng nghĩa", "từ đồng nghĩa", "lỗi thời", "dạng lỗi thời", "dạng không còn dùng", "dạng cổ", "dạng hiếm", "dạng nhấn mạnh",
        "dạng tỉnh lược", "dạng cắt từ", "từ sai chính tả", "lỗi chính tả", "viết theo cách phát âm", "danh từ",
        "dạng chính tả lỗi thời", "dạng chính tả tiêu chuẩn", "dạng chính tả tiêu chuẩn mỹ", "dạng chính tả mỹ",
        "dạng chính tả không tiêu chuẩn",
    )

    private fun only(group: String, labels: Set<String>) =
        group.split(',', ';').map { it.trim().trimEnd('.', '…', ' ') }.let { items -> items.any { it.isNotEmpty() } && items.all { it.isEmpty() || it in labels } }

    /** What follows a note that only points at another word, as "add." in "Số nhiều của add.", or null. */
    private fun afterReferenceNote(text: String): String? {
        otherSpelling.find(text)?.let { return text.substring(it.range.last + 1) }
        val at = text.indexOf(" của ")
        if (at < 0) return null
        val note = text.substring(0, at).replace(parenthesized, " ").split(nonWord).filter { it.isNotEmpty() }.joinToString(" ")
        return if (note in referenceNotes) text.substring(at + " của ".length) else null
    }

    private fun clean(gloss: String) = normalizeStudyText(gloss).replace(bracketed, " ")

    /**
     * Spellings of the word a reference note points at, in tiers, or none when the gloss is no such note. The first
     * tier is the whole headword with internal "/" and "." kept, with and without a final period, since "của jam."
     * may mean jam or jam. (James); [choices] reads every spelling in it. Only when the dictionary knows none of them
     * is the headword cut at its first punctuation, so "Số nhiều của C/N" reads c/n and never c. A dictionary alias
     * such as "(như) centre." or "Xem café" points at its word the same way.
     */
    fun references(gloss: String): List<List<String>> {
        val text = clean(gloss)
        // An alias lead may also open a real translation ("Xem được", "Như cha"), so its text still counts as meaning
        // in [fragments]; [choices] only adds the senses of a word the dictionary knows, which can only veto more.
        val tail = afterReferenceNote(text) ?: alias.find(text)?.let { text.substring(it.range.last + 1) } ?: return emptyList()
        fun named(name: String) = name.any { it.isLetterOrDigit() }
        val whole = collapseStudyWhitespace(tail.split(headwordEnd).first())
        val spelled = listOf(whole, whole.trimEnd('.', '…', ' ')).map(::collapseStudyWhitespace).filter(::named).distinct()
        val cut = listOf(collapseStudyWhitespace(whole.split(separators).first())).filter { named(it) && it !in spelled }
        return listOf(spelled, cut).filter { it.isNotEmpty() }
    }

    /** True when the gloss is only a reference note, with no translation after the word it points at. */
    fun pointsOnly(gloss: String): Boolean {
        val tail = afterReferenceNote(clean(gloss)) ?: return false
        val cut = headwordEnd.find(tail)?.range?.first ?: return true
        return tail.substring(cut).none { it.isLetterOrDigit() }
    }

    /** The short meanings inside one gloss, normalized, e.g. "Rộng, lớn, to." to rộng / lớn / to. */
    fun fragments(gloss: String): Set<String> =
        // Only the note is dropped: the word it points at and any translation after it still count.
        clean(gloss).let { text -> afterReferenceNote(text)?.let { "," + it } ?: text }
            .replace(literalAndFigurative, ",")
            .replace(parenthesized) {
                when {
                    // A dropped label still ends the meaning before it, as its parentheses did.
                    only(it.groupValues[1], usageLabels) -> ","
                    only(it.groupValues[1], placeholders) -> " $SLOT "
                    else -> it.value
                }
            }
            .split(separators)
            .map { part -> words(collapseStudyWhitespace(part)).dropWhile { it == SLOT }.dropLastWhile { it == SLOT }.joinToString(" ") }
            // A connector or a stray symbol left between labels is not a meaning.
            .filter { fragment -> fragment.any { it.isLetterOrDigit() } }.toSet()

    private fun words(text: String) = text.split(' ')

    /**
     * True when one meaning repeats the other whole word for word, as "xe" does inside "xe lửa". A [SLOT] stands
     * for a few words or none, so "làm (ai) buồn bã" repeats "làm ai đó buồn bã" and contains "làm buồn".
     */
    fun overlaps(a: String, b: String): Boolean = within(words(a), words(b)) || within(words(b), words(a))

    private fun within(pattern: List<String>, text: List<String>): Boolean =
        (0..text.size).any { matches(pattern, 0, text, it) }

    private fun matches(pattern: List<String>, i: Int, text: List<String>, j: Int): Boolean = when {
        i == pattern.size -> true
        pattern[i] == SLOT -> (0..MAX_SLOT_WORDS).any { j + it <= text.size && matches(pattern, i + 1, text, j + it) }
        j >= text.size -> false
        // A slot in the searched meaning may hold nothing, so "làm buồn" is inside "làm (ai) buồn bã".
        else -> pattern[i] == text[j] && matches(pattern, i + 1, text, j + 1) || text[j] == SLOT && matches(pattern, i, text, j + 1)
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
        val known = HashMap<String, List<String>?>()
        suspend fun glosses(word: String): List<String>? {
            if (word !in known) known[word] = senses(word)
            return known[word]
        }
        // Each referenced spelling the dictionary knows with its senses, from the first tier that has any; empty when it
        // knows none, null when it could not be read.
        suspend fun resolve(gloss: String): List<Pair<String, List<String>>>? {
            for (tier in references(gloss)) {
                val found = ArrayList<Pair<String, List<String>>>()
                for (name in tier) {
                    val senses = glosses(name) ?: return null
                    if (senses.isNotEmpty()) found += name to senses
                }
                if (found.isNotEmpty()) return found
            }
            return emptyList()
        }
        // Saved and bundled meanings of a card. A reference note such as "Số nhiều của child" brings in the senses of
        // the word it points at, at most MAX_REFERENCE_HOPS deep and never twice, so a cycle cannot loop.
        suspend fun expand(list: List<String>, seen: MutableSet<String>, hops: Int): Set<String>? {
            val out = HashSet<String>()
            for (gloss in list) {
                out += fragments(gloss)
                if (hops >= MAX_REFERENCE_HOPS || references(gloss).isEmpty()) continue
                for ((base, senses) in resolve(gloss) ?: return null) {
                    if (seen.add(base)) out += expand(senses, seen, hops + 1) ?: return null
                }
            }
            return out
        }
        suspend fun meanings(card: Card): Set<String>? {
            val bundled = glosses(key(card)) ?: return null
            return expand(listOf(card.gloss) + bundled, mutableSetOf(key(card)), 0)
        }
        // A saved note that only points at a word the dictionary cannot translate gives nothing to compare: fill-in.
        // A note followed by its own translation, as "Viết tắt của Electronic Magazine (Tạp chí điện tử)", still can.
        if (pointsOnly(target.gloss) && resolve(target.gloss).isNullOrEmpty()) return emptyList()
        val targetMeanings = meanings(target) ?: return emptyList()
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
                // The quiz lays them out per question with [QuizOrder].
                return listOf(partner.first.gloss, candidate.gloss, target.gloss)
            }
            vetted += candidate to label
        }
        return emptyList()
    }
}
