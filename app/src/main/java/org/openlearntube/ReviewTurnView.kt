package org.openlearntube

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.LocalWidthClass
import org.openlearntube.ui.StudyType
import org.openlearntube.ui.WidthClass

/** One turn of [Review]: the card scrolls, the one next step stays pinned under it. */
@OptIn(ExperimentalLayoutApi::class,ExperimentalFoundationApi::class)
@Composable internal fun ReviewTurnView(
    m:Desk,cards:List<Card>,c:Card,r:ReviewTurn,turn:Int,total:Int,scroll:ScrollState,sitting:ReviewSitting,day:Long,
) {
    val pad=pagePadding()
    val scheme=MaterialTheme.colorScheme
    var flip by rememberSaveable(c.id,r.due?.revision,turn){mutableStateOf(false)}
    LaunchedEffect(c.id,c.gloss,flip,m.showIpa) { if(flip && m.showIpa) m.requestCardIpa(listOf(c)) }
    // The prompt with its meaning and listen button can fill a small screen, so a flip brings the answer and
    // sentence up. Only on the tap: a restored page keeps the learner's own scroll position.
    val back=remember { BringIntoViewRequester() }
    var bring by remember { mutableStateOf(false) }
    LaunchedEffect(bring) { if(bring) { back.bringIntoView(); bring=false } }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().weight(1f).testTag("review-content").verticalScroll(scroll).padding(start=pad,end=pad,bottom=pad),
            verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text("Thẻ ${turn+1} / ${total}",style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant)
            if(r.repeat) Text("Ôn lại thẻ vừa quên. Lượt này không đổi lịch ôn.",style=MaterialTheme.typography.bodyMedium,color=scheme.onSurfaceVariant)
            // The prompt stays above the answer, so the learner compares what they recalled with the gap.
            ReviewFront(c,remember(c,cards){oneLine(c.cloze(cards))}) { m.playCardSentence(c) }
            if(flip) {
                val answer:@Composable (Modifier)->Unit={ mod ->
                    SectionCard(mod,padding=24.dp) {
                        Eyebrow("Đáp án")
                        Text(c.word(),style=StudyType.term)
                        if(m.showIpa) m.cardIpa[m.cardIpaKey(c)]?.let { Text(ipaLine(it),style=StudyType.ipa,color=scheme.onSurfaceVariant) }
                        Text(c.gloss,style=MaterialTheme.typography.titleMedium)
                        if(c.note.isNotBlank()) Text("Ghi chú: ${c.note}")
                    }
                }
                val source:@Composable (Modifier)->Unit={ mod ->
                    SectionCard(mod,padding=24.dp) {
                        Eyebrow("Câu gốc")
                        Text(highlighted(c),style=StudyType.source)
                        Text(c.sourceLine(),style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
                        StudyButton("Nghe lại đoạn gốc",AppIcons.Replay,Emphasis.Tonal) { m.playCardSentence(c) }
                    }
                }
                Column(Modifier.bringIntoViewRequester(back),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    if(LocalWidthClass.current==WidthClass.Expanded) Row(Modifier.height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                        answer(Modifier.weight(1f).fillMaxHeight());source(Modifier.weight(1f).fillMaxHeight())
                    } else { answer(Modifier);source(Modifier) }
                }
            }
        }
        // The one next step stays at the bottom, so a long sentence never pushes it out of sight. It scrolls on
        // its own only when large text makes it taller than its share of a short window.
        Column(Modifier.fillMaxWidth().heightIn(max=240.dp).verticalScroll(rememberScrollState())
            .padding(start=pad,end=pad,top=8.dp,bottom=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(!flip) StudyButton("Lật thẻ",emphasis=Emphasis.Filled,modifier=Modifier.fillMaxWidth()) { flip=true;bring=true }
            else {
                Text("Bạn nhớ thẻ này thế nào?",Modifier.semantics { heading() },style=MaterialTheme.typography.titleMedium)
                FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),maxItemsInEachRow=3) {
                    listOf(Triple("Quên",2,Emphasis.Outlined),Triple("Khó",3,Emphasis.Tonal),Triple("Nhớ",5,Emphasis.Filled)).forEach { (label,q,look) ->
                        StudyButton(label,emphasis=look,modifier=Modifier.weight(1f)) {
                            // A second tap before the next card is drawn must not grade the next turn too.
                            if(sitting.on(day).count!=turn) return@StudyButton
                            r.due?.let { m.sentGrades+=it }
                            sitting.update(day) { it.graded(r,q) }
                            r.due?.let { d -> m.work {
                                // An unsaved grade leaves the card due, so the sitting offers it again instead of hiding it.
                                try { m.dao.grade(c.id,d.revision,q) }
                                catch(e:Exception) {
                                    // The page may have been recreated since the tap, leaving [sitting] stale. Leaving the
                                    // sent grades makes App take the mark back in the current sitting as well.
                                    if(e !is CancellationException) { sitting.update(day) { it.failed(r) }; m.sentGrades-=d }
                                    throw e
                                }
                            } }
                        }
                    }
                }
            }
        }
    }
}
