package org.openlearntube

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.time.LocalDate
import java.text.Normalizer
import java.util.Locale
import javax.xml.parsers.SAXParserFactory
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** A caption cue; [words] holds one time per [tokens] match of [text], or nothing when no word timing is known. */
data class Line(val start: Long, val end: Long, val text: String, val words: List<WordTime> = emptyList())

/** The cue of these lines that [line] is, ignoring word timing, which can arrive after the cue was chosen. */
internal fun List<Line>.sameCue(line:Line?):Line? =
    line?.let { l -> firstOrNull { it.start==l.start && it.end==l.end && it.text==l.text } }

/** True when both lists hold the same cues, whatever their word timing. */
internal fun sameCues(a:List<Line>,b:List<Line>)=
    a.size==b.size && a.indices.all { a[it].start==b[it].start && a[it].end==b[it].end && a[it].text==b[it].text }
object Transcript {
    fun millis(s: String?): Long? {
        if (s == null) return null
        val value = when {
            s.endsWith("ms") -> s.dropLast(2).toDoubleOrNull()
            s.endsWith("s") -> s.dropLast(1).toDoubleOrNull()?.times(1000)
            s.matches(Regex("""\d+:\d{2}:\d{2}(\.\d+)?""")) -> s.split(':').fold(0.0) { acc, n -> acc * 60 + n.toDouble() } * 1000
            else -> null
        }
        return value?.takeIf { it.isFinite() && it >= 0 && it < Long.MAX_VALUE }?.roundToLong()
    }
    fun parse(xml: String): List<Line> {
        require(xml.length <= 6_000_000 && !xml.contains("<!DOCTYPE", true))
        val out = mutableListOf<Line>()
        var a: Long? = null; var b: Long? = null
        var current: StringBuilder? = null
        SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
            .parse(xml.byteInputStream(), object : DefaultHandler() {
                override fun resolveEntity(publicId: String?, systemId: String?) = throw IllegalArgumentException("External entity")
                override fun startElement(uri: String?, local: String, q: String?, at: Attributes) {
                    if (local == "p") {
                        a = millis(at.getValue("begin"))
                        b = millis(at.getValue("end")) ?: millis(at.getValue("dur"))?.let { (a ?: 0) + it }
                        current = StringBuilder()
                    } else if (local == "br") current?.append('\n')
                }
                override fun characters(ch: CharArray, start: Int, length: Int) { current?.append(ch, start, length) }
                override fun endElement(uri: String?, local: String, q: String?) {
                    if (local != "p") return
                    val text = current?.toString()?.trim().orEmpty()
                    val start = a; val end = b
                    if (start != null && end != null && end > start && text.isNotBlank()) out += Line(start, end, text)
                    current = null
                }
            })
        return out.sortedBy { it.start }
    }
    fun active(lines: List<Line>, time: Long) = lines.lastOrNull { it.start <= time && time < it.end }
    /**
     * The sentence the study card shows: the one under the playhead or, once the playhead is past the
     * last sentence, that closing sentence, so it stays open for lookup through the media's tail and end
     * instead of vanishing. Gaps between sentences still show none.
     */
    fun shown(lines: List<Line>, time: Long) = active(lines, time) ?: around(lines, time).let { (before, after) -> if (after == null) before else null }
    /**
     * The sentence on the study card: the one the learner chose to hear, which stays after a play-once
     * or loop stops a moment past its end, or else [shown].
     */
    fun card(studied: Line?, shown: Line?) = studied ?: shown
    /**
     * The line the transcript marks. It follows the same choice as [card], so the list never marks the
     * next line while the card still holds the sentence just heard; only the closing sentence the card
     * keeps after the last one ends goes unmarked.
     */
    fun marked(studied: Line?, active: Line?) = studied ?: active
    /**
     * The sentences before and after [time] when no sentence covers it, such as in a gap or after the last line.
     * The previous one is the sentence that ended last, since a long line can outlast a shorter one that
     * starts inside it; equal ends pick the later entry, as [active] does.
     */
    fun around(lines: List<Line>, time: Long): Pair<Line?, Line?> =
        lines.filter { it.end <= time }.fold(null as Line?) { best, l -> if(best==null || l.end >= best.end) l else best } to
            lines.firstOrNull { it.start > time }
    /** The line with the cue's own times, else the one sharing most of it: nested cues tie on overlap. */
    fun translation(en: Line, vi: List<Line>): Line? = vi.firstOrNull { it.start == en.start && it.end == en.end }
        ?: vi.maxByOrNull { overlap(it, en) }?.takeIf { overlap(it, en) > 0 }
    private fun overlap(a: Line, b: Line) = minOf(a.end,b.end) - maxOf(a.start,b.start)
}

