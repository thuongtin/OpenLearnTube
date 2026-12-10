package org.openlearntube

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** The bundled lexicon itself: forms reach their headword and context reorders real meanings. */
@RunWith(AndroidJUnit4::class) class DictionaryFormsTest {
    private val dictionary=Dictionary(ApplicationProvider.getApplicationContext<Context>())

    @Test fun formsShowTheirHeadwordMeaningAndPronunciation() {
        val rules=rankSenses(dictionary.lookup("rules"),null)
        assertTrue(rules.first().gloss.startsWith("Phép tắc"))
        assertTrue(rules.all { it.base=="rule" && it.relation=="dạng chia của rule" && it.ipa.isNotBlank() })
        assertEquals("provide",dictionary.lookup("provides").first().base)
        assertEquals("condition",dictionary.lookup("conditions").first().base)
        assertEquals("go",dictionary.lookup("went").first().base)
        // Cards saved with the pointer line keep the plural's own pronunciation.
        assertEquals("stɹiːts",cardIpaFor(dictionary.lookup("streets"),"Số nhiều của street"))
        // "running" keeps its own noun and adjective and gains the verb "run".
        val running=dictionary.lookup("running")
        assertNull(running.first().base)
        assertTrue(running.any { it.base=="run" && it.pos=="verb" })
        // A word that only looks like a form stays itself.
        assertTrue(dictionary.lookup("during").all { it.base==null })
    }

    @Test fun contextPutsTheEverydayMeaningFirst() {
        val clip="and they only communicate current conditions".split(' ')
        fun first(i:Int)=rankSenses(dictionary.lookup(clip[i]),expectedPos(clip,i)).first().gloss
        assertTrue(first(3).startsWith("Truyền"))
        assertTrue(first(4).startsWith("Hiện hành"))
        val communicate=rankSenses(dictionary.lookup("communicate"),null)
        assertTrue(communicate.takeLast(2).all { "thánh thể" in it.gloss })
    }

    @Test fun aDirectObjectChoosesTheMeaningThatTakesOne() {
        val clip="Grammar provides a system of rules".split(' ')
        val provides=rankSenses(dictionary.lookup(clip[1]),expectedPos(clip,1),complementAt(clip,1))
        assertEquals("Cung cấp, chu cấp; lo cái ăn, cái mặc cho.",provides.first().gloss)
        // Without an object, as in "provide for", the lexicon's own order stays.
        val providesFor="They provide for their family".split(' ')
        assertEquals("Chuẩn bị đầy đủ, dự phòng.",
            rankSenses(dictionary.lookup(providesFor[1]),expectedPos(providesFor,1),complementAt(providesFor,1)).first().gloss)
    }

    @Test fun optionalWordsPassivesAndTimePhrasesDoNotHideTheEverydayMeaning() {
        fun first(sentence:String,i:Int):String {
            val clip=sentence.split(' ')
            return rankSenses(dictionary.lookup(clip[i]),expectedPos(clip,i),complementAt(clip,i)).first().gloss
        }
        // "to wring [out] water" wrings water; "to be beset with cares" is passive; "every afternoon" says when.
        assertEquals("Vặn, vắt, bóp.",first("We wring the towel out",1))
        assertEquals("Bao vây, vây quanh (nghĩa đen) & (nghĩa bóng).",first("They beset the city",1))
        assertEquals("Nghỉ, nghỉ ngơi; ngủ.",first("I rest every afternoon",1))
        assertEquals("Bơi.",first("They swim every day",1))
        assertEquals("Cung cấp, chu cấp; lo cái ăn, cái mặc cho.",first("Grammar provides a system of rules",1))
    }

    @Test fun aMeaningIsOfferedOnceWhateverItsExamplesShow() {
        for(word in listOf("number","close","provide","rest")) {
            val repeats=dictionary.lookup(word).groupBy { it.copy(usage=emptySet()) }.filterValues { it.size>1 }
            assertTrue("$word ${repeats.keys.map { it.gloss }}",repeats.isEmpty())
        }
        assertEquals(1,dictionary.lookup("number").count { it.pos=="noun" && it.gloss=="Số." })
        assertEquals(1,dictionary.lookup("close").count { it.pos=="verb" && it.gloss=="Đóng, khép." })
    }

    @Test fun meaningsStartWithoutAStraySeparator() {
        // Lines such as "; (tôn giáo) (+ to) Chỉ định..." under provide lost the meaning before them.
        val provide=rankSenses(dictionary.lookup("provide"),null)
        assertTrue(provide.any { it.gloss.startsWith("(tôn giáo) (+ to) Chỉ định") })
        for(word in listOf("provide","absorbent","acceptor","affright","allowance","amphoteric"))
            assertTrue(word,dictionary.lookup(word).none { it.gloss.first() in " ;,:" })
    }

