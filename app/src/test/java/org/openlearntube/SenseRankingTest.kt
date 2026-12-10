package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SenseRankingTest {
    private fun s(pos:String,gloss:String,ipa:String="",tags:List<String> = emptyList(),entry:Int=0)=Sense(pos,gloss,ipa,"","",tags,entry)

    // A small lexicon in the bundled shape: forms point at headwords, which hold the meanings.
    private val lexicon=mapOf(
        "rule" to listOf(s("noun","Phép tắc, quy tắc, nguyên tắc.","/ɹuːl/"),s("verb","Cai trị, trị vì.","/ɹuːl/")),
        "rules" to listOf(s("verb","Động từ chia ở ngôi thứ ba số ít của rule")),
        "provide" to listOf(s("verb","Cung cấp, chu cấp.","/pɹəˈvaɪd/")),
        "provides" to listOf(s("verb","Dạng trần thuật hiện tại đơn ở ngôi thứ ba số ít của provide")),
        "condition" to listOf(s("noun","Điều kiện.","/kənˈdɪʃən/"),s("verb","Quy định, tùy thuộc vào.")),
        "run" to listOf(s("noun","Sự chạy.","/ɹʌn/"),s("verb","Chạy.","/ɹʌn/")),
        "running" to listOf(s("noun","Cuộc chạy đua."),s("adj","Đang chạy.")),
        "go" to listOf(s("noun","Sự đi."),s("verb","Đi.","/ɡoʊ/")),
        "good" to listOf(s("adj","Tốt.","/ɡʊd/"),s("noun","Điều thiện.")),
        "during" to listOf(s("prep","Trong lúc.")),
        "interesting" to listOf(s("verb","phân từ hiện tại của interest"),s("adj","Thú vị.")),
        "orphaned" to listOf(s("verb","Quá khứ và phân từ quá khứ của nosuchword")),
        "read" to listOf(s("verb","Đọc.","/ɹiːd/"),s("verb","Xem lesson")),
        "lesson" to listOf(s("noun","Bài học.","/ˈlɛsən/"),s("verb","Dạy, ra bài cho (ai).")),
        "colour" to listOf(s("noun","Xem color")),
        "color" to listOf(s("noun","Màu sắc.","/ˈkʌlɚ/")),
        "women" to listOf(s("noun","Đàn bà, phụ nữ.","/ˈwɪm.ɛn/")),
        // Two verbs share the spelling "lie", as in the bundled lexicon; only the second has "lay" and "lain".
        "lie" to listOf(s("noun","Sự nói dối.","/ˈlɑɪ/",entry=0),s("verb","Nói dối; lừa dối.","/ˈlɑɪ/",entry=1),
            s("verb","Nằm, nằm nghỉ.","/ˈlɑɪ/",entry=2),s("verb","Được coi là hợp lệ.","/ˈlɑɪ/",entry=2)),
        "lied" to listOf(s("verb","Quá khứ và phân từ quá khứ của lie",entry=0),s("noun","Bài ca, bài thơ (Đức).",entry=1)),
        "organised" to listOf(s("verb","Quá khứ và phân từ quá khứ của organise")),
        "organise" to listOf(s("verb","Xem organize")),
        "organize" to listOf(s("verb","Tổ chức, cấu tạo, thiết lập."),s("verb","Thành tổ chức.",entry=1)),
        "looped" to listOf(s("verb","Quá khứ và phân từ quá khứ của loopa")),
        "loopa" to listOf(s("verb","Xem loopb")),
        "loopb" to listOf(s("verb","Cách viết khác của loopa")),
        "woman" to listOf(s("noun","Đàn bà, phụ nữ.","/ˈwʊ.mən/"),s("noun","Vợ, người yêu.","/ˈwʊ.mən/")),
        // Two verbs "lead" as in the bundled lexicon: coating with the metal, and guiding, whose past is "led".
        "lead" to listOf(s("noun","Chì.",entry=0),s("verb","Buộc chì; đổ chì; bọc chì; lợp chì.",entry=2),s("verb","Đặt thành cỡ.",entry=2),
            s("noun","Sự lãnh đạo.",entry=3),s("verb","Lãnh đạo, dẫn đường.",entry=4)),
        "physics" to listOf(s("noun","Vật lý học.")),
        "physic" to listOf(s("noun","Thuốc.",entry=0),s("verb","Cho thuốc (người bệnh).",entry=1)),
        "faq" to listOf(s("abbrev","Viết tắt của Frequently (“thường xuyên”) + Asked (“hỏi”) + Questions (“câu hỏi”)."),
            s("unknown","Câu hỏi thường gặp",entry=1)),
        "frequently" to listOf(s("adv","Thường xuyên.")),
        "asap" to listOf(s("abbrev","Dạng viết tắt của as soon as possible (“càng sớm càng tốt”)")),
        "as soon as possible" to listOf(s("adv","Sớm nhất có thể, càng sớm càng tốt.")),
        // Common verb forms whose spelling holds only a rare meaning of its own.
        "comes" to listOf(s("noun","Mạch máu chạy dọc dây thần kinh.")),
        "come" to listOf(s("verb","Đến, tới, đi đến, đi tới, đi lại.","/kʌm/")),
        "drinks" to listOf(s("adj","Liên quan đến rượu.")),
        "drink" to listOf(s("noun","Đồ uống, thức uống.","/dɹɪŋk/"),s("verb","Uống.","/dɹɪŋk/",entry=1)),
        // The bundled pointer for "did" runs the lexicon's category name on after its note.
        "did" to listOf(s("verb","Quá khứ của do (nghĩa là “làm, thực hiện”)Biến thể hình thái động từ tiếng Anh")),
        "do" to listOf(s("verb","Làm, thực hiện.","/duː/")),
        "wait" to listOf(s("noun","Sự chờ đợi.","/weɪt/"),s("verb","Chờ, đợi.","/weɪt/",entry=1)),
        // An abbreviation filed under one part of speech, for a headword that has several.
        "2nd" to listOf(s("adj","Dạng viết tắt của second.")),
        "second" to listOf(s("adj","Thứ hai, thứ nhì.",entry=0),s("noun","Giây (1/60 phút).",entry=1),
            s("verb","Tán thành (một đề nghị).",entry=2)),
        // The bundled "ring" verbs: putting on a ring, circling upwards, and sounding, whose past is "rang".
        "ring" to listOf(s("noun","Cái nhẫn.",entry=0),s("verb","Đeo nhẫn cho (ai), đeo vòng cho (ai).",entry=1),
            s("verb","Đánh đai (thùng).",entry=1),s("verb","Lượn vòng bay lên (chim ưng... ).",entry=2),
            s("noun","Tiếng chuông điện thoại; sự gọi dây nói.",entry=3),s("verb","Rung, reo, kêu keng keng (chuông).",entry=4),
            s("verb","Rung chuông báo hiệu.",entry=5)),
        // The bundled "bear" files carrying, enduring and giving birth in one verb entry.
        "bear" to listOf(s("verb","Mang, cầm, vác, đội, đeo, ôm.",entry=0),s("verb","Chịu, chịu đựng.",entry=0),
            s("verb","Sinh, sinh sản, sinh lợi.",entry=0),s("noun","Con gấu.",entry=1)),
        // A cross-reference filed as a noun, to a headword whose relevant meaning is an adjective.
        "acidness" to listOf(s("noun","Xem acid")),
        "acid" to listOf(s("noun","Axit.",entry=0),s("adj","Chua.",entry=1)),
        // The bundled "drum" lists one verb meaning in two entries, each with its own examples.
        "drum" to listOf(Sense("verb","Gõ gõ, đập đập.","","","",emptyList(),0,setOf(Complement("on"))),
            Sense("verb","Gõ gõ, đập đập.","","","",emptyList(),1,setOf(Complement.OBJECT))),
        "drummed" to listOf(s("verb","Quá khứ và phân từ quá khứ của drum")),
        "beat" to listOf(Sense("verb","Đánh.","","","",emptyList(),0,setOf(Complement("on"))),s("verb","Đánh.",entry=1)),
        "beaten" to listOf(s("verb","Phân từ quá khứ của beat")),
    )
    private fun fetch(w:String)=lexicon[w].orEmpty()
    // What the lookup panel offers: resolved pointer lines stay out of it.
    private fun offered(w:String)=resolveSenses(w,::fetch).filterNot { it.pointer }

    @Test fun aHeadwordMeaningListedTwicePoolsItsUsage() {
        // "drummed the table" must not see "Gõ gõ, đập đập" as a meaning that never takes an object.
        val drummed=offered("drummed").single()
        assertEquals(setOf(Complement("on"),Complement.OBJECT),drummed.usage)
        assertFalse(drummed.unfitFor(Complement.OBJECT))
        // A repeat with no examples leaves the meaning without evidence, so it is never put later.
        assertEquals(emptySet<Complement>(),offered("beaten").single().usage)
    }

    @Test fun pointerFormsShowTheirHeadwordWithPronunciation() {
        val rules=offered("rules")
        assertEquals(listOf("Phép tắc, quy tắc, nguyên tắc.","Cai trị, trị vì."),rules.map { it.gloss })
        assertTrue(rules.all { it.base=="rule" && it.relation=="dạng chia của rule" && it.ipa=="/ɹuːl/" })
        val provides=offered("Provides")
        assertEquals(listOf("Cung cấp, chu cấp."),provides.map { it.gloss })
        assertEquals("dạng chia của provide",provides.single().relation)
        // The pointer line itself stays last, so a card saved with it still finds its pronunciation.
        val kept=resolveSenses("rules",::fetch).last()
        assertTrue(kept.pointer)
        assertEquals("Động từ chia ở ngôi thứ ba số ít của rule",kept.gloss)
        assertEquals(listOf("Cai trị, trị vì."),rankSenses(resolveSenses("rules",::fetch),listOf("verb")).take(1).map { it.gloss })
        assertTrue(rankSenses(resolveSenses("rules",::fetch),null).none { it.pointer })
    }

    @Test fun regularFormsWithoutAnEntryBorrowTheirHeadword() {
        val conditions=resolveSenses("conditions",::fetch)
        assertEquals(setOf("condition"),conditions.map { it.base }.toSet())
        assertTrue(conditions.any { it.gloss=="Điều kiện." && it.ipa=="/kənˈdɪʃən/" })
        // "running" keeps its own noun and adjective and gains only the verb it lacks.
        val running=resolveSenses("running",::fetch)
        assertEquals(listOf("Cuộc chạy đua.","Đang chạy.","Chạy."),running.map { it.gloss })
        assertEquals("dạng chia của run",running.last().relation)
        // "during" is no form of "dure": nothing exists to borrow, so it keeps its own meaning only.
        assertEquals(listOf("Trong lúc."),resolveSenses("during",::fetch).map { it.gloss })
    }

    @Test fun irregularFormsTakeOnlyTheFittingPartOfSpeech() {
        val went=offered("went")
        assertEquals(listOf("Đi."),went.map { it.gloss })
        assertEquals("dạng chia của go",went.single().relation)
        assertEquals(listOf("Tốt."),offered("better").map { it.gloss })
    }

    @Test fun crossReferencesBesideOwnMeaningsBorrowNothing() {
        // "Xem lesson" under "read" points elsewhere; "read" does not mean "lesson".
        assertEquals(listOf("Đọc.","Xem lesson"),resolveSenses("read",::fetch).map { it.gloss })
        assertTrue(resolveSenses("read",::fetch).none { it.base!=null || it.pointer })
        // A spelling that is only a pointer is an alias and takes its headword's meanings.
        assertEquals(listOf("Màu sắc."),offered("colour").map { it.gloss })
        assertEquals("xem color",offered("colour").single().relation)
    }

    @Test fun borrowedMeaningsNeverRepeatTheSpellingsOwn() {
        val women=offered("women")
        assertEquals(listOf("Đàn bà, phụ nữ.","Vợ, người yêu."),women.map { it.gloss })
        // The shared meaning keeps the spelling's own pronunciation, so a saved card finds one IPA.
        assertEquals("/ˈwɪm.ɛn/",women.first().ipa)
        assertEquals("số nhiều của woman",women.last().relation)
    }

    @Test fun pointersWithoutAHeadwordStay() {
        assertEquals(listOf("Quá khứ và phân từ quá khứ của nosuchword"),resolveSenses("orphaned",::fetch).map { it.gloss })
        // "interesting" keeps its adjective; the missing headword leaves its pointer as written.
        assertEquals(listOf("Thú vị.","phân từ hiện tại của interest"),resolveSenses("interesting",::fetch).map { it.gloss })
        assertTrue(resolveSenses("zzzz",::fetch).isEmpty())
    }

    @Test fun marginalSensesAreRecognised() {
        assertTrue(marginal("Ban thánh thể (cho ai).",emptyList()))
        assertTrue(marginal("Kinh thánh.",emptyList()))
        assertTrue(marginal("(từ cổ, nghĩa cổ) Lời nói.",emptyList()))
        assertTrue(marginal("(thơ ca) Ánh sáng.",emptyList()))
        assertTrue(marginal("Lời nói.",listOf("archaic")))
        assertFalse(marginal("Truyền đạt, thông tin.",emptyList()))
        assertFalse(marginal("Thước (có) chia độ (của thợ mộc).",emptyList()))
        assertFalse(marginal("(nghĩa bóng) Sợi chỉ.",emptyList()))
    }

    private fun pos(sentence:String,word:String):List<String>? {
        val words=sentence.split(' ')
        return expectedPos(words,words.indexOf(word))
    }

    @Test fun nearbyWordsSuggestThePartOfSpeech() {
        val clip="and they only communicate current conditions"
        assertEquals("verb",pos(clip,"communicate")!!.first())
        assertEquals("adj",pos(clip,"current")!!.first())
        assertEquals("noun",pos("we follow the rules",  "rules")!!.first())
        assertEquals("verb",pos("I want to book a table","book")!!.first())
        assertEquals("verb",pos("I book flights online","book")!!.first())
        assertEquals("noun",pos("read the book","book")!!.first())
        assertEquals("adj",pos("it is very current","current")!!.first())
        assertEquals("adv",pos("we quickly left","quickly")!!.first())
        assertNull(pos("current","current"))
    }

    private fun e(pos:String,gloss:String)=Entry(gloss,"","","",pos,marginal=marginal(gloss,emptyList()))

    @Test fun rankingPutsTheFittingMeaningFirstAndReligiousOnesLast() {
        val communicate=listOf(e("verb","Truyền, truyền đạt."),e("verb","Ban thánh thể (cho ai)."),e("verb","Chịu lễ ban thánh thể."),
            e("verb","Giao thiệp, liên lạc."))
        assertEquals(listOf("Truyền, truyền đạt.","Giao thiệp, liên lạc.","Ban thánh thể (cho ai).","Chịu lễ ban thánh thể."),
            rankSenses(communicate,listOf("verb","adj")).map { it.gloss })
        val current=listOf(e("noun","Dòng (nước)."),e("noun","Luồng điện."),e("adj","Hiện hành, đang lưu hành."),e("adj","Hiện thời."))
        assertEquals(listOf("Hiện hành, đang lưu hành.","Hiện thời.","Dòng (nước).","Luồng điện."),
            rankSenses(current,pos("and they only communicate current conditions","current")).map { it.gloss })
        val book=listOf(e("noun","Kinh thánh."),e("noun","Sách."),e("verb","Đặt trước."))
        assertEquals(listOf("Đặt trước.","Sách.","Kinh thánh."),rankSenses(book,listOf("verb","noun")).map { it.gloss })
        // Without a guess the stored order stands, apart from marginal senses.
        assertEquals(listOf("Sách.","Đặt trước.","Kinh thánh."),rankSenses(book,null).map { it.gloss })
    }

    @Test fun labelsNameThePartOfSpeechAndTheHeadword() {
        assertEquals("động từ · dạng chia của rule",meaningLabel(Entry("Cai trị.","","","","verb","rule","dạng chia của rule")))
        assertEquals("danh từ",meaningLabel(e("noun","Sách.")))
        assertNull(meaningLabel(Entry("x","","","")))
    }

    @Test fun irregularFormsOfAHomographBorrowOnlyItsOwnVerb() {
        // "He had lain down": the past participle of the deceiving "lie" is "lied".
        val lain=offered("lain")
        assertEquals(listOf("Nằm, nằm nghỉ.","Được coi là hợp lệ."),lain.map { it.gloss })
        assertTrue(lain.all { it.relation=="dạng chia của lie" })
        assertTrue(offered("lay").none { "dối" in it.gloss })
        // The lexicon's pointer under "lied" names "lie" without saying which; only the deceiving one fits.
        val lied=offered("lied")
        assertEquals(listOf("Bài ca, bài thơ (Đức).","Nói dối; lừa dối."),lied.map { it.gloss })
    }

    @Test fun ledBorrowsOnlyTheGuidingLead() {
        // "She led the team": the verb for coating with lead has the regular "leaded".
        assertEquals(listOf("Lãnh đạo, dẫn đường."),offered("led").map { it.gloss })
    }

    @Test fun aKnownSpellingEndingInSIsNotGuessedAsAVerbForm() {
        // "physics" is a word of its own, not "physic" + s; "running" still gains the verb "run".
        assertEquals(listOf("Vật lý học."),resolveSenses("physics",::fetch).map { it.gloss })
        assertTrue(resolveSenses("running",::fetch).any { it.base=="run" && it.pos=="verb" })
    }

    @Test fun aSpelledOutInitialismKeepsItsWholeExpansion() {
        // FAQ is not a form of "frequently", its first spelled-out word.
        val faq=resolveSenses("faq",::fetch)
        assertTrue(faq.none { it.base!=null || it.pointer })
        assertEquals("Viết tắt của Frequently (“thường xuyên”) + Asked (“hỏi”) + Questions (“câu hỏi”).",faq.first().gloss)
        // A plain annotated pointer still reaches its headword.
        assertEquals(listOf("Sớm nhất có thể, càng sớm càng tốt."),offered("asap").map { it.gloss })
    }

    @Test fun aCommonVerbFormKeepsTheVerbBesideARareMeaningOfItsOwn() {
        // "She comes home": the anatomy noun stays, and the verb "come" comes first in a clause.
        val comes=resolveSenses("comes",::fetch)
        assertTrue(comes.any { it.gloss=="Mạch máu chạy dọc dây thần kinh." && it.base==null })
        assertTrue(comes.any { it.base=="come" && it.pos=="verb" })
        assertEquals("Đến, tới, đi đến, đi tới, đi lại.",rankSenses(comes,expectedPos(listOf("She","comes","home"),1)).first().gloss)
        // "She drinks tea" borrows "drink"; "a drinks cupboard" keeps the adjective first.
        val drinks=resolveSenses("drinks",::fetch)
        assertEquals("Uống.",rankSenses(drinks,expectedPos(listOf("She","drinks","tea"),1)).first().gloss)
        assertEquals("Liên quan đến rượu.",rankSenses(drinks,expectedPos(listOf("a","drinks","cupboard"),1)).first().gloss)
    }

    @Test fun anAbbreviationBorrowsOnlyItsOwnPartOfSpeech() {
        // "the 2nd floor": the ordinal, not the unit of time or the verb "second".
        assertEquals(listOf("Thứ hai, thứ nhì."),offered("2nd").map { it.gloss })
        // A pointer whose part of speech the headword lacks still borrows every meaning.
        assertEquals(listOf("Sớm nhất có thể, càng sớm càng tốt."),offered("asap").map { it.gloss })
        assertEquals(listOf("Màu sắc."),offered("colour").map { it.gloss })
    }

    @Test fun bornIsOnlyTheBirthOfBear() {
        // "She was born here": not carrying or enduring, which take "borne".
        assertEquals(listOf("Sinh, sinh sản, sinh lợi."),offered("born").map { it.gloss })
        assertEquals(listOf("Mang, cầm, vác, đội, đeo, ôm.","Chịu, chịu đựng.","Sinh, sinh sản, sinh lợi."),offered("borne").map { it.gloss })
    }

    @Test fun aCrossReferenceKeepsEveryPartOfSpeech() {
        // "Xem acid" under the noun "acidness" is not a spelling of the noun "acid": the sour taste counts.
        assertEquals(listOf("Axit.","Chua."),offered("acidness").map { it.gloss })
    }

    @Test fun rangAndRungAreTheSoundingRing() {
        for(w in listOf("rang","rung")) {
            assertEquals(listOf("Rung, reo, kêu keng keng (chuông).","Rung chuông báo hiệu."),offered(w).map { it.gloss })
            assertTrue(offered(w).all { it.base=="ring" && it.relation=="dạng chia của ring" })
        }
    }

    @Test fun anAnnotatedPastPointerStillLeadsToItsVerb() {
        // "I did it": the meaning of "do", not the pointer line with its category name.
        assertEquals(listOf("Làm, thực hiện."),offered("did").map { it.gloss })
    }

    @Test fun contextStopsAtTheEndOfASentence() {
        fun around(text:String,word:String):Pair<List<String>,Int> {
            val spans=tokens.findAll(text).toList()
            return sentenceAround(text,spans.map { it.range },spans.indexOfFirst { it.value==word })
        }
        assertEquals(listOf("Water","helps") to 0,around("Thank you. Water helps.","Water"))
        assertEquals(listOf("Thank","you") to 1,around("Thank you. Water helps.","you"))
        // A comma is not a sentence end.
        assertEquals(listOf("Really","Yes","it","works") to 3,around("Really Yes, it works","works"))
        assertEquals(listOf("it","works") to 1,around("Really? Yes; it works","works"))
        // An ellipsis is a pause inside the sentence: "Please… wait" asks for the verb.
        for(cue in listOf("Please… wait","Please... wait")) {
            val (words,i)=around(cue,"wait")
            assertEquals(listOf("Please","wait") to 1,words to i)
            assertEquals("Chờ, đợi.",rankSenses(resolveSenses("wait",::fetch),expectedPos(words,i)).first().gloss)
        }
        val (words,i)=around("Thank you. Water helps.","Water")
        assertEquals("noun",rankSenses(listOf(e("noun","Nước."),e("verb","Tặng nước (cho động vật).")),expectedPos(words,i)).first().pos)
    }

    @Test fun theSentenceAroundAWordHoldsItAndNoSentenceEnd(): Unit = runBlocking {
        val word=Arb.element("you","water","helps","it","works","thank")
        val gap=Arb.element(" ",", "," - ",". ","? ","! ","; ","… ","... ")
        checkAll(1000,PropTestConfig(seed=20261209),Arb.list(word,1..8),Arb.list(gap,7..7),Arb.int(0..7)) { words,gaps,pick ->
            val text=words.indices.joinToString("") { i -> words[i]+(if(i<words.size-1) gaps[i] else ".") }
            val spans=tokens.findAll(text).map { it.range }.toList()
            val index=pick % words.size
            val (inside,at)=sentenceAround(text,spans,index)
            val from=index-at
            assertEquals(words[index],inside[at])
            assertEquals(words.subList(from,from+inside.size),inside)
            // No sentence end inside the span, and one (or the cue edge) on each side.
            for(i in from+1 until from+inside.size) assertFalse(gaps[i-1].trim() in setOf(".","?","!",";"))
            if(from>0) assertTrue(gaps[from-1].trim() in setOf(".","?","!",";"))
            val end=from+inside.size-1
            if(end<words.size-1) assertTrue(gaps[end].trim() in setOf(".","?","!",";"))
        }
    }

    @Test fun formsFollowAnAliasedHeadwordToItsMeanings() {
        val organised=offered("organised")
        assertEquals(listOf("Tổ chức, cấu tạo, thiết lập.","Thành tổ chức."),organised.map { it.gloss })
        assertTrue(organised.all { it.relation=="dạng chia của organise" })
        // A chain that loops ends without meanings and keeps the pointer line instead of hanging.
        assertEquals(listOf("Quá khứ và phân từ quá khứ của loopa"),offered("looped").map { it.gloss })
    }

    @Test fun theSentenceShowsOnlyTheSpellingsOwnPronunciation() {
        // "went" has no IPA of its own; /ɡoʊ/ belongs to "go" and stays in the lookup panel.
        assertNull(spellingIpa(resolveSenses("went",::fetch)))
        assertEquals("/ɹuːl/",resolveSenses("rules",::fetch).first().ipa)
        assertNull(spellingIpa(resolveSenses("rules",::fetch)))
        assertEquals("/ˈwɪm.ɛn/",spellingIpa(resolveSenses("women",::fetch)))
    }
}
