package org.openlearntube

/**
 * When a stream link the source denied (HTTP 403) is resolved again on its own. A denied link is most
 * often an expired one, such as a link resolved before the app was reinstalled, and a fresh link from
 * the source usually plays, so the learner should not have to reopen the lesson.
 *
 * Denials of one lesson close together share one budget of [delays], one delay per attempt, so a
 * source that keeps refusing is not asked again and again. A denial [settleMs] or more after the last
 * attempt means the refreshed link did play for a while, and starts a new budget.
 */
internal class LinkRefreshPolicy(
    private val delays:List<Long> = listOf(1_000L,4_000L),
    private val settleMs:Long = 60_000L,
) {
    private var id:String?=null
    private var used=0
    private var lastAttempt:Long?=null

    /**
     * The wait before the next automatic refresh of lesson [id], denied at [now] (elapsed realtime),
     * or null once its attempts are spent. Each non-null answer counts as one attempt.
     */
    fun next(id:String,now:Long):Long? {
        val last=lastAttempt
        if(id!=this.id || last==null || now-last>=settleMs) { this.id=id; used=0 }
        val wait=delays.getOrNull(used) ?: return null
        used++
        lastAttempt=now+wait
        return wait
    }

    /** Forgets the attempts: the learner opened a lesson again on their own. */
    fun reset() { id=null; used=0; lastAttempt=null }
}
