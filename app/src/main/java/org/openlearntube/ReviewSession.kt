package org.openlearntube

import androidx.compose.runtime.saveable.listSaver

/** The card the review page shows now: a due card, or a forgotten one shown again when [due] is null. */
data class ReviewTurn(val card:Long,val due:Due?) { val repeat get()=due==null }

/**
 * One review sitting on one [day]. A card graded below "Khó" comes back after the cards still
 * due, and keeps coming back until the learner recalls it; those repeats never reach the schedule,
 * which the first grade of the day already set. [count] numbers the turns of this sitting only, so
 * cards graded in an earlier sitting do not inflate the counter. [done] hides the due cards already
 * graded until Room reports their new schedule.
 */
data class ReviewSession(
    val day:Long,
    val count:Int=0,
    val again:List<Long> = emptyList(),
    val done:Set<Due> = emptySet(),
) {
    private fun pending(due:List<Due>)=due.filter { it !in done }
    private fun repeats(due:List<Due>,known:Set<Long>)=pending(due).let { open -> again.filter { id -> id in known && open.none { it.id==id } } }

    /** The next turn, or null once nothing is due and every forgotten card has been recalled. */
    fun turn(due:List<Due>,known:Set<Long>):ReviewTurn? =
        pending(due).firstOrNull { it.id in known }?.let { ReviewTurn(it.id,it) }
            ?: repeats(due,known).firstOrNull()?.let { ReviewTurn(it,null) }

    /** The turns of this sitting: those already taken plus every card still to show. */
    fun total(due:List<Due>,known:Set<Long>)=count+pending(due).count { it.id in known }+repeats(due,known).size

    fun graded(turn:ReviewTurn,quality:Int):ReviewSession {
        val rest=again-turn.card
        return copy(count=count+1,again=if(quality<3) rest+turn.card else rest,done=turn.due?.let { done+it } ?: done)
    }

    /** Starts the count again for the next sitting, still hiding the cards graded in this one. */
    fun finished()=copy(count=0,again=emptyList())

    companion object {
        /** Flattens to day, count, the forgotten cards, then each graded card and its revision. */
        val saver=listSaver<ReviewSession,Long>(
            save={ s -> listOf(s.day,s.count.toLong(),s.again.size.toLong())+s.again+s.done.flatMap { listOf(it.id,it.revision.toLong()) } },
            restore={ v ->
                val n=v[2].toInt()
                ReviewSession(v[0],v[1].toInt(),v.subList(3,3+n).toList(),
                    v.drop(3+n).chunked(2).mapTo(mutableSetOf()) { (id,rev) -> Due(id,rev.toInt()) })
            },
        )
    }
}
