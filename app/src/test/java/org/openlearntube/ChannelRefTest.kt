package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.bind
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelRefTest {
    private val idChars=('0'..'9')+('A'..'Z')+('a'..'z')+'_'+'-'
    private val ids=Arb.list(Arb.element(idChars),22..22).map { "UC"+it.joinToString("") }
    private val handleChars=('0'..'9')+('a'..'z')+('A'..'Z')+'.'+'_'+'-'+'ệ'+'ă'
    private val handles=Arb.list(Arb.element(handleChars),3..30).map { it.joinToString("") }
        .map { h -> h.trimEnd('.',',',';',':','!','?').padEnd(3,'x') }
    private val hosts=Arb.element("https://www.youtube.com","https://youtube.com","https://m.youtube.com","http://www.youtube.com",
        "www.youtube.com","youtube.com","m.youtube.com","HTTPS://WWW.YOUTUBE.COM")
    private val tails=Arb.element("","/","/videos","/featured","?si=abc123","/videos?view=0&sort=dd","#about")
    private val wraps=Arb.element<(String)->String>({ it },{ "Xem kênh này: $it" },{ "($it)" },{ "\"$it\"" },{ "$it." },
        { "Kênh hay $it, học thử nhé!" },{ "https://example.com/x $it" })

    @Test fun knownFormsReadTheSameChannel() {
        val id="UCHaHD477h-FeBbVh9Sh7syA"
        for(text in listOf(id," $id ","https://www.youtube.com/channel/$id","https://m.youtube.com/channel/$id/videos",
            "youtube.com/channel/$id","Share: https://youtube.com/channel/$id?si=x")) assertEquals(text,ChannelRef.Id(id),ChannelRef.parse(text))
        for(text in listOf("@bbclearningenglish","https://www.youtube.com/@bbclearningenglish","https://www.youtube.com/@bbclearningenglish/videos",
            "https://youtube.com/@bbclearningenglish?si=Abc","m.youtube.com/@bbclearningenglish")) {
            assertEquals(text,ChannelRef.Handle("bbclearningenglish"),ChannelRef.parse(text))
        }
        assertEquals(ChannelRef.Legacy("c","BBCLearningEnglish"),ChannelRef.parse("https://www.youtube.com/c/BBCLearningEnglish/videos"))
        assertEquals(ChannelRef.Legacy("user","bbclearningenglish"),ChannelRef.parse("https://www.youtube.com/user/bbclearningenglish"))
        assertEquals("https://www.youtube.com/channel/$id",ChannelRef.Id(id).url)
        assertEquals("https://www.youtube.com/@abc",ChannelRef.Handle("abc").url)
    }

    @Test fun videosAndOtherSitesAreNotChannels() {
        for(text in listOf("","   ","bbclearningenglish","jNQXAC9IVRw","https://www.youtube.com/watch?v=jNQXAC9IVRw","https://youtu.be/jNQXAC9IVRw",
            "https://www.youtube.com/shorts/jNQXAC9IVRw","https://www.youtube.com/","https://www.youtube.com/channel/UCshort",
            "https://example.com/@bbclearningenglish","https://example.com/channel/UCHaHD477h-FeBbVh9Sh7syA","@ab","@has space",
            "https://notyoutube.com/@abc","https://www.youtube.com/playlist?list=PL123","UCHaHD477h-FeBbVh9Sh7syAX")) {
            assertNull(text,ChannelRef.parse(text))
        }
    }

    @Test fun everyLinkFormOfAnIdReadsThatId() { runBlocking {
        checkAll(PropTestConfig(seed=20261209),ids,hosts,tails,wraps) { id,host,tail,wrap ->
            assertEquals(ChannelRef.Id(id),ChannelRef.parse(wrap("$host/channel/$id$tail")))
            assertEquals(ChannelRef.Id(id),ChannelRef.parse(id))
        }
    } }

    @Test fun everyLinkFormOfAHandleReadsThatHandle() { runBlocking {
        checkAll(PropTestConfig(seed=20261209),handles,hosts,tails,wraps) { handle,host,tail,wrap ->
            assertEquals(ChannelRef.Handle(handle),ChannelRef.parse(wrap("$host/@$handle$tail")))
        }
    } }

    @Test fun arbitraryTextNeverThrowsAndOnlyYieldsWellFormedRefs() { runBlocking {
        val noise=Arb.bind(Arb.string(0..80),Arb.int(0..3)) { s,k -> when(k) { 0 -> s; 1 -> "@$s"; 2 -> "https://www.youtube.com/$s"; else -> "youtube.com/channel/$s" } }
        checkAll(PropTestConfig(seed=20261209,iterations=2000),noise) { text ->
            when(val ref=ChannelRef.parse(text)) {
                null -> {}
                is ChannelRef.Id -> assert(ChannelRef.id.matches(ref.id))
                is ChannelRef.Handle -> assert(ref.handle.length in 3..30 && ref.handle.none { it.isWhitespace() || it=='/' })
                is ChannelRef.Legacy -> assert(ref.kind in setOf("c","user") && ref.name.none { it.isWhitespace() || it=='/' })
            }
        }
    } }
}
