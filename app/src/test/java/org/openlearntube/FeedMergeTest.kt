package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedMergeTest {
    // A small ID space makes overlaps between the cache, the page and other channels common.
    // A missing date (0) is always approximate, as the source reports it.
    private val ids=Arb.element((0 until 30).map { "video${it.toString().padStart(6,'0')}" })
    private val captions=Arb.enum<CaptionState>()
    private val listed=Arb.bind(ids,Arb.long(0L..1_000L),Arb.boolean(),captions,Arb.long(-1L..900L)) { id,at,approx,cc,seconds ->
        ListedVideo(id,"title $id",seconds,at,approx || at==FeedMerge.MISSING,cc)
    }
    private val cached=Arb.bind(ids,Arb.long(0L..1_000L),Arb.boolean(),captions,Arb.long(0L..50L)) { id,at,approx,cc,seen ->
        FeedVideo(id,"mine","old $id",60,at,approx || at==FeedMerge.MISSING,cc.code,seen)
    }

    @Test fun exactDatesWinAndApproximateDatesStayPut() {
        val old=FeedVideo("a","mine","A",60,500,true,CaptionState.EN_AUTO.code,1)
        assertEquals(700L to false,FeedMerge.published(old,ListedVideo("a","A",60,700,false)))
        assertEquals(500L to true,FeedMerge.published(old,ListedVideo("a","A",60,300,true)))
        val exact=old.copy(approximate=false)
        assertEquals(500L to false,FeedMerge.published(exact,ListedVideo("a","A",60,900,true)))
        val merged=FeedMerge.merge("mine",listOf(old),listOf(ListedVideo("a","A new",-1,300,true)),emptySet(),now=9)
        assertEquals(listOf(old.copy(title="A new")),merged)
    }

    @Test fun captionKnowledgeNeverReturnsToUnknown() {
        for(old in CaptionState.entries) for(fresh in CaptionState.entries) {
            val next=FeedMerge.captions(old,fresh)
            if(fresh==CaptionState.UNKNOWN) assertEquals(old,next) else assertEquals(fresh,next)
        }
    }

    @Test fun approximateTimesKeepTheListingOrder() {
        val page=listOf(ListedVideo("a","A",1,100,true),ListedVideo("b","B",1,100,true),ListedVideo("c","C",1,120,true),ListedVideo("d","D",1,50,false))
        assertEquals(listOf(100L,99L,98L,50L),FeedMerge.ordered(page).map { it.published })
    }

    @Test fun missingDatesNeitherBoundNorReplaceKnownDates() {
        val page=listOf(ListedVideo("a","A",1,100,true),ListedVideo("b","B",1,0,true),ListedVideo("c","C",1,90,true),ListedVideo("d","D",1,95,true))
        assertEquals(listOf(100L,0L,90L,89L),FeedMerge.ordered(page).map { it.published })
        val known=FeedVideo("a","mine","A",60,500,true,CaptionState.UNKNOWN.code,1)
        assertEquals(500L to true,FeedMerge.published(known,ListedVideo("a","A",60,0,true)))
        assertEquals(500L to false,FeedMerge.published(known.copy(approximate=false),ListedVideo("a","A",60,0,true)))
        val missing=known.copy(published=0)
        assertEquals(300L to true,FeedMerge.published(missing,ListedVideo("a","A",60,300,true)))
        assertEquals(300L to false,FeedMerge.published(missing,ListedVideo("a","A",60,300,false)))
    }

    @Test fun orderedNeverInventsOrLosesDates() { runBlocking {
        checkAll(PropTestConfig(seed=20261210,iterations=1000),Arb.list(listed,0..25)) { page ->
            val out=FeedMerge.ordered(page)
            assertEquals(page.map { it.id },out.map { it.id })
            for((v,o) in page.zip(out)) {
                // Missing and exact dates are untouched; a known date never becomes missing.
                if(v.published<=FeedMerge.MISSING || !v.approximate) assertEquals(v,o)
                else assertTrue(o.published>FeedMerge.MISSING && o.published<=v.published)
            }
            // Known approximate dates follow the listing order.
            val known=out.filter { it.published>FeedMerge.MISSING }
            for((a,b) in known.zipWithNext()) if(b.approximate) assertTrue(b.published<a.published || b.published==FeedMerge.MISSING+1)
        }
    } }

    @Test fun mergeInvariants() { runBlocking {
        checkAll(PropTestConfig(seed=20261209,iterations=1500),Arb.list(cached,0..20),Arb.list(listed,0..25),Arb.set(ids,0..6),Arb.int(0..15)) { old0,page,elsewhere,keep ->
            val old=old0.distinctBy { it.id }.filter { it.id !in elsewhere }
            val merged=FeedMerge.merge("mine",old,page,elsewhere,now=99,keep=keep)
            val oldById=old.associateBy { it.id }
            val listedOnce=page.filter { it.id !in elsewhere }.distinctBy { it.id }
            val firstListed=listedOnce.associateBy { it.id }
            // No duplicates, never a video owned by another channel, at most [keep] rows, newest first.
            assertEquals(merged.size,merged.map { it.id }.toSet().size)
            assertTrue(merged.none { it.id in elsewhere })
            assertTrue(merged.size<=keep)
            assertEquals(merged.sortedByDescending { it.published },merged)
            assertTrue(merged.all { it.channel=="mine" })
            for(row in merged) {
                val before=oldById[row.id]
                val fresh=firstListed[row.id]
                assertTrue(before!=null || fresh!=null)
                if(before!=null) {
                    // What was known stays known.
                    if(CaptionState.of(before.captions)!=CaptionState.UNKNOWN) assertFalse(CaptionState.of(row.captions)==CaptionState.UNKNOWN)
                    if(!before.approximate) assertFalse(row.approximate)
                    assertEquals(before.seen,row.seen)
                } else assertEquals(99L-listedOnce.indexOfFirst { it.id==row.id },row.seen)
                if(fresh!=null && !fresh.approximate && fresh.published>FeedMerge.MISSING) assertEquals(fresh.published,row.published)
                // A known date is never lost to a listing without one.
                if(before!=null && before.published>FeedMerge.MISSING) assertTrue(row.published>FeedMerge.MISSING)
                if(fresh!=null && fresh.captions!=CaptionState.UNKNOWN) assertEquals(fresh.captions.code,row.captions)
            }
            // Only the oldest rows are dropped: every kept row is at least as new as any dropped one.
            val everything=FeedMerge.merge("mine",old,page,elsewhere,now=99,keep=Int.MAX_VALUE)
            assertEquals(everything.take(keep),merged)
            assertEquals((oldById.keys+firstListed.keys),everything.map { it.id }.toSet())
        }
    } }

    @Test fun mergingTheSamePageTwiceChangesNothing() { runBlocking {
        checkAll(PropTestConfig(seed=20261209),Arb.list(cached,0..20),Arb.list(listed,0..25)) { old0,page ->
            val once=FeedMerge.merge("mine",old0.distinctBy { it.id },page,emptySet(),now=99)
            assertEquals(once,FeedMerge.merge("mine",once,page,emptySet(),now=200))
        }
    } }

    @Test fun undatedUploadsKeepTheirPlacesAcrossRefreshes() {
        val dated=(1..59).map { ListedVideo("d$it","D$it",60,1_000L-it,false) }
        val page=dated+listOf(ListedVideo("z","Z",60,FeedMerge.MISSING,true),ListedVideo("a","A",60,FeedMerge.MISSING,true))
        var rows=FeedMerge.merge("mine",emptyList(),page,emptySet(),now=1_000)
        val kept=rows.map { it.id }.toSet()
        assertTrue("z" in kept && "a" !in kept)
        for(now in listOf(2_000L,3_000L,4_000L)) {
            rows=FeedMerge.merge("mine",rows,page,emptySet(),now=now)
            assertEquals(kept,rows.map { it.id }.toSet())
        }
        // The stored order (published, then seen) matches the listing for rows first seen together.
        val both=FeedMerge.merge("mine",emptyList(),page,emptySet(),now=1_000,keep=Int.MAX_VALUE)
        assertEquals(listOf("z","a"),both.sortedWith(FeedMerge.newestFirst).takeLast(2).map { it.id })
    }

    @Test fun overCapacityRefreshesKeepTheSameRows() { runBlocking {
        checkAll(PropTestConfig(seed=20261211,iterations=1000),Arb.list(listed,0..25),Arb.int(0..15)) { page,keep ->
            var rows=FeedMerge.merge("mine",emptyList(),page,emptySet(),now=99,keep=keep)
            val kept=rows.map { it.id }.toSet()
            for(now in listOf(200L,300L)) {
                rows=FeedMerge.merge("mine",rows,page,emptySet(),now=now,keep=keep)
                assertEquals(kept,rows.map { it.id }.toSet())
            }
        }
    } }

    @Test fun anyCacheSettlesAfterOneRefresh() { runBlocking {
        checkAll(PropTestConfig(seed=20261212,iterations=1000),Arb.list(cached,0..20),Arb.list(listed,0..25),Arb.int(0..15)) { old0,page,keep ->
            val once=FeedMerge.merge("mine",old0.distinctBy { it.id },page,emptySet(),now=99,keep=keep)
            val twice=FeedMerge.merge("mine",once,page,emptySet(),now=200,keep=keep)
            val thrice=FeedMerge.merge("mine",twice,page,emptySet(),now=300,keep=keep)
            assertEquals(twice.map { it.id }.toSet(),thrice.map { it.id }.toSet())
        }
    } }

    @Test fun marksPreferStudiedOverOpened() {
        assertEquals(StudyMark.STUDIED,studyMark("a",setOf("a"),setOf("a")))
        assertEquals(StudyMark.OPENED,studyMark("a",setOf("a"),emptySet()))
        assertEquals(StudyMark.NONE,studyMark("a",setOf("b"),setOf("c")))
    }
}
