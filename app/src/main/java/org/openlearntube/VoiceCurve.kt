package org.openlearntube

import kotlin.math.abs

internal data class VoiceFrame(val peak:Float,val hz:Float)

// 20 ms hops, 40 ms windows. AMDF over every second sample, first deep minimum.
internal fun voiceCurve(samples:ShortArray):List<VoiceFrame> {
    val diff=LongArray(232)
    val frames=(0 until samples.size step 320).map { start ->
        val end=minOf(samples.size,start+640)
        var peak=0
        for(i in start until end) peak=maxOf(peak,abs(samples[i].toInt()))
        var pitch=0f
        if(peak>=300 && end-start==640) {
            for(lag in 2..231) {
                var sum=0L
                for(i in start until start+408 step 2)
                    sum+=abs(samples[i]-samples[i+lag])
                diff[lag]=sum
            }
            val low=(3..230).minOf { diff[it] }
            val high=(3..230).maxOf { diff[it] }
            if(low<high*.45) for(lag in 3..230) {
                val tolerance=if(lag<40) .10 else .05
                if(diff[lag]<=low+tolerance*(high-low) && diff[lag]<=diff[lag-1] && diff[lag]<diff[lag+1]) {
                    // Check short periods before rejecting out-of-range pitches:
                    // otherwise their harmonics appear as false octave drops.
                    val curvature=diff[lag-1]+diff[lag+1]-2*diff[lag]
                    val delta=(diff[lag-1]-diff[lag+1])/(2f*curvature)
                    val hz=16000f/(lag+delta)
                    if(hz in 70f..400f) pitch=hz
                    break
                }
            }
        }
        VoiceFrame(peak/32768f,pitch)
    }
    return frames.mapIndexed { i,f ->
        val a=frames.getOrNull(i-1)?.hz ?: 0f
        val b=frames.getOrNull(i+1)?.hz ?: 0f
        if(a*b>0 && abs(f.hz-(a+b)/2)>.1f*(a+b)) f.copy(hz=0f) else f
    }
}
