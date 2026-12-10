package org.openlearntube

import org.json.JSONArray
import java.util.Locale

/**
 * One meaning as the bundled lexicon stores it, before it is related to the looked-up spelling.
 * [entry] numbers the lexicon entry it came from, so homographs such as the two verbs "lie" stay apart.
 */
internal data class Sense(val pos:String,val gloss:String,val ipa:String,val source:String,val note:String,val tags:List<String>,val entry:Int=0,
    val usage:Set<Complement> = emptySet())

// Some lexicon lines open with the separator of a meaning merged away: "; (tôn giáo) (+ to) Chỉ định...".
private val strayLead=Regex("""^[\s;,:]+""")

/** [gloss] without separator marks left at its start. */
internal fun tidyGloss(gloss:String)=gloss.replace(strayLead,"")

internal fun parseSenses(raw:String):List<Sense> {
    val arr=JSONArray(raw)
    return buildList {
        for(i in 0 until arr.length()) {
            val e=arr.getJSONObject(i)
            // Every transcription the entry lists, so "system" shows /ˈsɪstəm/ rather than its respelling first.
            val ipa=pickIpa(e.optJSONArray("ipa")?.let { a -> List(a.length()) { a.optJSONObject(it)?.optString("text").orEmpty() } }.orEmpty())
            val senses=e.getJSONArray("senses")
            for(j in 0 until senses.length()) {
                val s=senses.getJSONObject(j)
                val tags=s.optJSONArray("tags")?.let { t -> List(t.length()) { t.getString(it) } }.orEmpty()
                val g=s.getJSONArray("glosses")
                val examples=s.optJSONArray("examples")?.let { x -> List(x.length()) { x.optJSONObject(it)?.optString("text").orEmpty() } }.orEmpty()
                val usage=usageOf(e.optString("word"),examples)
                for(k in 0 until g.length())
                    add(Sense(e.optString("pos"),tidyGloss(g.getString(k)),ipa,e.optString("sourceUrl"),e.optString("editorialNote"),tags,i,usage))
            }
        }
    }
}

private val marginalTags=setOf("rare","archaic","obsolete","dated","poetic","historical","uncommon","nonce-word","dialectal")
// Labels the Vietnamese glosses carry in parentheses, compared one comma-separated part at a time.
private val marginalLabels=setOf("từ cổ","nghĩa cổ","cổ","cổ xưa","từ hiếm","nghĩa hiếm","hiếm","không còn dùng","lỗi thời",
    "từ cũ","nghĩa cũ","thơ ca","tôn giáo","kinh thánh","phật giáo","thiên chúa giáo","đạo thiên chúa")
// Religious senses that carry no label, such as "Ban thánh thể (cho ai)" under communicate.
private val marginalWords=listOf("thánh thể","kinh thánh","thánh lễ")
private val parenthesis=Regex("""\(([^()]*)\)""")

/** A rare, archaic, poetic or religious meaning, which a learner meets least in everyday video. */
internal fun marginal(gloss:String,tags:List<String>):Boolean {
    if(tags.any { it in marginalTags }) return true
    val text=gloss.lowercase(Locale.ROOT)
    if(marginalWords.any { it in text }) return true
    return parenthesis.findAll(text).any { m -> m.groupValues[1].split(',',';').any { it.trim() in marginalLabels } }
}

private fun Sense.entry(base:String?=null,relation:String?=null)=
    Entry(gloss,ipa,source,note,pos,base,relation,marginal(gloss,tags),usage=usage)

/**
 * The meanings for [word]. A form such as "rules" brings the meanings and pronunciation of its
 * headword "rule", each marked with how the two relate, in place of the bare pointer line. Forms
 * guessed from spelling rules only fill parts of speech the word lacks, so "running" gains the
 * verb "run" while "during" keeps its own meanings.
 */