data class Schedule(val streak: Int = 0, val days: Int = 0, val ease: Double = 2.5)
fun Schedule.answer(q: Int): Schedule {
    require(q in setOf(2,3,5))
    val n = if (q < 3) 0 else streak + 1
    val daysNext = when(n) { 0,1 -> 1; 2 -> 6; else -> (days * ease).roundToInt().coerceAtLeast(1) }
    return Schedule(n, daysNext, maxOf(1.3, ease + .1 - (5-q)*(.08 + (5-q)*.02)))
}
fun today() = LocalDate.now().toEpochDay()
// Keep combining marks in the same token without changing offsets in the original cue.
val tokens = Regex("""[\p{L}\p{N}][\p{L}\p{N}\p{M}]*(?:['’\-][\p{L}\p{N}][\p{L}\p{N}\p{M}]*)*""")

private val studyWhitespace=Regex("""[\s\p{Z}]+""")

internal fun collapseStudyWhitespace(text:String):String = text.replace(studyWhitespace," ").trim()

// Subtitle layout and smart apostrophes are not differences in English word spelling.
internal fun normalizeStudyText(text:String):String =
    collapseStudyWhitespace(Normalizer.normalize(text.lowercase(Locale.ROOT),Normalizer.Form.NFC)
        .replace('\u2019','\''))

internal fun clozeAnswerMatches(answer:String,term:String):Boolean =
    normalizeStudyText(answer)==normalizeStudyText(term)

/** Every place [sentence] shows the saved span [lo]..[hi], as the word ranges a cloze hides. */
private fun clozeRanges(sentence:String,lo:Int,hi:Int):List<IntRange> {
    val selected=lo until hi
    val words=tokens.findAll(sentence).map { it.range }.toList()
    val first=words.indexOfFirst { it.first==lo }
    val last=words.indexOfFirst { it.last==selected.last }
    // A historical or imported non-token span still gets the exact saved blank.
    if(first<0 || last<first) return listOf(selected)
    val target=normalizeStudyText(sentence.substring(lo,hi))
    val offset=last-first
    val hidden=mutableListOf<IntRange>()
    for(i in 0 until words.size-offset) {
        val range=words[i].first..words[i+offset].last
        if(range!=selected && normalizeStudyText(sentence.substring(range))!=target) continue
        val previous=hidden.lastOrNull()
        if(previous!=null && range.first<=previous.last) {
            hidden[hidden.lastIndex]=previous.first..range.last
        } else hidden.add(range)
    }
    return hidden
}

/**
 * A caption sentence on one line. Captions keep the line breaks of the subtitle cue, which break a
 * card's sentence mid phrase, and a cue line often ends in a space before its break ("communicate \ncurrent").
 * Every run of spaces that holds a break becomes a single space; runs without a break are kept as they are.
 * [at] moves an offset in the source, such as the ends of a card's span, to the same place in [text].
 */
internal class OneLine(source:String) {
    val text:String
    /** Offset in [text] of each source offset, including the end; null when nothing moved. */
    private val map:IntArray?
    init {
        if(source.none(::isLineBreak)) { text=source; map=null }
        else {
            val out=StringBuilder(source.length)
            val m=IntArray(source.length+1)
            var i=0
            while(i<source.length) {
                if(!isRunSpace(source[i])) { m[i]=out.length; out.append(source[i]); i++; continue }
                var j=i
                while(j<source.length && isRunSpace(source[j])) j++
                if((i until j).any { isLineBreak(source[it]) }) {
                    for(k in i until j) m[k]=out.length
                    out.append(' ')
                } else for(k in i until j) { m[k]=out.length; out.append(source[k]) }
                i=j
            }
            m[source.length]=out.length
            text=out.toString(); map=m
        }
    }
    /** Where source offset [i] falls in [text]. */
    fun at(i:Int):Int=map?.let { it[i.coerceIn(0,it.lastIndex)] } ?: i
}

