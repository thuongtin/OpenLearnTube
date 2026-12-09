package org.openlearntube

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
    )
    private fun fetch(w:String)=lexicon[w].orEmpty()
    // What the lookup panel offers: resolved pointer lines stay out of it.
    private fun offered(w:String)=resolveSenses(w,::fetch).filterNot { it.pointer }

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