internal fun resolveSenses(word:String,fetch:(String)->List<Sense>):List<Entry> {
    val key=word.lowercase(Locale.ROOT)
    val own=fetch(word)
    val plain=mutableListOf<Entry>()
    val pointers=mutableListOf<Pair<FormOf,Entry>>()
    for(s in own) {
        val form=formOf(s.gloss)
        if(form==null || form.base.lowercase(Locale.ROOT)==key) plain+=s.entry() else pointers+=form to s.entry()
    }
    // "Xem lesson" beside meanings of its own is a cross-reference, not an alias: "read" does not
    // mean "lesson", so the line stays as written and nothing is borrowed for it.
    if(plain.isNotEmpty()) pointers.removeAll { (form,e) -> (form.kind==FormKind.SEE).also { see -> if(see) plain+=e } }
    val ownPos=plain.map { it.pos }.toSet()
    val forms=(pointers.map { it.first } + listOfNotNull(irregularForm(key))).toMutableList()
    if(forms.isEmpty()) {
        // One guessed headword at most; the first that adds a missing part of speech. An -s spelling
        // with meanings of its own is a word in its own right ("physics", "belongings"), not a verb form.
        ruleForms(key).firstOrNull { f -> (f.kind!=FormKind.THIRD || plain.isEmpty()) && fetch(f.base).any { s -> formOf(s.gloss)==null && f.kind.allows(s.pos) && s.pos !in ownPos } }
            ?.let { forms+=it }
    }
    val guessed=forms.isNotEmpty() && pointers.isEmpty() && irregularForm(key)==null
    val borrowed=mutableListOf<Entry>()
    val resolved=mutableSetOf<String>()
    // A meaning the spelling already has keeps its own pronunciation: "women" lists "Đàn bà, phụ
    // nữ." itself, and a second copy with the IPA of "woman" would leave saved cards two to pick from.
    val glosses=plain.mapTo(mutableSetOf()) { it.gloss.trim() }
    for((base,group) in forms.groupBy { it.base.lowercase(Locale.ROOT) }.entries.take(3)) {
        val kinds=group.map { it.kind }.distinct()
        val label=kinds.first().describe(base)
        val all=headwordSenses(base,fetch)
        // A homograph entry is left out as a whole: "Được coi là hợp lệ" stays with "Nằm", not "Nói dối".
        val unlike=group.mapNotNull { it.unlike }
        val foreign=all.filter { s -> unlike.any { it.containsMatchIn(s.gloss) } }.mapTo(HashSet()) { it.entry }
        val only=group.mapNotNull { it.only }
        // A spelling or abbreviation stands for the headword in its own part of speech: the adjective
        // "2nd" is the ordinal "second", not the unit of time or the verb. A "Xem X" line is not: the
        // noun "acidness" is about the adjective "acid", so it keeps every meaning. So does a variant
        // whose part of speech the headword lacks, rather than borrowing none.
        val pointerPos=pointers.filter { (f,_) -> f.kind==FormKind.VARIANT && f.base.lowercase(Locale.ROOT)==base }.mapTo(HashSet()) { it.second.pos }
            .takeIf { pos -> all.any { it.pos in pos } }.orEmpty()
        val senses=all.filter { s ->
            s.entry !in foreign && (only.isEmpty() || only.any { it.containsMatchIn(s.gloss) }) && formOf(s.gloss)==null && kinds.any { it.allows(s.pos,pointerPos) } && (!guessed || s.pos !in ownPos)
        }
        if(senses.isEmpty()) continue
        resolved+=base
        // A meaning the headword lists twice is one choice: its usage is pooled before the repeat
        // goes, so "drum" heard with and without an object is never shown as taking none.
        val lines=senses.map { it.entry(base,label) }
        val pooled=lines.groupBy { it.gloss.trim() }.mapValues { (_,same) -> pooledUsage(same) }
        borrowed+=lines.filter { glosses.add(it.gloss.trim()) }.map { it.copy(usage=pooled.getValue(it.gloss.trim())) }
    }
    // A pointer whose headword is missing still tells the learner something; a resolved one stays
    // behind its headword's meanings for saved cards and the spelling's own pronunciation.
    val rest=pointers.map { (form,e) -> if(form.base.lowercase(Locale.ROOT) in resolved) e.copy(pointer=true) else e }
    return mergeRepeats(plain+borrowed+rest)
}

