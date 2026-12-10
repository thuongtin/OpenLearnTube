package org.openlearntube

import androidx.compose.runtime.saveable.SaverScope
import io.kotest.property.Arb
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewSessionTest {
    private val day=20_000L

    /** A stand-in for Room: grading a due card moves it to a later day, exactly as [StudyDao.grade] does. */
    private class Notebook(ids:List<Long>,val day:Long) {
        val schedule=ids.associateWith { Schedule() }.toMutableMap()
        val dueOn=ids.associateWith { day }.toMutableMap()
        val revision=ids.associateWith { 0 }.toMutableMap()
        var grades=0
        fun due()=dueOn.filterValues { it<=day }.keys.sorted().map { Due(it,revision.getValue(it)) }
        fun grade(d:Due,q:Int) {
            check(revision.getValue(d.id)==d.revision && dueOn.getValue(d.id)<=day)
            val n=schedule.getValue(d.id).answer(q)
            schedule[d.id]=n; dueOn[d.id]=day+n.days; revision[d.id]=d.revision+1; grades++
        }
    }

    @Test fun anEarlierSittingDoesNotInflateTheCounter() {
        // Four cards were graded earlier today; one card saved since then is the whole new sitting.
        val s=ReviewSession(day)
        val due=listOf(Due(9,0))
        assertEquals(ReviewTurn(9,Due(9,0)),s.turn(due,setOf(9)))
        assertEquals(0,s.count)
        assertEquals(1,s.total(due,setOf(9)))
    }

    @Test fun aForgottenCardComesBackAfterTheOtherDueCards() {
        val known=setOf(1L,2L)
        var s=ReviewSession(day)
        val first=s.turn(listOf(Due(1,0),Due(2,0)),known)!!
        s=s.graded(first,2)
        // Room has not reported the new schedule yet: the graded card must not be shown twice.
        assertEquals(ReviewTurn(2,Due(2,0)),s.turn(listOf(Due(1,0),Due(2,0)),known))
        assertEquals(3,s.total(listOf(Due(1,0),Due(2,0)),known))
        s=s.graded(s.turn(listOf(Due(2,0)),known)!!,5)
        val repeat=s.turn(emptyList(),known)!!
        assertEquals(ReviewTurn(1,null),repeat)
        assertTrue(repeat.repeat)
        assertEquals(2,s.count); assertEquals(3,s.total(emptyList(),known))
        s=s.graded(repeat,2)
        assertEquals(ReviewTurn(1,null),s.turn(emptyList(),known))
        s=s.graded(s.turn(emptyList(),known)!!,3)
        assertNull(s.turn(emptyList(),known))
        assertEquals(4,s.count)
        assertEquals(0,s.finished().count)
    }

    @Test fun aDeletedForgottenCardIsDropped() {
        val s=ReviewSession(day).graded(ReviewTurn(4,Due(4,0)),2)
        assertEquals(ReviewTurn(4,null),s.turn(emptyList(),setOf(4)))
        assertNull(s.turn(emptyList(),emptySet()))
        assertEquals(1,s.total(emptyList(),emptySet()))
    }

    @Test fun finishingKeepsGradedCardsHiddenUntilRoomCatchesUp() {
        val s=ReviewSession(day).graded(ReviewTurn(4,Due(4,0)),5).finished()
        assertNull(s.turn(listOf(Due(4,0)),setOf(4)))
        assertEquals(ReviewTurn(4,Due(4,1)),s.turn(listOf(Due(4,1)),setOf(4)))
    }

    /**
     * Any notebook and any grades: each due card is graded once in the schedule, the counter runs
     * from one to its total without skipping, and the sitting ends only after every forgotten card
     * has been recalled.
     */
    @Test fun sittingsCountEveryTurnAndLeaveTheScheduleToTheFirstGrade() { runBlocking {
        checkAll(400,Arb.set(Arb.long(1L..60L),1..8),Arb.list(Arb.element(2,3,5),0..30)) { ids,grades ->
            val book=Notebook(ids.toList(),day)
            var s=ReviewSession(day)
            val known=ids.toSet()
            val expected=ids.size+grades.size // generous bound; forced recall ends the sitting first
            val forgotten=mutableSetOf<Long>()
            val total0=s.total(book.due(),known)
            assertEquals(ids.size,total0)
            var turns=0
            var seen=book.due()
            while(true) {
                // Room may lag one grade behind: alternate between the stale and the fresh list.
                val due=if(turns%2==0) seen else book.due()
                val t=s.turn(due,known) ?: break
                val total=s.total(due,known)
                assertEquals(turns,s.count)
                assertTrue("turn ${s.count+1} of $total",s.count+1<=total)
                val q=grades.getOrNull(turns) ?: 5
                if(t.repeat) assertTrue(t.card in forgotten) else { assertFalse(t.card in forgotten); book.grade(t.due!!,q) }
                if(q<3) forgotten+=t.card else forgotten-=t.card
                seen=due
                s=s.graded(t,q)
                turns++
                assertTrue(turns<=expected+ids.size)
            }
            assertEquals(ids.size,book.grades)
            assertTrue(forgotten.isEmpty())
            assertEquals(turns,s.count)
            assertEquals(s.count,s.total(book.due(),known))
        }
    } }

    @Test fun saverRestoresTheSitting() { runBlocking {
        val scope=object:SaverScope { override fun canBeSaved(value:Any)=true }
        checkAll(200,Arb.int(0..40),Arb.list(Arb.long(1L..99L),0..6),Arb.list(Arb.long(1L..99L),0..6)) { count,again,done ->
            val s=ReviewSession(day,count,again.distinct(),done.mapIndexedTo(mutableSetOf()) { i,id -> Due(id,i) })
            val saved=with(ReviewSession.saver) { scope.save(s) }!!
            assertEquals(s,ReviewSession.saver.restore(saved))
        }
    } }

    @Test fun anUnsavedGradeLeavesTheCardDueAgain() {
        val due=listOf(Due(1,0),Due(2,0))
        val turn=checkNotNull(ReviewSession(day).turn(due,setOf(1,2)))
        val graded=ReviewSession(day).graded(turn,2)
        assertEquals(2L,graded.turn(due,setOf(1,2))?.card)
        val back=graded.failed(turn)
        assertEquals(ReviewSession(day),back)
        assertEquals(turn,back.turn(due,setOf(1,2)))
        // Grading it again once storage works queues the repeat as before.
        assertEquals(graded,back.graded(turn,2))
    }

    @Test fun aSittingKeptOverMidnightStartsOver() {
        val turn=ReviewTurn(1,Due(1,0))
        val sitting=ReviewSitting(ReviewSession(day))
        sitting.update(day) { it.graded(turn,2) }
        assertEquals(1,sitting.on(day).count)
        assertEquals(listOf(1L),sitting.on(day).again)
        assertEquals(ReviewSession(day+1),sitting.on(day+1))
        val scope=SaverScope { true }
        val restored=ReviewSitting.saver.restore(with(ReviewSitting.saver) { scope.save(sitting) }!!)!!
        assertEquals(sitting.on(day),restored.on(day))
        // Restored the next day, yesterday's count and repeats are gone.
        assertEquals(ReviewSession(day+1),restored.on(day+1))
        restored.update(day+1) { it.graded(ReviewTurn(2,Due(2,3)),5) }
        assertEquals(ReviewSession(day+1,1,emptyList(),setOf(Due(2,3))),restored.on(day+1))
    }

    @Test fun aSittingEndsWhenItsForgottenCardIsDeleted() {
        val sitting=ReviewSitting(ReviewSession(day))
        sitting.update(day) { it.graded(ReviewTurn(1,Due(1,0)),2) }
        // Still owed while the card exists, even with nothing due in Room.
        sitting.settle(day,emptyList(),setOf(1),emptySet())
        assertEquals(1,sitting.on(day).count)
        // Deleted from Sổ từ: nothing is left, so the next saved card starts a sitting at one.
        sitting.settle(day,emptyList(),emptySet(),emptySet())
        assertEquals(0,sitting.on(day).count)
        assertEquals(emptyList<Long>(),sitting.on(day).again)
        assertEquals(1,sitting.on(day).total(listOf(Due(2,0)),setOf(2)))
    }

    @Test fun settlingLeavesAnUnstartedOrOpenSittingAlone() {
        val sitting=ReviewSitting(ReviewSession(day))
        sitting.settle(day,emptyList(),emptySet(),emptySet())
        assertEquals(ReviewSession(day),sitting.on(day))
        sitting.update(day) { it.graded(ReviewTurn(1,Due(1,0)),5) }
        val open=sitting.on(day)
        sitting.settle(day,listOf(Due(1,0),Due(2,0)),setOf(1,2),setOf(Due(1,0)))
        assertEquals(open,sitting.on(day))
    }

    @Test fun aRestoredGradeThatNeverReachedRoomIsOfferedAgain() {
        val graded=ReviewSession(day).graded(ReviewTurn(1,Due(1,4)),2).graded(ReviewTurn(2,Due(2,0)),5)
        val due=listOf(Due(1,4),Due(3,0))
        // Card 1 is still due at the graded revision and this process never sent its grade: the write was lost.
        val back=graded.reconciled(due,emptySet())
        assertEquals(ReviewSession(day,1,emptyList(),setOf(Due(2,0))),back)
        assertEquals(ReviewTurn(1,Due(1,4)),back.turn(due,setOf(1,2,3)))
        // A grade sent by this process is in flight or committed, so its mark stays.
        assertEquals(graded,graded.reconciled(due,setOf(Due(1,4))))
        // Once Room reports the new revision, nothing is taken back.
        assertEquals(graded,graded.reconciled(listOf(Due(1,5),Due(3,0)),emptySet()))
    }

    @Test fun reconcilingNeverTakesBackACommittedOrSentGrade() { runBlocking {
        val grade=Arb.list(Arb.element(2,3,5),1..8)
        // Any subset of the eight ids, the full set included: Arb.set over eight values gives up on
        // size eight now and then, after 80 draws that add nothing new.
        val subset=Arb.list(Arb.boolean(),8..8).map { flags -> flags.indices.filter { flags[it] }.map { it+1L }.toSet() }
        checkAll(grade,Arb.int(0..3),subset) { qs,rev,stillDue ->
            val turns=qs.mapIndexed { i,q -> ReviewTurn(i+1L,Due(i+1L,rev)) to q }
            val s=turns.fold(ReviewSession(day)) { acc,(t,q) -> acc.graded(t,q) }
            val due=stillDue.map { Due(it,rev) }
            assertEquals(s,s.reconciled(due,s.done))
            val r=s.reconciled(due,emptySet())
            assertEquals(s.done.filterNot { it in due }.toSet(),r.done)
            assertEquals(s.count-s.done.count { it in due },r.count)
            assertTrue(r.again.none { id -> due.any { it.id==id } })
        }
    } }

    @Test fun settlingOffersARestoredUnwrittenGradeAgain() {
        val sitting=ReviewSitting(ReviewSession(day,1,listOf(1L),setOf(Due(1,0))))
        sitting.settle(day,listOf(Due(1,0)),setOf(1),emptySet())
        assertEquals(ReviewSession(day),sitting.on(day))
        assertEquals(ReviewTurn(1,Due(1,0)),sitting.on(day).turn(listOf(Due(1,0)),setOf(1)))
    }

    @Test fun aWriteThatFailsAfterRecreationReachesTheRestoredSitting() {
        val d=Due(1,2)
        // A second due card keeps the sitting open.
        val due=listOf(d,Due(2,0))
        val sent=mutableSetOf(d)
        val old=ReviewSitting(ReviewSession(day))
        old.update(day) { it.graded(ReviewTurn(1,d),5) }
        // The activity is recreated while the write runs: App now holds a sitting restored from the saved state.
        val scope=SaverScope { true }
        val restored=ReviewSitting.saver.restore(with(ReviewSitting.saver) { scope.save(old) }!!)!!
        restored.settle(day,due,setOf(1,2),sent)
        assertEquals(old.on(day),restored.on(day))
        // The write fails: the page rolls back the sitting it captured and leaves the sent grades.
        old.update(day) { it.failed(ReviewTurn(1,d)) }
        sent-=d
        restored.settle(day,due,setOf(1,2),sent)
        assertEquals(ReviewSession(day),restored.on(day))
        assertEquals(ReviewTurn(1,d),restored.on(day).turn(due,setOf(1,2)))
    }

    @Test fun takingAGradeBackTwiceTakesItBackOnce() { runBlocking {
        checkAll(Arb.list(Arb.element(2,3,5),1..6),Arb.int(0..5)) { qs,pick ->
            val turns=qs.mapIndexed { i,q -> ReviewTurn(i+1L,Due(i+1L,0)) to q }
            val s=turns.fold(ReviewSession(day)) { acc,(t,q) -> acc.graded(t,q) }
            val t=turns[pick%turns.size].first
            assertEquals(s.failed(t),s.failed(t).failed(t))
            assertEquals(s.failed(t),s.failed(t).reconciled(listOf(t.due!!),emptySet()))
        }
    } }
}
