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
            val high=(3..230).maxOf { diff[it] }
            // Score only local minima. Refine at fractional sample periods so a
            // pure high tone is not penalized for falling between samples.
            val candidates=(3..230).filter { diff[it]<=diff[it-1] && diff[it]<diff[it+1] }.map { lag ->
                val curvature=diff[lag-1]+diff[lag+1]-2*diff[lag]
                val delta=(diff[lag-1]-diff[lag+1])/(2f*curvature)
                val neighbor=if(delta<0) lag-1 else lag+1
                var score=0.0
                for(i in start until start+408 step 2) {
                    val base=samples[i+lag].toFloat()
                    score+=abs(samples[i]-base-abs(delta)*(samples[i+neighbor]-base))
                }
                (16000f/(lag+delta)) to score
            }
            val low=candidates.minOfOrNull { it.second } ?: high.toDouble()
            if(low<high*.45) {
                val hz=candidates.first { it.second<=low+.05*(high-low) }.first
                if(hz in 70f..400f) pitch=hz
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
