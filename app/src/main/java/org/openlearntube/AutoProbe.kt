package org.openlearntube

/**
 * Which uploads the caption filter checks on its own: the newest ones whose English captions are
 * unknown, each at most once, a few per pass and a bounded number while the app runs, so turning the
 * filter on costs a known, small number of source requests.
 */
internal object AutoProbe {
    /** Uploads checked in one background pass. */
    const val BATCH=10
    /** Uploads checked in the background until the app restarts. */
    const val SESSION_LIMIT=30

    /** The next pass, from [unknown] newest first, leaving out what was [tried] already. */
    fun next(unknown:List<String>,tried:Set<String>):List<String> {
        val room=minOf(BATCH,SESSION_LIMIT-tried.size)
        if(room<=0) return emptyList()
        return unknown.asSequence().filter { it !in tried }.distinct().take(room).toList()
    }
}
