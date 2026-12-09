package org.openlearntube

import java.util.Locale

/**
 * How a looked-up spelling relates to the headword whose meanings it borrows. [pos] limits the
 * headword's senses that fit the spelling: "went" takes the verb "go", not the noun.
 */
internal enum class FormKind(val pos:Set<String>?,private val label:String) {
    PLURAL(setOf("noun"),"số nhiều của"),
    // The bundled lexicon lists "rules" only as a verb form, although it is also the plural.
    THIRD(setOf("verb","noun"),"dạng chia của"),
    GERUND(setOf("verb"),"dạng chia của"),
    PAST(setOf("verb"),"dạng chia của"),
    COMPARE(setOf("adj","adv"),"dạng so sánh của"),
    VARIANT(null,"cách viết khác của"),
    SEE(null,"xem");
    fun describe(base:String)="$label $base"
}

/**
 * [unlike] marks a headword entry that belongs to a homograph with another paradigm: "lain" is the
 * reclining "lie", so an entry of "lie" with a gloss about lying to someone is not borrowed.
 * [only] keeps the meanings of one sense when the headword files them all in one entry: "born" is
 * the giving birth of "bear", while carrying and enduring take "borne".
 */
internal data class FormOf(val base:String,val kind:FormKind,val unlike:Regex?=null,val only:Regex?=null)

// Lower-cased gloss prefixes the bundled lexicon uses for "<form> của <headword>".
private val pointerKinds:Map<String,FormKind> = buildMap {
    put("số nhiều",FormKind.PLURAL)
    for(p in listOf("động từ chia ở ngôi thứ ba số ít","dạng trần thuật hiện tại đơn ở ngôi thứ ba số ít","động từ chia ở ngôi thứ hai số ít"))
        put(p,FormKind.THIRD)
    for(p in listOf("dạng phân từ hiện tại và danh động từ (gerund)","phân từ hiện tại")) put(p,FormKind.GERUND)
    for(p in listOf("quá khứ và phân từ quá khứ","dạng quá khứ đơn và phân từ quá khứ","dạng phân từ quá khứ","dạng quá khứ đơn",
        "động từ quá khứ","quá khứ","quá khứ phân từ","phân từ quá khứ","quá khứ và quá khứ phân từ",
        "thì quá khứ và động tính từ quá khứ","động từ quá khứ và quá khứ hoàn thành")) put(p,FormKind.PAST)
    for(p in listOf("so sánh hơn","so sánh nhất")) put(p,FormKind.COMPARE)
    // "Đồng nghĩa của tabby." under "tabby cat" means the cat alone, not the moth, the cloth or the
    // gossip, so a synonym line stays a meaning of its own rather than borrowing all of "tabby".
    for(p in listOf("dạng viết khác","cách viết khác","dạng thay thế","dạng chính tả tiêu chuẩn mỹ","dạng viết tắt",
        "viết tắt","dạng cổ","dạng lỗi thời","lỗi thời","dạng không còn dùng","dạng chính tả lỗi thời","từ sai chính tả",
        "cách viết cổ xưa","dạng hiếm","dạng nhấn mạnh","dạng viết phân biệt chữ hoa – chữ thường")) put(p,FormKind.VARIANT)
}
// Leading labels such as "(không tiêu chuẩn)" come before the pointer itself.
private val pointerShape=Regex("""^(?:\([^()]*\)\s*)*(.+?)\s+của\s+(.+?)[.\s]*$""")
private val seeShape=Regex("""^(?:\([^()]*\)\s*)*[Xx]em\s+(\S+?)[.\s]*$""")

/** The headword a pointer gloss such as "Số nhiều của child" names, or null for a real meaning. */
internal fun formOf(gloss:String):FormOf? {
    val text=gloss.trim()
    seeShape.matchEntire(text)?.let { return FormOf(it.groupValues[1],FormKind.SEE) }
    val m=pointerShape.matchEntire(text) ?: return null
    val kind=pointerKinds[m.groupValues[1].lowercase(Locale.ROOT)] ?: return null
    // "Dạng viết khác của colour (“màu sắc”)" names the headword before its gloss.
    val target=m.groupValues[2]
    val open=target.indexOf(" (")
    // "Viết tắt của Frequently (“thường xuyên”) + Asked ..." spells out a whole phrase one word at
    // a time; the first word is not its headword, so the line stays a meaning of its own. Only an
    // abbreviation or synonym does that: "Quá khứ của do (nghĩa là “làm”)Biến thể ..." still
    // points to "do", with the lexicon's category name run on after it.
    if(kind==FormKind.VARIANT && open>=0 && outsideParentheses(target.substring(open)).isNotBlank()) return null
    val base=(if(open>=0) target.substring(0,open) else target).trim()
    return if(base.isBlank()) null else FormOf(base,kind)
}

