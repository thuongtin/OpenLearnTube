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
    @Test fun onsetAndStrongHarmonic() {
        val ramp=ShortArray(640) { ((1000+15000*it/639)*sin(it*2*PI*100/16000)).toInt().toShort() }
        assertEquals(100f,voiceCurve(ramp).first().hz,3f)
        val mix=ShortArray(3200) {
            val phase=it*2*PI*220/16000
            (1400*sin(phase)+10000*sin(3*phase)).toInt().toShort()
        }
        assertTrue(voiceCurve(mix).take(9).all { abs(it.hz-220)<5 })
    }
    @Test fun highHarmonicRichVoiceDoesNotFold() {
        for(hz in 405..505) {
            val mix=ShortArray(3200) {
                val phase=it*2*PI*hz/16000
                (4600*sin(phase)+9200*sin(6*phase)).toInt().toShort()
            }
            assertTrue("harmonic $hz",voiceCurve(mix).all { it.hz==0f })
        }
    }
    @Test fun strongUpperPartialsDoNotFold() {
        for(hz in 410..510 step 5) for(harmonic in 4..14) {
            val mix=ShortArray(3200) {
                val phase=it*2*PI*hz/16000
                (4000*sin(phase)+12000*sin(harmonic*phase)).toInt().toShort()
            }
            assertTrue("mixture $hz x $harmonic",voiceCurve(mix).all { it.hz==0f })
        }
    }
    @Test fun upperOddPartialDisambiguatesOctave() {
        for(hz in listOf(180,220)) {
            val mix=ShortArray(3200) {
                val phase=it*2*PI*hz/16000
                (150*sin(phase)+6000*sin(2*phase)+4000*sin(11*phase)).toInt().toShort()
            }
            assertTrue("weak $hz",voiceCurve(mix).take(9).all { abs(it.hz-hz)<3 })
        }
    }
    @Test fun backgroundDoesNotOverrideSpeech() {
        for(hz in listOf(139.5,220.0)) for(noise in listOf(2023,2100,2700,3800)) {
            val mix=ShortArray(3200) {
                val phase=it*2*PI*hz/16000
                (6000*sin(phase)+3000*sin(phase*2)+1000*sin(phase*3)+1000*sin(it*2*PI*noise/16000)).toInt().toShort()
            }
            assertTrue("voice $hz background $noise",voiceCurve(mix).take(9).all { abs(it.hz-hz)<3 })
        }
    }
    @Test fun tones() {
        for(hz in 90..350 step 5) {
            val frames=voiceCurve(ShortArray(3200) { (15000*sin(it*2*PI*hz/16000)).toInt().toShort() })
            assertTrue("frequency $hz",frames.count { abs(it.hz-hz)<hz*.03 }>=8)
        }
    }
}
