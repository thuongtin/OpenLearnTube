package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class WordFormsTest {
    @Test fun pointerGlossesNameTheirHeadword() {
        assertEquals(FormOf("rule",FormKind.THIRD),formOf("Động từ chia ở ngôi thứ ba số ít của rule"))
        assertEquals(FormOf("provide",FormKind.THIRD),formOf("Dạng trần thuật hiện tại đơn ở ngôi thứ ba số ít của provide"))
        assertEquals(FormOf("add",FormKind.PAST),formOf("Quá khứ và phân từ quá khứ của add"))
        assertEquals(FormOf("go",FormKind.PAST),formOf("động từ quá khứ của go."))
        assertEquals(FormOf("ask",FormKind.GERUND),formOf("phân từ hiện tại của ask."))
        assertEquals(FormOf("abalienate",FormKind.GERUND),formOf("Dạng phân từ hiện tại và danh động từ (gerund) của abalienate"))
        assertEquals(FormOf("child",FormKind.PLURAL),formOf("Số nhiều của child"))
        assertEquals(FormOf("accused",FormKind.PLURAL),formOf("(không tiêu chuẩn) Số nhiều của accused"))
        assertEquals(FormOf("good",FormKind.COMPARE),formOf("So sánh hơn của good"))
        assertEquals(FormOf("colour",FormKind.VARIANT),formOf("Dạng viết khác của colour (“màu sắc”)"))
        // A synonym names one sense of its target, not every meaning, so it stays a meaning itself.
        assertNull(formOf("Đồng nghĩa của laughing juice (“đồ uống có cồn”)"))
        assertNull(formOf("Đồng nghĩa của tabby."))
        assertEquals(FormOf("abhor",FormKind.SEE),formOf("Xem abhor"))
        assertEquals(FormOf("as soon as possible",FormKind.VARIANT),formOf("Dạng viết tắt của as soon as possible (“càng sớm càng tốt”)"))
        // A nested label inside the gloss still ends the pointer.
        assertEquals(FormOf("economic",FormKind.VARIANT),formOf("Dạng viết tắt của economic (“(thuộc về) kinh tế”)."))
        // A verb form with the lexicon's category name run on after its note is still a pointer.
        assertEquals(FormOf("do",FormKind.PAST),formOf("Quá khứ của do (nghĩa là “làm, thực hiện”)Biến thể hình thái động từ tiếng Anh"))
    }

    @Test fun ordinaryMeaningsAreNotPointers() {
        // "của" inside a real meaning must not turn its last words into a headword.
        assertNull(formOf("Quyết định của toà án; lệnh của toà án."))
        assertNull(formOf("Tiếng hót của chim."))
        assertNull(formOf("Thước (có) chia độ (của thợ mộc)."))
        assertNull(formOf("tên thủ đô của Nepal."))
        assertNull(formOf("Xem xét, cân nhắc kỹ."))
        // An initialism spelled out word by word names no single headword.
        assertNull(formOf("Viết tắt của Frequently (“thường xuyên”) + Asked (“hỏi”) + Questions (“câu hỏi”)."))
        assertNull(formOf("Viết tắt của You (“bạn”) + only (“chỉ”) + live (“sống”) + once (“1 lần”)."))
    }

    @Test fun commonFormsFindTheirHeadword() {
        fun bases(w:String)=ruleForms(w).map { it.base }
        assertEquals("rule",bases("rules").first())
        assertEquals("provide",bases("provides").first())
        assertEquals("condition",bases("conditions").first())
        assertEquals("box",bases("boxes").first())
        assertEquals("study",bases("studies").first())
        assertEquals("stop",bases("stopped").first())
        assertEquals("hope",bases("hoped").first())
        assertEquals("visit",bases("visited").first())
        assertEquals("run",bases("running").first())
        assertEquals("make",bases("making").first())
        assertEquals("lie",bases("lying").first())
        assertEquals("play",bases("playing").first())
        assertTrue(ruleForms("pass").isEmpty())
        assertTrue(ruleForms("pick up").isEmpty())
        assertEquals(FormOf("go",FormKind.PAST),irregularForm("went"))
        assertEquals(FormOf("child",FormKind.PLURAL),irregularForm("Children"))
        assertEquals(FormOf("be",FormKind.PAST),irregularForm("were"))
    }

    // English spelling rules applied to a made-up headword, the way the inflected forms are written.
    private enum class Form { THIRD, PAST, GERUND }
    private fun inflect(base:String,form:Form,double:Boolean):String {
        val vowels="aeiou"
        val consonantY=base.endsWith("y") && base.length>1 && base[base.length-2] !in vowels
        val doubled=double && base.last() !in vowels && base.last() !in "wxy" && base[base.length-2] in vowels
        return when(form) {
            Form.THIRD -> when {
                consonantY -> base.dropLast(1)+"ies"
                listOf("s","x","z","ch","sh","o").any(base::endsWith) -> base+"es"
                else -> base+"s"
            }
            Form.PAST -> when {
                base.endsWith("e") -> base+"d"
                consonantY -> base.dropLast(1)+"ied"
                doubled -> base+base.last()+"ed"
                else -> base+"ed"
            }
            Form.GERUND -> when {
                base.endsWith("ie") -> base.dropLast(2)+"ying"
                base.endsWith("e") && !base.endsWith("ee") -> base.dropLast(1)+"ing"
                doubled -> base+base.last()+"ing"
                else -> base+"ing"
            }
        }
    }

    @Test fun everyRegularFormOffersItsHeadword() { runBlocking {
        val letters=Arb.element(('a'..'z').toList())
        val headword=arbitrary {
            val n=Arb.int(3..9).bind()
            buildString { repeat(n) { append(letters.bind()) } }
        }
        checkAll(2000,PropTestConfig(seed=20261209),headword,Arb.element(Form.entries.toList()),Arb.boolean()) { base,form,double ->
            val word=inflect(base,form,double)
            val bases=ruleForms(word).map { it.base }
            assertTrue("$base -> $word offered $bases",base in bases)
            assertFalse("$word offered itself",word in bases)
            val kind=ruleForms(word).first { it.base==base }.kind
            when(form) {
                Form.THIRD -> assertEquals(FormKind.THIRD,kind)
                Form.PAST -> assertEquals(FormKind.PAST,kind)
                Form.GERUND -> assertEquals(FormKind.GERUND,kind)
            }
        }
    } }
}
