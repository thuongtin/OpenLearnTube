package org.openlearntube

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** When one word of a cue is spoken, in milliseconds; index k belongs to the k-th [tokens] match of the cue text. */
data class WordTime(val start:Long,val end:Long)

/** A caption token: its character span in the cue text and the form used to compare it with heard words. */
private class Token(val lo:Int,val hi:Int,val key:String)

private fun keyOf(text:String)=text.lowercase(Locale.ROOT).replace('’','\'').filter { it.isLetterOrDigit() || it=='\'' }

private fun tokensOf(text:String)=tokens.findAll(text).map { Token(it.range.first,it.range.last+1,keyOf(it.value)) }.toList()

/** A heard word split into caption tokens; a heard "well-known," stays one token, "U.S." becomes two. */
private class Heard(val key:String,val start:Long,val end:Long)

private fun heardTokens(words:List<HeardWord>):List<Heard> = words.flatMap { w ->
    val parts=tokens.findAll(w.text).map { it.value }.toList()
    if(parts.isEmpty()) return@flatMap emptyList()
    // Several tokens in one heard word share its time in proportion to their length.
    val total=parts.sumOf { it.length }.coerceAtLeast(1)
    var at=0
    parts.map { p ->
        val a=w.start+(w.end-w.start)*at/total
        at+=p.length
        Heard(keyOf(p),a,w.start+(w.end-w.start)*at/total)
    }
}

/** Levenshtein distance, bounded by the longer length. */
internal fun editDistance(a:String,b:String):Int {
    if(a==b) return 0
    var prev=IntArray(b.length+1) { it }
    var cur=IntArray(b.length+1)
    for(i in 1..a.length) {
        cur[0]=i
        for(j in 1..b.length) cur[j]=minOf(prev[j]+1,cur[j-1]+1,prev[j-1]+if(a[i-1]==b[j-1]) 0 else 1)
        val t=prev; prev=cur; cur=t
    }
    return prev[b.length]
}

/** Spelling variants and near misses ("colour" and "color", "gonna" and "gonna,") count as the same word. */
private fun similar(a:String,b:String)=a==b || (a.length>=3 && b.length>=3 && editDistance(a,b)*3<=max(a.length,b.length))

/**
 * Word timing for captions the source already has. Each cue is matched against the heard words
 * near its own time (the source timing is close but not exact), with an edit-distance alignment so
 * that words missing on either side do not shift the rest. Matched words take the heard times;
 * the others are spread over the gaps between them. A cue where fewer than half of the words were
 * heard gets no timing at all, so a wrong highlight is never shown. A phrase said more than once
 * near a cue goes to the saying closest to where the cue puts it.
 */
object WordAlign {
    const val SLACK=2_000L
    private const val GAP=1.0
    private const val NEAR=0.4
    private const val MISS=1.3
    /** Added to a pair per [SLACK] between the heard word and where the cue puts it: less than [NEAR]. */
    private const val LATE=0.3

    fun align(lines:List<Line>,heard:List<HeardWord>):List<Line> {
        val all=heardTokens(heard)
        val starts=all.map { it.start }
        return lines.mapIndexed { at,line ->
            val toks=tokensOf(line.text)
            if(toks.isEmpty()) return@mapIndexed line.copy(words=emptyList())
            // Rolling automatic captions stay up while the next cue is said: words are placed, spread
            // and held only up to where this cue's own speech ends.
            val said=CueStop.speechEnd(lines,at)
            val from=lowerBound(starts,line.start-SLACK)
            val to=lowerBound(starts,said+SLACK)
            val times=match(line,said,toks,all.subList(from,to))
            line.copy(words=times?.let { fill(line,said,toks,it) }.orEmpty())
        }
    }

    /**
     * Word timing of [lines] kept inside each cue's speech, as [align] places it. Timing stored before
     * a rolling cue was judged by where the next cue starts can hold words past that start. From the
     * first word whose stored end runs over it, the words share the rest of the cue's speech; that
     * word keeps its stored start when the start is still inside. Timing already inside is returned
     * as is.
     */
    fun withinSpeech(lines:List<Line>):List<Line> = lines.mapIndexed { at,line ->
        val said=CueStop.speechEnd(lines,at)
        val toks=tokensOf(line.text)
        val cut=line.words.indexOfFirst { it.end>said }
        if(cut<0 || toks.size!=line.words.size) return@mapIndexed line
        val out=ArrayList(line.words.subList(0,cut))
        val before=out.lastOrNull()?.end?.coerceAtMost(said) ?: line.start
        // A stored end reaches the next word's start, so the crossing word has no known end of its
        // own: clipping it at the boundary would leave the words after it no time at all.
        val from=line.words[cut].start.takeIf { it<said }?.coerceAtLeast(before) ?: before
        spread(toks.subList(cut,toks.size),from,said,out)
        line.copy(words=out)
    }

