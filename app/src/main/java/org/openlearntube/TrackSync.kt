package org.openlearntube

import kotlin.math.abs

/** Said once when the Vietnamese line is hidden for being out of step; the VI switch brings it back. */
internal const val VI_OUT_OF_STEP="Phụ đề tiếng Việt lệch giờ với video nên đã ẩn. Bấm VI để bật lại."

/**
 * Detects a Vietnamese caption track whose timing does not follow the English one, such as a manual
 * translation timed against another cut of the video. Showing it would put the wrong sentence under each
 * English one, so the card hides it.
 *
 * Translators of one video reuse the English cue boundaries, so on 63 real TED and TED-Ed pairs at least 82%
 * of English cue starts have a Vietnamese start within one second, while a track a few seconds off keeps
 * well under 60%. A systematic lag of up to one second still passes: it keeps the right sentence under the
 * overlap the card picks. A dense track can match some starts by chance, so a shift of a few seconds is caught on
 * about nine tracks in ten, not all.
 */
internal object TrackSync {
    /** Fewer cues than this say too little about timing to judge. */
    const val MIN_CUES=8
    /** A Vietnamese start this close to an English start counts as the same boundary. */
    const val TOLERANCE_MS=1000L
    /** Below this share of matched English starts the Vietnamese track is out of step. */
    const val MIN_AGREEMENT=0.70

    /** The share of [en] cue starts with a [vi] cue start within [TOLERANCE_MS], or null when the pair cannot be judged. */
    fun agreement(en:List<Line>,vi:List<Line>):Double? {
        if(en.size<MIN_CUES || vi.size<MIN_CUES) return null
        val starts=vi.map { it.start }.sorted().toLongArray()
        val matched=en.count { cue ->
            val at=java.util.Arrays.binarySearch(starts,cue.start).let { if(it>=0) it else -it-1 }
            listOf(at-1,at).any { i -> i in starts.indices && abs(starts[i]-cue.start)<=TOLERANCE_MS }
        }
        return matched.toDouble()/en.size
    }

    /**
     * True when [vi] is out of step with [en]. Only a manual English track is a reference: captions heard on
     * this device or made by the source's speech recognition are cut at other places, so their boundaries
     * say nothing about the translation.
     */
    fun misaligned(en:Track?,vi:Track?):Boolean {
        if(en==null || vi==null || en.auto || en.model!=null || vi.auto || vi.model!=null) return false
        return agreement(en.lines,vi.lines)?.let { it<MIN_AGREEMENT } ?: false
    }
}

/**
 * Remembers, per open video, whether the Vietnamese line was hidden for being out of step, so the learner is
 * told once, can turn it back on, and the next video starts with the line they had.
 */
internal class ViSync {
    /** What the desk shows after a video update: whether the VI line is on, and whether to say why it went off. */
    data class Outcome(val showVi:Boolean,val announce:Boolean=false)
    private var id:String?=null
    private var judged=false
    private var autoHidden=false

    fun check(video:Video?,showVi:Boolean):Outcome {
        if(video==null) return Outcome(showVi)
        var show=showVi
        if(video.id!=id) {
            id=video.id; judged=false
            if(autoHidden) { autoHidden=false; show=true }
        }
        if(judged || video.en==null || video.vi==null) return Outcome(show)
        judged=true
        if(!TrackSync.misaligned(video.en,video.vi) || !show) return Outcome(show)
        autoHidden=true
        return Outcome(false,announce=true)
    }

    /** Whether the learner wants Vietnamese captions: hiding it for being out of step is not their choice. */
    fun wanted(showVi:Boolean)=showVi || autoHidden

    /** The learner chose to show or hide the line, so it no longer follows the automatic hiding. */
    fun chose() { autoHidden=false }
}