/** The text of [s] outside its balanced parentheses, so "(“(thuộc về) kinh tế”)" leaves nothing. */
private fun outsideParentheses(s:String):String {
    var depth=0
    return buildString {
        for(c in s) when {
            c=='(' -> depth++
            c==')' -> depth=maxOf(0,depth-1)
            depth==0 && c!='.' -> append(c)
        }
    }
}

// Common irregular forms, for spellings the bundled lexicon has no pointer for.
private val irregular:Map<String,FormOf> = buildMap {
    val verbs=listOf(
        "be" to "was were been am is are being", "have" to "has had", "do" to "does did done", "go" to "goes went gone",
        "get" to "got gotten", "make" to "made", "say" to "said", "see" to "saw seen", "take" to "took taken",
        "come" to "came", "know" to "knew known", "give" to "gave given", "find" to "found", "think" to "thought",
        "tell" to "told", "become" to "became", "leave" to "left", "feel" to "felt", "bring" to "brought",
        "begin" to "began begun", "keep" to "kept", "hold" to "held", "write" to "wrote written", "stand" to "stood",
        "hear" to "heard", "mean" to "meant", "meet" to "met", "run" to "ran", "pay" to "paid", "sit" to "sat",
        "speak" to "spoke spoken", "grow" to "grew grown", "lose" to "lost", "fall" to "fell fallen",
        "send" to "sent", "build" to "built", "understand" to "understood", "draw" to "drew drawn",
        "break" to "broke broken", "spend" to "spent", "rise" to "rose risen", "drive" to "drove driven",
        "buy" to "bought", "wear" to "wore worn", "choose" to "chose chosen", "seek" to "sought",
        "throw" to "threw thrown", "catch" to "caught", "deal" to "dealt", "win" to "won",
        "forget" to "forgot forgotten", "sell" to "sold", "fight" to "fought", "teach" to "taught",
        "eat" to "ate eaten", "sing" to "sang sung", "drink" to "drank drunk", "fly" to "flew flown",
        "sleep" to "slept", "ride" to "rode ridden", "shake" to "shook shaken", "steal" to "stole stolen",
        "hide" to "hid hidden", "forgive" to "forgave forgiven", "freeze" to "froze frozen", "wake" to "woke woken",
        "lay" to "laid", "feed" to "fed", "hang" to "hung", "shoot" to "shot",
        "light" to "lit", "slide" to "slid", "stick" to "stuck", "strike" to "struck", "swing" to "swung",
        "tear" to "tore torn", "bear" to "bore borne born", "bite" to "bit bitten", "blow" to "blew blown",
        "dig" to "dug", "swim" to "swam swum", "ring" to "rang rung", "sink" to "sank sunk", "spin" to "spun",
        "dream" to "dreamt", "learn" to "learnt", "spell" to "spelt", "burn" to "burnt", "lend" to "lent",
        "bend" to "bent", "flee" to "fled", "bleed" to "bled", "breed" to "bred", "weep" to "wept",
        "sweep" to "swept", "creep" to "crept", "kneel" to "knelt", "mislead" to "misled", "overcome" to "overcame",
        "undertake" to "undertook undertaken", "withdraw" to "withdrew withdrawn", "arise" to "arose arisen",
    )
    // "lay" and "lain" belong to "lie" (recline); the deceiving "lie" has the regular "lied". The
    // lexicon's own pointer "Quá khứ ... của lie" under "lied" names both, so "lied" is listed too.
    val deceive=Regex("dối|láo")
    for(f in listOf("lay","lain")) put(f,FormOf("lie",FormKind.PAST,deceive))
    put("lied",FormOf("lie",FormKind.PAST,Regex("Nằm")))
    // "led" is the guiding "lead", not the verb for coating with the metal ("Buộc chì; đổ chì").
    put("led",FormOf("lead",FormKind.PAST,Regex("chì")))
    put("born",FormOf("bear",FormKind.PAST,only=Regex("^Sinh")))
    // "rang" and "rung" are the sounding "ring"; putting on a ring or circling has the regular "ringed".
    val encircle=Regex("nhẫn|Đánh đai|Lượn vòng")
    for(f in listOf("rang","rung")) put(f,FormOf("ring",FormKind.PAST,encircle))
    for((base,forms) in verbs) for(f in forms.split(' ')) putIfAbsent(f,FormOf(base,FormKind.PAST))
    // Common verb forms whose spelling has a rare meaning of its own in the lexicon, such as
    // "comes" (an anatomy term) or "drinks" (an adjective). Spelling rules alone leave these as
    // words in their own right, as they must for "physics", so the verb is listed here.
    for(f in listOf("bears","comes","drinks","strikes","archives","grits","hoots"))
        putIfAbsent(f,FormOf(f.dropLast(1),FormKind.THIRD))
    for((form,base) in listOf("children" to "child","men" to "man","women" to "woman","feet" to "foot","teeth" to "tooth",
        "mice" to "mouse","geese" to "goose","lives" to "life","wives" to "wife","knives" to "knife","leaves" to "leaf",
        "halves" to "half","shelves" to "shelf","wolves" to "wolf","thieves" to "thief","analyses" to "analysis",
        "crises" to "crisis","phenomena" to "phenomenon","criteria" to "criterion"))
        put(form,FormOf(base,FormKind.PLURAL))
    for((form,base) in listOf("better" to "good","best" to "good","worse" to "bad","worst" to "bad","further" to "far","farther" to "far"))
        put(form,FormOf(base,FormKind.COMPARE))
}

