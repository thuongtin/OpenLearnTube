package org.openlearntube

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

/** The card the review page shows now: a due card, or a forgotten one shown again when [due] is null. */
data class ReviewTurn(val card:Long,val due:Due?) { val repeat get()=due==null }

/**
 * One review sitting on one [day]. A card graded below "Khó" comes back after the cards still
 * due, and keeps coming back until the learner recalls it; those repeats never reach the schedule,
 * which the first grade of the day already set. [count] numbers the turns of this sitting only, so
 * cards graded in an earlier sitting do not inflate the counter. [done] hides the due cards already
 * graded until Room reports their new schedule; a mark restored without its write is taken back by [reconciled].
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

    /**
     * Takes back [graded] for a due [turn] whose grade did not reach the database, so the card is due again and can be
     * graded once more. A forgotten card queued by that grade leaves the queue with it. A grade already taken back is
     * left alone, so the page and App may both report the same failure.
     */
    fun failed(turn:ReviewTurn)=if(turn.due!=null && turn.due !in done) this else copy(count=(count-1).coerceAtLeast(0),again=again-turn.card,done=turn.due?.let { done-it } ?: done)

    /**
     * Takes back each grade in [done] that this process never [sent] but that Room still reports [due]. Such a mark was
     * saved with the page while its write was in flight and the process died before the write committed, so the card
     * must be offered again instead of hidden for the rest of the day. A sent write is still in flight or has already
     * committed, and a committed grade bumps the revision, so its old mark no longer matches anything due.
     */
    fun reconciled(due:List<Due>,sent:Set<Due>):ReviewSession =
        done.filter { it !in sent && it in due }.fold(this) { s,d -> s.failed(ReviewTurn(d.id,d)) }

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

/**
 * Today's [ReviewSession], kept above the pages so Today can offer forgotten cards that are still to be recalled after
 * the learner leaves the review page.
 */
@Stable class ReviewSitting(start:ReviewSession) {
    private var kept by mutableStateOf(start)

    /** The sitting for [day]. One kept from an earlier day, for example restored after midnight, starts over. */
    fun on(day:Long):ReviewSession = kept.takeIf { it.day==day } ?: ReviewSession(day)

    fun update(day:Long,change:(ReviewSession)->ReviewSession) { kept=change(on(day)) }

    /**
     * Brings the sitting for [day] in line with Room. A grade restored from a process that died before writing it is
     * taken back (see [ReviewSession.reconciled]; [sent] holds the grades written by this process). A sitting with
     * nothing left ends, so the next card saved today counts from one again. It runs wherever the cards are observed:
     * a queued repeat whose card was deleted from Sổ từ ends the sitting even when the review page is not open.
     */
    fun settle(day:Long,due:List<Due>,known:Set<Long>,sent:Set<Due>) {
        val s=on(day).reconciled(due,sent)
        val next=if(s.count>0 && s.turn(due,known)==null) s.finished() else s
        if(next!=kept) kept=next
    }

    companion object {
        val saver=Saver<ReviewSitting,Any>(
            save={ with(ReviewSession.saver) { save(it.kept) } },
            restore={ v -> ReviewSession.saver.restore(v)?.let(::ReviewSitting) },
        )
    }
}