    @Test fun homographsAliasesAndSentenceIpaStayWithTheirOwnWord() {
        // "lain" is only the reclining "lie"; "Nói dối" belongs to the verb whose participle is "lied".
        val lain=rankSenses(dictionary.lookup("lain"),null)
        assertTrue(lain.first().gloss.startsWith("Nằm"))
        assertTrue(lain.none { "dối" in it.gloss })
        // And "lied" is only the deceiving "lie", although its bundled pointer names "lie" alone.
        val lied=rankSenses(dictionary.lookup("lied"),null)
        assertTrue(lied.any { "dối" in it.gloss })
        assertTrue(lied.none { it.gloss.startsWith("Nằm") || "hợp lệ" in it.gloss })
        // "2nd" is the ordinal adjective, never the unit of time or the verb "second".
        val second=rankSenses(dictionary.lookup("2nd"),null)
        assertTrue(second.first().gloss.startsWith("Thứ hai"))
        assertTrue(second.all { it.pos=="adj" })
        // "The phone rang" is the sounding "ring", not putting on a ring or cutting into rings.
        val rang=rankSenses(dictionary.lookup("rang"),null)
        assertTrue(rang.first().gloss.startsWith("Rung"))
        assertTrue(rang.none { "nhẫn" in it.gloss || "khoanh" in it.gloss || "Lượn" in it.gloss })
        // "She was born here": the birth meaning of "bear" alone.
        val born=dictionary.lookup("born")
        assertTrue(born.isNotEmpty() && born.all { it.base=="bear" && it.gloss.startsWith("Sinh") })
        // "tabby cat" is the cat, not the moth, the cloth or the gossip that "tabby" also means.
        val tabbyCat=dictionary.lookup("tabby cat")
        assertTrue(tabbyCat.isNotEmpty() && tabbyCat.none { it.base=="tabby" })
        // "acidness" points with "Xem acid" from a noun line, and keeps the sour adjective of "acid".
        assertTrue(dictionary.lookup("acidness").any { it.base=="acid" && it.pos=="adj" })
        // "organised" -> "organise" ("Xem organize") -> "organize", which holds the meanings.
        val organised=rankSenses(dictionary.lookup("organised"),null)
        assertTrue(organised.first().gloss.startsWith("Tổ chức"))
        assertTrue(organised.all { it.base=="organise" })
        // The sentence chip prints no IPA for "went" rather than the /ˈɡoʊ/ of "go".
        val went=dictionary.lookup("went")
        assertNull(spellingIpa(went))
        // Nor does a card saved with a meaning "went" borrows from "go".
        assertNull(cardIpaFor(went,rankSenses(went,null).first().gloss))
        assertEquals("stɹiːts",spellingIpa(dictionary.lookup("streets"))?.trim('/'))
    }

    @Test fun reviewedLookupsKeepTheirOwnSense() {
        // "She led the team" defaults to guiding, never to coating with lead.
        val clip="She led the team".split(' ')
        val led=rankSenses(dictionary.lookup("led"),expectedPos(clip,1))
        assertTrue(led.first().gloss.startsWith("Lãnh đạo"))
        assertTrue(led.none { "chì" in it.gloss })
        // "physics" is not a form of the verb "physic".
        assertTrue(dictionary.lookup("physics").none { it.base!=null || "thuốc" in it.gloss })
        // FAQ keeps its whole expansion and borrows nothing from "frequently".
        val faq=rankSenses(dictionary.lookup("faq"),null)
        assertTrue(faq.any { "Asked" in it.gloss })
        assertTrue(faq.none { it.base!=null })
        assertTrue(dictionary.lookup("asap").any { it.base=="as soon as possible" })
        // "Thank you. Water helps.": "you" belongs to the sentence before, so "Water" stays the noun.
        val cue="Thank you. Water helps."
        val spans=tokens.findAll(cue).map { it.range }.toList()
        val (words,i)=sentenceAround(cue,spans,2)
        assertEquals("Nước.",rankSenses(dictionary.lookup("Water"),expectedPos(words,i)).first().gloss)
        // "She comes home" and "She drinks tea" reach the verbs behind a rare meaning of the spelling,
        // which stays on offer.
        val comes=dictionary.lookup("comes")
        assertTrue(comes.any { it.base==null && "thần kinh" in it.gloss })
        assertTrue(rankSenses(comes,expectedPos("She comes home".split(' '),1)).first().gloss.startsWith("Đến, tới"))
        val drinks=dictionary.lookup("drinks")
        assertTrue(drinks.any { it.base==null && "rượu" in it.gloss })
        assertTrue(drinks.any { it.base=="drink" && it.pos=="verb" })
        assertEquals("verb",rankSenses(drinks,expectedPos("She drinks tea".split(' '),1)).first().pos)
        // "I did it" offers the meanings of "do", not the pointer line.
        val did=rankSenses(dictionary.lookup("did"),expectedPos("I did it".split(' '),1))
        assertEquals("do",did.first().base)
        assertTrue(did.none { "Biến thể" in it.gloss })
        // "Please… wait": the pause keeps "Please" in the sentence, so "wait" is the verb.
        val pause="Please… wait"
        val pauseSpans=tokens.findAll(pause).map { it.range }.toList()
        val (pauseWords,at)=sentenceAround(pause,pauseSpans,1)
        assertEquals("verb",rankSenses(dictionary.lookup("wait"),expectedPos(pauseWords,at)).first().pos)
    }
}