/** A curated irregular form, which the lookup offers even when the spelling has meanings of its own. */
internal fun irregularForm(word:String):FormOf? = irregular[word.lowercase(Locale.ROOT)]

private const val VOWELS="aeiou"
private fun consonant(c:Char)=c in 'a'..'z' && c !in VOWELS
// "hop" + e: a short consonant-vowel-consonant ending often drops a silent e before -ed or -ing.
private fun shortEnding(stem:String)=stem.length>=3 && consonant(stem[stem.length-3]) &&
    stem[stem.length-2] in VOWELS && consonant(stem.last()) && stem.last() !in "wxy"
private fun doubled(stem:String)=stem.length>=3 && stem.last()==stem[stem.length-2] && consonant(stem.last())
private fun sibilant(stem:String)=stem.endsWith("s") || stem.endsWith("x") || stem.endsWith("z") ||
    stem.endsWith("ch") || stem.endsWith("sh") || stem.endsWith("o")
// A one-syllable consonant-vowel-consonant stem would have doubled its last letter, so an
// undoubled one most likely lost an e (hoped -> hope); a longer stem keeps its spelling (visited).
private fun syllables(stem:String)=Regex("[aeiouy]+").findAll(stem).count()

/**
 * Candidate headwords for a regularly inflected spelling, most likely first. They are guesses:
 * the caller keeps only those the dictionary knows with a part of speech the form allows.
 */
internal fun ruleForms(word:String):List<FormOf> {
    val w=word.lowercase(Locale.ROOT)
    if(w.length<4 || !w.all { it in 'a'..'z' }) return emptyList()
    val out=LinkedHashSet<FormOf>()
    fun add(base:String,kind:FormKind) { if(base.length>=2 && base!=w) out+=FormOf(base,kind) }
    fun stems(stem:String,kind:FormKind) {
        if(doubled(stem)) { add(stem.dropLast(1),kind); add(stem,kind); add(stem+"e",kind) }
        else if(shortEnding(stem) && syllables(stem)<=1) { add(stem+"e",kind); add(stem,kind) }
        else { add(stem,kind); add(stem+"e",kind) }
    }
    when {
        w.endsWith("ies") -> { add(w.dropLast(3)+"y",FormKind.THIRD); add(w.dropLast(1),FormKind.THIRD) }
        // boxes -> box, wishes -> wish; rules -> rule, where "rul" is no word.
        w.endsWith("es") -> if(sibilant(w.dropLast(2))) { add(w.dropLast(2),FormKind.THIRD); add(w.dropLast(1),FormKind.THIRD) }
            else { add(w.dropLast(1),FormKind.THIRD); add(w.dropLast(2),FormKind.THIRD) }
        w.endsWith("s") && !w.endsWith("ss") -> add(w.dropLast(1),FormKind.THIRD)
        // studied -> study, tied -> tie, skied -> ski
        w.endsWith("ied") -> { add(w.dropLast(3)+"y",FormKind.PAST); add(w.dropLast(1),FormKind.PAST); add(w.dropLast(2),FormKind.PAST) }
        w.endsWith("ed") -> stems(w.dropLast(2),FormKind.PAST)
        w.endsWith("ing") -> {
            val stem=w.dropLast(3)
            // lying -> lie, dying -> die; a longer stem such as "play" is more often its own word.
            val tied=stem.endsWith("y")
            if(tied && stem.length<=3) add(stem.dropLast(1)+"ie",FormKind.GERUND)
            stems(stem,FormKind.GERUND)
            if(tied) add(stem.dropLast(1)+"ie",FormKind.GERUND)
        }
    }
    return out.toList()
}