/**
 * [entries] with each meaning shown once: two lines alike in all but [Entry.usage] are one choice for
 * the learner. The kept one, at the first's place, reads usage only when both lines have some, and
 * then takes every complement either shows, so a repeat never makes a meaning look unfit.
 */
internal fun mergeRepeats(entries:List<Entry>):List<Entry> =
    entries.groupBy { it.copy(usage=emptySet()) }.map { (key,same) -> key.copy(usage=pooledUsage(same)) }

/** Every complement [lines] show, or none when one of them shows nothing: a line without evidence leaves the meaning unknown. */
internal fun pooledUsage(lines:List<Entry>):Set<Complement> =
    if(lines.any { it.usage.isEmpty() }) emptySet() else lines.flatMapTo(LinkedHashSet()) { it.usage }

private const val ALIAS_DEPTH=3

/**
 * The senses of [base], following it when it is only an alias: "organised" points to "organise",
 * whose one line is "Xem organize". A chain stops after [ALIAS_DEPTH] hops or when it loops.
 */
private fun headwordSenses(base:String,fetch:(String)->List<Sense>):List<Sense> {
    val seen=mutableSetOf(base.lowercase(Locale.ROOT))
    var senses=fetch(base)
    repeat(ALIAS_DEPTH) {
        if(senses.any { formOf(it.gloss)==null }) return senses
        val next=senses.firstNotNullOfOrNull { s -> formOf(s.gloss)?.takeIf { it.kind==FormKind.SEE || it.kind==FormKind.VARIANT } }
            ?.base?.takeIf { seen.add(it.lowercase(Locale.ROOT)) } ?: return senses
        senses=fetch(next)
    }
    return senses
}

private fun FormKind.allows(pos:String,pointerPos:Set<String> = emptySet())=
    if(this.pos==null) pointerPos.isEmpty() || pos in pointerPos else pos in this.pos

private val subjects=setOf("i","you","we","they","he","she","who","people")
private val modals=setOf("can","could","will","would","shall","should","may","might","must","do","does","did",
    "don't","doesn't","didn't","can't","cannot","couldn't","won't","wouldn't","shouldn't","mustn't","let's","please",
    "i'll","you'll","we'll","they'll","he'll","she'll","it'll","i'd","you'd","we'd","they'd")
private val beForms=setOf("is","are","was","were","be","been","being","am","isn't","aren't","wasn't","weren't",
    "i'm","you're","we're","they're","he's","she's","it's","that's","there's","what's","get","gets","got","become","becomes","became",
    "seem","seems","seemed","look","looks","looked","feel","feels","felt","sound","sounds")
private val haveForms=setOf("have","has","had","i've","you've","we've","they've","haven't","hasn't","hadn't")
private val determiners=setOf("a","an","the","this","that","these","those","my","your","his","her","its","our","their",
    "some","any","no","every","each","many","much","few","several","another","other","all","both","whose","which","what",
    "one","two","three","first","last","next")
private val intensifiers=setOf("very","so","too","quite","really","rather","pretty","extremely","more","most","less","least","how","fairly")
private val prepositions=setOf("in","on","at","of","for","with","by","from","about","into","onto","over","under","through",
    "between","after","before","without","during","against","among","around","like","than","via","per","within","across")
private val adverbs=setOf("only","also","just","often","always","never","usually","sometimes","still","even","already","actually",
    "probably","then","finally","simply","generally","rarely","really")
private val objects=setOf("me","him","them","us","it","you","her")
private val functionWords=subjects+modals+beForms+haveForms+determiners+intensifiers+prepositions+adverbs+objects+
    setOf("and","or","but","because","if","when","while","where","as","to","not","there","here","yes","no")

/**
 * The parts of speech the word at [index] most likely has in [words], best first, from the words
 * around it alone; null when nothing nearby says. It only reorders meanings, so a wrong guess
 * costs a scroll, never a meaning.
 */