internal fun oneLine(text:String):String=OneLine(text).text

private fun isLineBreak(c:Char)=c=='\n' || c=='\r' || c=='\u2028' || c=='\u2029' || c=='\u000B' || c=='\u000C' || c=='\u0085'
private fun isRunSpace(c:Char)=c.isWhitespace() || isLineBreak(c)

/** The blank that marks the answer itself. */
internal const val CLOZE_BLANK="[…]"
/** The mark over another saved answer in the same sentence, so one card never gives away the next. */
internal const val CLOZE_COVER="…"

/**
 * [sentence] with the saved span [lo]..[hi] blanked wherever it occurs. [covered] are the spans of
 * other cards saved from the same sentence: whatever of them the blank leaves visible is hidden
 * behind a lighter mark.
 */
internal fun clozePrompt(sentence:String,lo:Int,hi:Int,covered:List<IntRange> = emptyList()):String {
    val blanks=clozeRanges(sentence,lo,hi)
    // The part of a cover outside every blank, without the spaces at its edges: a sibling phrase
    // "current conditions" around the answer "current" still hides "conditions".
    fun outside(r:IntRange):List<IntRange> = blanks.fold(listOf(r)) { parts,b ->
        parts.flatMap { p -> listOf(p.first..minOf(p.last,b.first-1),maxOf(p.first,b.last+1)..p.last) }.filterNot { it.isEmpty() }
    }.mapNotNull { p ->
        val text=sentence.substring(p.first,p.last+1)
        val start=p.first+(text.length-text.trimStart().length)
        val end=p.last-(text.length-text.trimEnd().length)
        if(start<=end) start..end else null
    }
    val valid=covered.filter { it.first>=0 && it.last<sentence.length && !it.isEmpty() }
    // Overlapping covers, such as "pick up" and "up my", merge into one mark.
    val covers=mutableListOf<IntRange>()
    for(r in valid.flatMap { clozeRanges(sentence,it.first,it.last+1) }.flatMap(::outside).sortedBy { it.first }) {
        val previous=covers.lastOrNull()
        if(previous!=null && r.first<=previous.last+1) covers[covers.lastIndex]=previous.first..maxOf(previous.last,r.last)
        else covers+=r
    }
    val marks=(blanks.map { it to CLOZE_BLANK }+covers.map { it to CLOZE_COVER }).sortedBy { it.first.first }
    return buildString {
        var from=0
        for((range,mark) in marks) {
            append(sentence,from,range.first)
            append(mark)
            from=range.last+1
        }
        append(sentence,from,sentence.length)
    }
}

/**
 * The pronunciation of a saved card: the IPA of the dictionary senses whose gloss is the saved one.
 * An exact gloss wins, so "Số nhiều của street" is not merged with the surname "Số nhiều của Street".
 * A lightly edited gloss matches after normalizing; a custom gloss falls back to the whole entry list.
 * Null unless exactly one IPA remains, so "august" never shows the adjective's stress next to the month.
 * A meaning borrowed from a headword is left out: its IPA belongs to "go", and the card under "went"
 * has no room to say so.
 */
internal fun cardIpaFor(entries:List<Entry>,gloss:String):String? {
    fun meaning(text:String)=normalizeStudyText(text).removeSuffix(".")
    val saved=meaning(gloss)
    val own=entries.filter { it.base==null }
    val senses=own.filter { it.gloss==gloss }
        .ifEmpty { own.filter { meaning(it.gloss)==saved } }
        .ifEmpty { own }
    return senses.map { it.ipa.trim().trim('/','[',']').trim() }.distinct().singleOrNull()?.takeIf { it.isNotBlank() }
}