    private fun lowerBound(xs:List<Long>,x:Long):Int {
        var lo=0; var hi=xs.size
        while(lo<hi) { val mid=(lo+hi) ushr 1; if(xs[mid]<x) lo=mid+1 else hi=mid }
        return lo
    }

    /** Heard times per caption token, or null when too few were heard. Heard words outside the cue are free to skip. */
    private fun match(line:Line,said:Long,toks:List<Token>,heard:List<Heard>):Array<WordTime?>? {
        val n=toks.size; val m=heard.size
        if(m==0) return null
        // Where the cue puts each token, by its place in the text.
        val length=line.text.length.coerceAtLeast(1)
        val expected=LongArray(n) { line.start+(said-line.start)*toks[it].lo/length }
        // cost[i][j]: caption tokens [0,i) against heard tokens [0,j), heard tokens before the cue free.
        val cost=Array(n+1) { DoubleArray(m+1) }
        val move=Array(n+1) { ByteArray(m+1) }
        for(i in 1..n) { cost[i][0]=i*GAP; move[i][0]=UP }
        for(j in 1..m) { cost[0][j]=0.0; move[0][j]=LEFT }
        for(i in 1..n) for(j in 1..m) {
            val a=toks[i-1].key; val b=heard[j-1].key
            val off=kotlin.math.abs(heard[j-1].start-expected[i-1]).toDouble()/SLACK
            val pair=cost[i-1][j-1]+when { a==b -> 0.0; similar(a,b) -> NEAR; else -> MISS }+LATE*off
            val skipCaption=cost[i-1][j]+GAP
            // Heard words after the last caption token are free as well.
            val skipHeard=cost[i][j-1]+if(i==n) 0.0 else GAP
            when {
                pair<=skipCaption && pair<=skipHeard -> { cost[i][j]=pair; move[i][j]=DIAG }
                skipCaption<=skipHeard -> { cost[i][j]=skipCaption; move[i][j]=UP }
                else -> { cost[i][j]=skipHeard; move[i][j]=LEFT }
            }
        }
        val out=arrayOfNulls<WordTime>(n)
        var good=0
        var i=n; var j=m
        while(i>0 && j>0) when(move[i][j]) {
            DIAG -> {
                val h=heard[j-1]
                if(similar(toks[i-1].key,h.key)) { out[i-1]=WordTime(h.start,h.end); good++ }
                i--; j--
            }
            UP -> i--
            else -> j--
        }
        return if(good*2>=n) out else null
    }

    /**
     * Clamps matched times into the cue's speech, up to [said], drops any that run backwards, and
     * spreads the rest by length.
     */
    private fun fill(line:Line,said:Long,toks:List<Token>,matched:Array<WordTime?>):List<WordTime> {
        var last=line.start
        for(k in matched.indices) {
            val t=matched[k] ?: continue
            val s=t.start.coerceIn(line.start,said)
            if(s<last) { matched[k]=null; continue }
            val e=t.end.coerceIn(s,said)
            matched[k]=WordTime(s,e)
            last=s
        }
        val out=ArrayList<WordTime>(toks.size)
        var k=0
        while(k<toks.size) {
            val t=matched[k]
            if(t!=null) { out+=t; k++; continue }
            var r=k
            while(r<toks.size && matched[r]==null) r++
            val from=if(k==0) line.start else out[k-1].end.coerceAtLeast(out[k-1].start)
            val until=(if(r<toks.size) matched[r]!!.start else said).coerceAtLeast(from)
            spread(toks.subList(k,r),from,until,out)
            k=r
        }
        // A word lasts until the next one starts, so the highlight never blinks off mid-line.
        return out.mapIndexed { i,w ->
            val next=if(i+1<out.size) out[i+1].start else said
            WordTime(w.start,max(w.end,min(next,said)).coerceAtLeast(w.start))
        }
    }

    private const val DIAG:Byte=1
    private const val UP:Byte=2
    private const val LEFT:Byte=3
}

private fun spread(toks:List<Token>,from:Long,until:Long,out:MutableList<WordTime>) {
    val total=toks.sumOf { it.hi-it.lo }.coerceAtLeast(1)
    var at=0
    for(t in toks) {
        val a=from+(until-from)*at/total
        at+=t.hi-t.lo
        out+=WordTime(a,from+(until-from)*at/total)
    }
}

/**
 * Captions built from what the recognizer heard: words joined into one cue per sentence, long
 * sentences split at a comma or a pause, and repairs where audio was cut into windows.
 */
