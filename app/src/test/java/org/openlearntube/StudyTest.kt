package org.openlearntube
import org.junit.Assert.*
import org.junit.Test
import java.time.*
class StudyTest {
    @Test fun twentyTtmlBoundaries() {
        val l=Transcript.parse("""<tt><p begin="2s" end="4s">B</p><p begin="00:00:01.000" dur="1500ms">A</p><p begin="4s" end="4s">bad</p><p begin="5s" end="6s"> </p><p begin="5s" end="5.5s"><span>C</span></p></tt>""")
        val times=listOf(0,1,998,999,1000,1001,1999,2000,2001,2499,2500,2501,3999,4000,4001,4999,5000,5499,5500,9000)
        val expected=listOf(null,null,null,null,"A","A","A","B","B","B","B","B","B",null,null,null,"C","C",null,null)
        assertEquals(expected,times.map{Transcript.active(l,it.toLong())?.text})
        val vi=listOf(Line(800,1100,"a"),Line(1100,2700,"b"))
        assertEquals("b",Transcript.translation(l.first(),vi)?.text);assertNull(Transcript.translation(l.last(),vi))
    }
    @Test fun neighboursAroundGaps() {
        val a=Line(1000,2000,"a");val b=Line(3000,4000,"b")
        val l=listOf(a,b)
        assertEquals(null to a,Transcript.around(l,0))
        assertEquals(null to b,Transcript.around(l,1500))
        assertEquals(a to b,Transcript.around(l,2000))
        assertEquals(a to b,Transcript.around(l,2500))
        assertEquals(b to null,Transcript.around(l,4000))
        assertEquals(null to null,Transcript.around(emptyList(),500))
    }
    @Test fun previousInAGapIsTheSentenceThatEndedLast() {
        // B sits inside A, so A is the line heard right before the gap.
        val a=Line(1000,5000,"a");val b=Line(2000,3000,"b");val c=Line(7000,8000,"c")
        assertEquals(a to c,Transcript.around(listOf(a,b,c),5500))
        // Equal ends pick the later entry, like Transcript.active.
        val d=Line(1500,5000,"d")
        assertEquals(d to c,Transcript.around(listOf(a,d,c),5500))
    }
    @Test fun rejectsXmlEntities(){assertThrows(IllegalArgumentException::class.java){Transcript.parse("<!DOCTYPE tt><tt/>")}}
    @Test fun remembersAndForgets(){
        val one=Schedule().answer(5);val two=one.answer(5);val three=two.answer(5)
        assertEquals(listOf(1,6,16,1),listOf(one.days,two.days,three.days,three.answer(2).days))
        assertEquals(0,three.answer(2).streak);assertEquals(1.3,(1..15).fold(three){s,_->s.answer(2)}.ease,0.0001)
        assertEquals(1,Schedule().answer(3).streak)
    }
    @Test fun localDayNotElapsed24h(){
        val a=ZonedDateTime.parse("2026-03-08T00:30:00-05:00[America/New_York]")
        assertEquals(23,Duration.between(a,a.plusDays(1)).toHours())
        assertEquals(1,a.plusDays(1).toLocalDate().toEpochDay()-a.toLocalDate().toEpochDay())
    }
    @Test fun unambiguousOnly(){
        fun c(w:String,g:String)=Card(source="s",title="t",start=0,end=1,sentence=w,lo=0,hi=w.length,gloss=g,createdDay=0)
        val a=c("train","tàu hỏa");val b=c("train","xe lửa");val missing=c("pick up","")
        assertTrue(quizChoices(a,listOf(a,b,missing)).isEmpty())
        assertTrue(quizChoices(missing,listOf(a,b)).isEmpty())
        assertEquals(setOf("tàu hỏa","vé","nước"),quizChoices(a,listOf(a,b,c("ticket","vé"),c("water","nước"))).toSet())
    }
    @Test fun bundledGlossPunctuationStillAllowsDisjointMeaningChoices() {
        fun card(w:String,g:String)=Card(source="s",title="t",start=0,end=1,sentence=w,lo=0,hi=w.length,gloss=g,createdDay=0)
        val target=card("ticket","Vé.")
        val train=card("train","Xe lửa.")
        val trainAlternate=card("train","Tàu hỏa.")
        val water=card("water","Nước.")
        val cat=card("cat","Con mèo.")
        val confused=card("apple","Quả táo, quả táo tây. [từ thế kỷ IX]")
        assertEquals(setOf(target.gloss,train.gloss,water.gloss),
            quizChoices(target,listOf(target,train,trainAlternate,water)).toSet())
        assertTrue(quizChoices(target,listOf(target,train,trainAlternate)).isEmpty())
        assertEquals(setOf(train.gloss,water.gloss,cat.gloss),
            quizChoices(train,listOf(train,water,cat)).toSet())
        for(gloss in listOf("", "vé hoặc nước.", "vé/lượt.", "vé..", "vé (nghĩa khác).")) {
            val unverified=target.copy(gloss=gloss)
            assertTrue(quizChoices(unverified,listOf(unverified,train,water)).isEmpty())
        }
        assertTrue(quizChoices(confused,listOf(confused,train,water)).isEmpty())
        val decomposed=target.copy(gloss="  Ve\u0301.  ")
        assertEquals(setOf(decomposed.gloss,train.gloss,water.gloss),
            quizChoices(decomposed,listOf(decomposed,train,water)).toSet())
    }
    @Test fun canonicalIds(){
        assertEquals("jNQXAC9IVRw",YoutubeSource.id("Watch: https://youtu.be/jNQXAC9IVRw?t=1"))
        assertNull(YoutubeSource.id("https://example.org/watch?v=jNQXAC9IVRw"))
    }

