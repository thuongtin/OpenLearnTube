package org.openlearntube

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.time.LocalDate
import java.text.Normalizer
import java.util.Locale
import javax.xml.parsers.SAXParserFactory
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class Line(val start: Long, val end: Long, val text: String)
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
     * The sentences before and after [time] when no sentence covers it, such as in a gap or after the last line.
     * The previous one is the sentence that ended last, since a long line can outlast a shorter one that
     * starts inside it; equal ends pick the later entry, as [active] does.
     */
    fun around(lines: List<Line>, time: Long): Pair<Line?, Line?> =
        lines.filter { it.end <= time }.fold(null as Line?) { best, l -> if(best==null || l.end >= best.end) l else best } to
            lines.firstOrNull { it.start > time }
    fun translation(en: Line, vi: List<Line>): Line? = vi.maxByOrNull { overlap(it, en) }?.takeIf { overlap(it, en) > 0 }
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

internal fun clozePrompt(sentence:String,lo:Int,hi:Int):String {
    val selected=lo until hi
    val words=tokens.findAll(sentence).map { it.range }.toList()
    val first=words.indexOfFirst { it.first==lo }
    val last=words.indexOfFirst { it.last==selected.last }
    // A historical or imported non-token span still gets the exact saved blank.
    if(first<0 || last<first) return sentence.replaceRange(lo,hi,"[…]")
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
    return buildString {
        var from=0
        for(range in hidden) {
            append(sentence,from,range.first)
            append("[…]")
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
 */
internal fun cardIpaFor(entries:List<Entry>,gloss:String):String? {
    fun meaning(text:String)=normalizeStudyText(text).removeSuffix(".")
    val saved=meaning(gloss)
    val senses=entries.filter { it.gloss==gloss }
        .ifEmpty { entries.filter { meaning(it.gloss)==saved } }
        .ifEmpty { entries }
    return senses.map { it.ipa.trim().trim('/','[',']').trim() }.distinct().singleOrNull()?.takeIf { it.isNotBlank() }
}