object CaptionSentences {
    /** A cue longer than this is split at its best comma or pause. */
    const val LONG=10_000L
    /** No cue is longer than this, even without a pause. */
    const val MAX=16_000L
    /** Silence that ends a cue even without punctuation. */
    const val PAUSE=1_500L
    /** A window cut this close to the next word fell in the middle of speech. */
    const val JOINED=400L

    private val abbreviations=setOf("mr","mrs","ms","dr","st","vs","etc","jr","sr","prof","inc","ltd","co","mt","no","vol","fig","e.g","i.e","a.m","p.m","u.s","u.k")
    private val closing="\"')]}”’"

    private fun endsSentence(text:String):Boolean {
        val core=text.trimEnd { it in closing }
        if(core.isEmpty() || core.last() !in ".?!…") return false
        if(core.endsWith("?") || core.endsWith("!")) return true
        val word=core.trimEnd('.').lowercase(Locale.ROOT)
        return word !in abbreviations && !(word.length==1 && word[0].isLetter())
    }

    private fun capitalized(text:String)=text.firstOrNull { it.isLetter() }?.isUpperCase()==true

    /**
     * Undoes punctuation the recognizer adds at a window edge: when a window was cut in running
     * speech, the last word of one window often ends with a full stop and the next starts with a
     * capital. The stop is dropped and the capital lowered, but only for words that the same
     * transcript writes in lower case elsewhere, so names and "I" keep their capitals.
     */
    fun repairCuts(words:List<HeardWord>,cuts:List<Long>):List<HeardWord> {
        if(cuts.isEmpty() || words.size<2) return words
        val lower=HashMap<String,Int>()
        val upper=HashMap<String,Int>()
        for((i,w) in words.withIndex()) {
            val key=keyOf(w.text)
            if(key.isEmpty()) continue
            val sentenceStart=i==0 || endsSentence(words[i-1].text)
            if(!capitalized(w.text)) lower[key]=(lower[key] ?: 0)+1
            else if(!sentenceStart) upper[key]=(upper[key] ?: 0)+1
        }
        val out=words.toMutableList()
        for(cut in cuts) {
            val b=out.indexOfFirst { it.start>=cut }
            if(b<=0) continue
            val a=b-1
            if(out[b].start-out[a].end>JOINED) continue
            val prev=out[a].text; val next=out[b].text
            val core=prev.trimEnd { it in closing }
            if(!core.endsWith(".") || core.endsWith("..") || !endsSentence(prev) || !capitalized(next)) continue
            val key=keyOf(next)
            if(key=="i" || key.startsWith("i'") || (lower[key] ?: 0)<=(upper[key] ?: 0)) continue
            out[a]=out[a].copy(text=core.dropLast(1)+prev.substring(core.length))
            val at=next.indexOfFirst { it.isLetter() }
            out[b]=out[b].copy(text=next.substring(0,at)+next[at].lowercaseChar()+next.substring(at+1))
        }
        return out
    }

    /** Cues with word timing, from words sorted by start. */
    fun build(heard:List<HeardWord>,cuts:List<Long> = emptyList()):List<Line> {
        val words=repairCuts(heard.filter { it.text.isNotBlank() },cuts)
        val cues=ArrayList<List<HeardWord>>()
        var cur=ArrayList<HeardWord>()
        fun close() { if(cur.isNotEmpty()) { cues+=splitLong(cur); cur=ArrayList() } }
        for((i,w) in words.withIndex()) {
            if(cur.isNotEmpty() && w.start-cur.last().end>=PAUSE) close()
            cur+=w
            if(endsSentence(w.text) || i==words.lastIndex) close()
        }
        close()
        val lines=ArrayList<Line>(cues.size)
        for(c in cues) {
            val text=c.joinToString(" ") { it.text.trim() }
            val start=max(c.first().start,lines.lastOrNull()?.end ?: 0L)
            val end=max(c.last().end,start+MIN_CUE)
            lines+=Line(start,end,text).let { it.copy(words=timesFor(it,c)) }
        }
        return lines
    }

    private const val MIN_CUE=300L

    /** Splits a sentence longer than [LONG] at the comma or pause that best halves it, recursively. */
    private fun splitLong(c:List<HeardWord>):List<List<HeardWord>> {
        if(c.size<4 || c.last().end-c.first().start<=LONG) return listOf(c)
        val first=c.first().start; val span=c.last().end-first
        var best=-1; var bestScore=Double.NEGATIVE_INFINITY
        for(k in 1 until c.size-1) {
            val gap=(c[k].start-c[k-1].end).toDouble()
            val comma=c[k-1].text.trimEnd { it in closing }.lastOrNull()?.let { it in ",;:–-" }==true
            val balance=1.0-kotlin.math.abs((c[k].start-first).toDouble()/span-0.5)*2
            val score=balance*2+(if(comma) 1.5 else 0.0)+gap/500.0
            if(score>bestScore) { bestScore=score; best=k }
        }
        val a=c.subList(0,best); val b=c.subList(best,c.size)
        return if(a.last().end-a.first().start<=MAX && b.last().end-b.first().start<=MAX && span<=LONG*2) listOf(a,b)
            else splitLong(a)+splitLong(b)
    }