    @Test fun shareRecognizesStandaloneWrappedVideoLinks() {
        val id = "jNQXAC9IVRw"
        val watch = "https://www.youtube.com/watch?v=$id"
        val short = "https://youtu.be/$id"
        val different = "https://youtu.be/UF8uR6Z6KLc"
        assertEquals(id, YoutubeSource.id("Đọc: https://example.invalid/story\nXem: ($short). $different"))
        assertEquals(id, YoutubeSource.id("<$watch>"))
        assertEquals(id, YoutubeSource.id("\"$short\""))
        assertEquals(id, YoutubeSource.id("“$watch”"))
        assertEquals(id, YoutubeSource.id("‘$short’"))
        assertNull(YoutubeSource.id("(<$short)"))
        assertNull(YoutubeSource.id("https://example.invalid/?next=($watch)"))
        assertNull(YoutubeSource.id("(<https://youtube.com.example.invalid/watch?v=$id>)"))
        assertNull(YoutubeSource.id("https://youtu.be/not-a-video-id"))
    }

    @Test fun asciiSingleQuotedVideoLinkKeepsPriority() {
        assertEquals("jNQXAC9IVRw", YoutubeSource.id(
            "Xem: 'https://youtu.be/jNQXAC9IVRw'. https://youtu.be/UF8uR6Z6KLc"
        ))
        assertNull(YoutubeSource.id("'https://youtu.be/jNQXAC9IVRw"))
    }

    @Test fun mixedShareUsesFirstSupportedVideoLink() {
        val first = "jNQXAC9IVRw"
        val second = "UF8uR6Z6KLc"
        val watch = "https://www.youtube.com/watch?v=$first"
        val short = "https://youtu.be/$first?t=3"
        assertEquals(first, YoutubeSource.id("Article: https://example.invalid/story\nVideo: $watch"))
        assertEquals(first, YoutubeSource.id("Channel: https://youtube.com/@example\nWatch: $short"))
        assertEquals(first, YoutubeSource.id("https://youtu.be/not-a-video-id $short https://youtu.be/$second"))
        assertEquals(second, YoutubeSource.id("https://youtu.be/$second $watch"))
        assertEquals(first, YoutubeSource.id(first))
        assertNull(YoutubeSource.id("https://youtube.com.example.invalid/watch?v=$first"))
        assertNull(YoutubeSource.id("https://example.invalid/redirect?next=$watch"))
        assertNull(YoutubeSource.id("https://youtube.com@other.invalid/watch?v=$first"))
    }
}
