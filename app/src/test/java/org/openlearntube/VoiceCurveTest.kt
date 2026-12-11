package org.openlearntube

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class VoiceCurveTest {
    @Test fun silenceAndShortBuffers() {
        for(n in 0..1500 step 37) {
            val frames=voiceCurve(ShortArray(n))
            assertEquals((n+319)/320,frames.size)
            assertTrue(frames.all { it.hz==0f && it.peak==0f })
        }
    }
    @Test fun aboveRangeDoesNotFold() {
        for(hz in 405..800 step 5) {
            val frames=voiceCurve(ShortArray(3200) { (15000*sin(it*2*PI*hz/16000)).toInt().toShort() })
            assertTrue("frequency $hz",frames.all { it.hz==0f })
        }
    }
    @Test fun tones() {
        for(hz in 90..350 step 5) {
            val frames=voiceCurve(ShortArray(3200) { (15000*sin(it*2*PI*hz/16000)).toInt().toShort() })
            assertTrue("frequency $hz",frames.count { abs(it.hz-hz)<hz*.03 }>=8)
        }
    }
}