internal fun expectedPos(words:List<String>,index:Int):List<String>? {
    fun norm(i:Int)=words.getOrNull(i)?.lowercase(Locale.ROOT)?.replace('’','\'')
    val term=norm(index) ?: return null
    val prev=norm(index-1)
    val next=norm(index+1)
    val nextContent=next!=null && next !in functionWords
    val nextObject=next!=null && (next in determiners || next in objects)
    return when {
        term.length>4 && term.endsWith("ly") -> listOf("adv","adj")
        prev=="to" -> if(nextObject) listOf("verb") else listOf("verb","noun")
        prev in modals || prev in subjects -> listOf("verb")
        prev in haveForms -> listOf("verb","noun")
        prev in beForms -> if(term.endsWith("ing") || term.endsWith("ed")) listOf("verb","adj") else listOf("adj","noun","verb")
        prev in intensifiers -> listOf("adj","adv")
        prev in prepositions && term.endsWith("ing") -> listOf("verb","noun")
        prev in determiners || prev in prepositions || prev?.endsWith("'s")==true || prev?.all(Char::isDigit)==true ->
            if(nextContent) listOf("adj","noun") else listOf("noun","adj")
        prev in adverbs -> listOf("verb","adj")
        nextObject -> listOf("verb")
        // "communicate current conditions": a word between two content words modifies the second.
        prev!=null && nextContent -> listOf("adj","noun")
        else -> null
    }
}

// A lone full stop ends a sentence; an ellipsis ("Please… wait", "Please... wait") is a pause.
private val sentenceEnd=Regex("""[!?;]|(?<![.])[.](?![.])""")

/**
 * The words of the sentence in [text] that holds word [index] of [spans], with its index there.
 * "Thank you. Water helps." reads "Water" beside "helps" only, so "you" does not make it a verb.
 */
internal fun sentenceAround(text:String,spans:List<IntRange>,index:Int):Pair<List<String>,Int> {
    fun breaks(i:Int)=sentenceEnd.containsMatchIn(text.substring(spans[i-1].last+1,spans[i].first))
    var from=index
    while(from>0 && !breaks(from)) from--
    var to=index
    while(to<spans.size-1 && !breaks(to+1)) to++
    return spans.subList(from,to+1).map { text.substring(it) } to index-from
}

/**
 * Meanings in reading order: the expected part of speech first, marginal senses last, else as
 * stored. Within one part of speech, a verb meaning whose examples never take the [next]
 * complement the sentence shows follows those that may.
 */
internal fun rankSenses(entries:List<Entry>,expected:List<String>?,next:Complement?=null):List<Entry> {
    // Resolved pointers are bookkeeping, not meanings to choose.
    fun fit(e:Entry)=expected?.indexOf(e.pos)?.takeIf { it>=0 } ?: expected?.size ?: 0
    return entries.filterNot { it.pointer }.withIndex()
        .sortedWith(compareBy({ it.value.marginal },{ fit(it.value) },{ it.value.unfitFor(next) },{ it.index })).map { it.value }
}

/**
 * The pronunciation printed under a word in the sentence: the spelling's own, never one borrowed
 * from its headword, since the word chip has no room to say that /ˈɡoʊ/ belongs to "go", not "went".
 */
internal fun spellingIpa(entries:List<Entry>):String? = entries.firstOrNull { it.base==null && it.ipa.isNotBlank() }?.ipa

private val posLabels=mapOf("noun" to "danh từ","verb" to "động từ","adj" to "tính từ","adv" to "trạng từ","prep" to "giới từ",
    "conj" to "liên từ","pron" to "đại từ","intj" to "thán từ","det" to "từ hạn định","article" to "mạo từ","num" to "số từ",
    "name" to "tên riêng","abbrev" to "viết tắt","phrase" to "cụm từ","proverb" to "tục ngữ","prefix" to "tiền tố",
    "suffix" to "hậu tố","contraction" to "dạng rút gọn","particle" to "tiểu từ")

/** The short line under a meaning: its part of speech and, for a borrowed meaning, its headword. */
internal fun meaningLabel(e:Entry):String? =
    listOfNotNull(posLabels[e.pos],e.relation).joinToString(" · ").ifBlank { null }
