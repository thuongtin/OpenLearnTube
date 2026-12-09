package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.checkAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusQueueTest {
    private sealed interface Step
    private data class Post(val text:String):Step
    private object Attach:Step
    private object Detach:Step

    @Test fun twoStatusesBeforeTheNextFrameAreBothSpoken() { runBlocking {
        val queue=StatusQueue()
        // A save and a second save land before any collector runs: both are kept, in order.
        queue.post("Đã lưu vào sổ từ.")
        queue.post("")
        queue.post("Đã lưu vào sổ từ.")
        val heard=mutableListOf<String>()
        val scope=CoroutineScope(Dispatchers.Unconfined)
        scope.launch { queue.texts.collect { heard+=it } }
        scope.cancel()
        assertEquals(listOf("Đã lưu vào sổ từ.","Đã lưu vào sổ từ."),heard)
    } }

    @Test fun everyNonBlankStatusIsSpokenOnceInOrder() { runBlocking {
        val texts=Arb.element("Đã lưu vào sổ từ.","Đã hủy tải.","","  ","Video không khả dụng.")
        val step=Arb.choice(texts.map<String,Step> { Post(it) },Arb.constant(Attach),Arb.constant(Detach))
        checkAll(PropTestConfig(seed=20261209),Arb.list(step,0..40)) { steps ->
            val capacity=8
            val queue=StatusQueue(capacity)
            val heard=mutableListOf<String>()
            val expected=mutableListOf<String>()
            val buffered=ArrayDeque<String>()
            var collector:Job?=null
            val scope=CoroutineScope(Dispatchers.Unconfined)
            for(s in steps) when(s) {
                is Post -> if(s.text.isNotBlank()) {
                    if(collector!=null) expected+=s.text
                    else { buffered.addLast(s.text); if(buffered.size>capacity) buffered.removeFirst() }
                    queue.post(s.text)
                } else queue.post(s.text)
                Attach -> if(collector==null) {
                    expected+=buffered; buffered.clear()
                    collector=scope.launch { queue.texts.collect { heard+=it } }
                }
                Detach -> { collector?.cancel(); collector=null }
            }
            scope.cancel()
            assertEquals("steps=$steps",expected,heard)
        }
    } }
}
