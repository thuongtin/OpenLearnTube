package org.openlearntube

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/*
 * The small part of Markdown that AI replies use: headings, bold, italic, lists and rules.
 * Everything else, links and images included, stays as typed: nothing is opened or loaded.
 */

internal data class MdSpan(val text:String,val bold:Boolean=false,val italic:Boolean=false)

internal sealed interface MdBlock {
    data class Heading(val level:Int,val spans:List<MdSpan>):MdBlock
    data class Item(val marker:String,val depth:Int,val spans:List<MdSpan>):MdBlock
    data class Paragraph(val spans:List<MdSpan>):MdBlock
    data object Rule:MdBlock
}

private val HEADING=Regex("^ {0,3}(#{1,6})[ \t]+(.*?)(?:[ \t]+#+)?[ \t]*$")
private val RULE=Regex("^ {0,3}([-*_])(?:[ \t]*\\1){2,}[ \t]*$")
private val ITEM=Regex("^([ \t]*)([-*+]|\\d{1,3}[.)])[ \t]+(\\S.*)$")
private const val FENCE="```"
private const val ESCAPABLE="\\`*_#-+.!"

internal fun parseMarkdown(source:String):List<MdBlock> {
    val blocks=mutableListOf<MdBlock>()
    // The paragraph or list item still collecting lines.
    val text=StringBuilder()
    var item:MatchResult?=null
    fun flush() {
        if(text.isEmpty()) return
        val spans=parseInline(text.toString())
        val open=item
        blocks+=if(open==null) MdBlock.Paragraph(spans) else {
            val (indent,marker)=open.destructured
            MdBlock.Item(if(marker[0].isDigit()) marker else "•",(indent.replace("\t","    ").length/2).coerceAtMost(3),spans)
        }
        text.clear()
        item=null
    }
    var fenced=false
    for(line in source.replace("\r\n","\n").split('\n')) {
        val fence=line.trimStart().startsWith(FENCE)
        if(fenced || fence) {
            // Code is shown exactly as sent, fences and all.
            if(!fenced) { flush(); fenced=true }
            else if(fence) fenced=false
            if(text.isNotEmpty()) text.append('\n')
            text.append(line)
            if(!fenced) { blocks+=MdBlock.Paragraph(listOf(MdSpan(text.toString()))); text.clear() }
            continue
        }
        val heading=HEADING.matchEntire(line)
        val entry=ITEM.matchEntire(line)
        when {
            line.isBlank() -> flush()
            heading!=null && heading.groupValues[2].isNotEmpty() -> {
                flush()
                blocks+=MdBlock.Heading(heading.groupValues[1].length,parseInline(heading.groupValues[2]))
            }
            RULE.matches(line) -> { flush(); blocks+=MdBlock.Rule }
            entry!=null -> { flush(); item=entry; text.append(entry.groupValues[3]) }
            else -> {
                // An unindented line ends a list item.
                if(item!=null && !line[0].isWhitespace()) flush()
                if(text.isNotEmpty()) text.append('\n')
                text.append(if(item!=null) line.trim() else line)
            }
        }
    }
    if(fenced) blocks+=MdBlock.Paragraph(listOf(MdSpan(text.toString()))) else flush()
    return blocks
}

/** Splits one block into styled runs. A marker without a partner stays in the text. */
internal fun parseInline(source:String):List<MdSpan> {
    val spans=mutableListOf<MdSpan>()
    fun scan(s:String,bold:Boolean,italic:Boolean) {
        val plain=StringBuilder()
        fun flush() {
            if(plain.isNotEmpty()) spans+=MdSpan(plain.toString(),bold,italic)
            plain.clear()
        }
        // Once a marker finds no partner, later ones cannot either; this keeps the scan linear.
        val unmatched=mutableSetOf<String>()
        var i=0
        while(i<s.length) {
            val c=s[i]
            if(c=='\\' && i+1<s.length && s[i+1] in ESCAPABLE) {
                plain.append(s[i+1])
                i+=2
            } else if(c=='`') {
                // Markers inside inline code are part of the code.
                val end=if("`" in unmatched) -1 else s.indexOf('`',i+1)
                if(end<0) { unmatched+="`"; plain.append(c); i++ }
                else { plain.append(s,i,end+1); i=end+1 }
            } else if(c=='*') {
                var run=1
                while(i+run<s.length && s[i+run]=='*') run++
                val marker=s.substring(i,i+run)
                val opens=run<=3 && i+run<s.length && !s[i+run].isWhitespace() &&
                    (run>1 || i==0 || !s[i-1].isLetterOrDigit())
                val end=if(!opens || marker in unmatched) -1 else closing(s,i+run,run).also { if(it<0) unmatched+=marker }
                if(end<0) { plain.append(marker); i+=run }
                else {
                    flush()
                    scan(s.substring(i+run,end),bold || run>1,italic || run!=2)
                    i=end+run
                }
            } else {
                plain.append(c)
                i++
            }
        }
        flush()
    }
    scan(source,bold=false,italic=false)
    return spans
}

private fun closing(s:String,from:Int,length:Int):Int {
    var i=from
    while(i<s.length) {
        when(s[i]) {
            '\\' -> i+=2
            '`' -> { val end=s.indexOf('`',i+1); i=if(end<0) i+1 else end+1 }
            '*' -> {
                var run=1
                while(i+run<s.length && s[i+run]=='*') run++
                if(run==length && i>from && !s[i-1].isWhitespace() &&
                    (length>1 || i+1==s.length || !s[i+1].isLetterOrDigit())) return i
                i+=run
            }
            else -> i++
        }
    }
    return -1
}

private fun List<MdSpan>.styled()=buildAnnotatedString {
    for(span in this@styled) withStyle(SpanStyle(
        fontWeight=if(span.bold) FontWeight.Bold else null,
        fontStyle=if(span.italic) FontStyle.Italic else null)) { append(span.text) }
}

@Composable internal fun MarkdownText(source:String) {
    val blocks=remember(source) { parseMarkdown(source) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        for(block in blocks) when(block) {
            is MdBlock.Heading -> Text(block.spans.styled(),Modifier.semantics { heading() },
                style=if(block.level<=2) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
            is MdBlock.Item -> Row(Modifier.fillMaxWidth().padding(start=(16*block.depth).dp).semantics(mergeDescendants=true) {},
                horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(block.marker)
                Text(block.spans.styled(),Modifier.weight(1f))
            }
            is MdBlock.Paragraph -> Text(block.spans.styled())
            MdBlock.Rule -> HorizontalDivider()
        }
    }
}
