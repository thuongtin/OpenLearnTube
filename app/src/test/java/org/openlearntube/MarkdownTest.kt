package org.openlearntube

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {
    private fun plain(spans:List<MdSpan>)=spans.joinToString("") { it.text }
    private fun paragraph(vararg spans:MdSpan)=MdBlock.Paragraph(spans.toList())

    @Test fun headingsRulesAndNestedLists() {
        val blocks=parseMarkdown("### 2. Dịch câu ###\n* **Sentence:** \"Hi\"\n  - nested\n\n---\n1. one\n2) two\n   more")
        assertEquals(listOf(
            MdBlock.Heading(3,listOf(MdSpan("2. Dịch câu"))),
            MdBlock.Item("•",0,listOf(MdSpan("Sentence:",bold=true),MdSpan(" \"Hi\""))),
            MdBlock.Item("•",1,listOf(MdSpan("nested"))),
            MdBlock.Rule,
            MdBlock.Item("1.",0,listOf(MdSpan("one"))),
            MdBlock.Item("2)",0,listOf(MdSpan("two\nmore")))),blocks)
    }

    @Test fun boldItalicAndBoth() {
        assertEquals(listOf(MdSpan("a "),MdSpan("\"b\"",bold=true),MdSpan(" "),MdSpan("c",italic=true),
            MdSpan(" "),MdSpan("d",bold=true,italic=true)),parseInline("a **\"b\"** *c* ***d***"))
        assertEquals(listOf(MdSpan("x ",bold=true),MdSpan("y",bold=true,italic=true),
            MdSpan(" z",bold=true)),parseInline("**x *y* z**"))
    }

    @Test fun unfinishedOrUnknownSyntaxStaysAsTyped() {
        for(text in listOf("**dở dang","a * b * c","2*3*4","snake_case _x_","[link](https://example.invalid)",
            "![image](https://example.invalid/a.png)","| a | b |","#hashtag","-5 độ","`a **b**`","<b>x</b>","**","* "))
            assertEquals(text,listOf(paragraph(MdSpan(text))),parseMarkdown(text))
    }

    @Test fun codeFenceIsNotParsedEvenWhenUnfinished() {
        for(text in listOf("```\n# not a heading\n**x**\n```","```\n- open"))
            assertEquals(listOf(paragraph(MdSpan(text))),parseMarkdown(text))
    }

    @Test fun nothingIsLostAroundEmphasisAcrossLines() {
        val spans=(parseMarkdown("một **hai\nba** bốn").single() as MdBlock.Paragraph).spans
        assertEquals("một hai\nba bốn",plain(spans))
        assertEquals("\\n giữ, * bỏ gạch",plain(parseInline("\\n giữ, \\* bỏ gạch")))
    }

    @Test(timeout=5000) fun manyUnmatchedMarkersStayFast() {
        val text="**a ".repeat(50_000)
        assertEquals(text,plain(parseInline(text)))
    }
}
