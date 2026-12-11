package org.openlearntube

/**
 * Where hearing one caption cue on its own stops: play once, loop, a card's sentence.
 *
 * A cue's end is when its caption leaves the screen, not when its speech ends. YouTube's automatic
 * captions roll two lines, so each cue stays up while the next one is said and ends about where the
 * cue after that starts, two or three seconds into other speech. Hand-made cues often end exactly
 * where the next one starts. Playing to a cue's end therefore plays into the next sentence.
 *
 * The speech of a cue ends no later than the next cue starts, so that is the stop. Playback stops
 * [GUARD_MS] before it, because the sound already past the player still reaches the speaker after a
 * pause, and the next cue's first word often starts right on its start time.
 */
internal object CueStop {
    /** How far before the next cue playback stops; covers the audio output path below the player. */
    const val GUARD_MS=80L
    /** The guard never cuts a cue shorter than this; a shorter cue stops at the next start itself. */
    const val MIN_HEARD_MS=400L

    /**
     * When the speech of [line] ends, judged by the next cue of [lines] (sorted by start). A cue that
     * is not one of [lines], such as a saved card whose captions have changed since, keeps its end.
     */
    fun speechEnd(lines:List<Line>,line:Line):Long {
        val next=next(lines,line) ?: return line.end
        return minOf(line.end,next.start)
    }

    /** When playback of [line] alone stops: before the next cue starts, and never after [Line.end]. */
    fun of(lines:List<Line>,line:Line):Long {
        val next=next(lines,line) ?: return line.end
        val guarded=next.start-GUARD_MS
        val limit=if(guarded-line.start>=MIN_HEARD_MS) guarded else next.start
        return minOf(line.end,limit)
    }

    /** [speechEnd] of the cue at index [at] of [lines]. */
    fun speechEnd(lines:List<Line>,at:Int):Long {
        val line=lines[at]
        val next=nextAfter(lines,at) ?: return line.end
        return minOf(line.end,next.start)
    }

    /** The first cue starting after [line], or null when [line] is not in [lines] or is the last. */
    private fun next(lines:List<Line>,line:Line):Line? {
        val at=lines.indexOfFirst { it.start==line.start && it.end==line.end && it.text==line.text }
        return if(at<0) null else nextAfter(lines,at)
    }

    private fun nextAfter(lines:List<Line>,at:Int):Line? {
        val start=lines[at].start
        for(i in at+1 until lines.size) if(lines[i].start>start) return lines[i]
        return null
    }
}