    /** One time per [tokens] match of the joined text, taken from the heard word that holds it. */
    private fun timesFor(line:Line,words:List<HeardWord>):List<WordTime> {
        val out=ArrayList<WordTime>()
        for(w in words) {
            val toks=tokensOf(w.text.trim())
            if(toks.isEmpty()) continue
            val s=w.start.coerceIn(line.start,line.end); val e=w.end.coerceIn(s,line.end)
            spread(toks,s,e,out)
        }
        // The heard ends stay: spokenWord bridges short gaps, and a longer pause inside a cue stays dark.
        return if(out.size==tokensOf(line.text).size) out else emptyList()
    }
}

/**
 * Timed cues as compact JSON: `[[start,end,"text",[wordStart,wordEnd,...]],...]`. Reading is
 * strict about order and bounds; anything off drops the word timing of that cue (or the whole
 * track when a cue itself is broken), so stored data can never produce a wrong highlight.
 */
object TimedLines {
    fun encode(lines:List<Line>):String = org.json.JSONArray().apply {
        for(l in lines) put(org.json.JSONArray().put(l.start).put(l.end).put(l.text).put(org.json.JSONArray().apply {
            for(w in l.words) { put(w.start); put(w.end) }
        }))
    }.toString()

    fun decode(json:String):List<Line>? = runCatching {
        val a=org.json.JSONArray(json)
        val out=ArrayList<Line>(a.length())
        for(i in 0 until a.length()) {
            val v=a.getJSONArray(i)
            val start=v.getLong(0); val end=v.getLong(1); val text=v.getString(2)
            if(start<0 || end<=start || text.isBlank() || (out.isNotEmpty() && start<out.last().start)) return null
            val flat=v.optJSONArray(3)
            val words=ArrayList<WordTime>()
            if(flat!=null) for(k in 0 until flat.length()/2) words+=WordTime(flat.getLong(2*k),flat.getLong(2*k+1))
            out+=Line(start,end,text,words.takeIf { valid(Line(start,end,text),it) }.orEmpty())
        }
        out.takeIf { it.isNotEmpty() }
    }.getOrNull()

    /** One time per token, in order, inside the cue. */
    fun valid(line:Line,words:List<WordTime>):Boolean {
        if(words.size!=tokens.findAll(line.text).count()) return false
        var last=line.start
        for(w in words) {
            if(w.start<last || w.end<w.start || w.end>line.end) return false
            last=w.start
        }
        return true
    }

    /** Identifies the exact cues (times and text) that word timing was aligned to. */
    fun fingerprint(lines:List<Line>):String {
        val md=java.security.MessageDigest.getInstance("SHA-256")
        for(l in lines) md.update("${l.start}\u0000${l.end}\u0000${l.text}\u0001".toByteArray(Charsets.UTF_8))
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** [lines] with the word timing of [timed] when both hold the same cues, else unchanged. */
    fun attach(lines:List<Line>,timed:List<Line>):List<Line> {
        if(lines.size!=timed.size) return lines
        return lines.mapIndexed { i,l ->
            val t=timed[i]
            if(t.start!=l.start || t.end!=l.end || t.text!=l.text) return lines
            if(valid(l,t.words)) l.copy(words=t.words) else l
        }
    }
}

/**
 * How long a word stays lit after its recognized end while the next word has not started. The
 * recognizer ends a word at its last voiced frame, so short gaps inside a phrase are not silence the
 * learner hears; without this hold the highlight blinks off between nearly every pair of words.
 */
internal const val SPOKEN_HOLD_MS=400L

/**
 * The index of the word of [line] being said at [time]: the last word that started, kept lit until
 * the next one starts or [SPOKEN_HOLD_MS] past its end. -1 before the first word, in a longer pause,
 * outside the cue, or without word timing.
 */
internal fun spokenWord(line:Line?,time:Long):Int {
    if(line==null || line.words.isEmpty() || time<line.start || time>=line.end) return -1
    val w=line.words
    var lo=0; var hi=w.size-1; var found=-1
    while(lo<=hi) {
        val mid=(lo+hi) ushr 1
        if(w[mid].start<=time) { found=mid; lo=mid+1 } else hi=mid-1
    }
    // The next word starts after time, since found is the last that started.
    return if(found>=0 && time<w[found].end+SPOKEN_HOLD_MS) found else -1
}
