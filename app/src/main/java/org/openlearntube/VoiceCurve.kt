package org.openlearntube

import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.roundToInt

// Hamming-windowed sinc, 1.5 kHz cutoff at 16 kHz. Filter only the
// pitch signal, retaining original waveform peaks and time alignment.
private val pitchFilter=FloatArray(49) { index ->
    val k=index-24
    val sinc=if(k==0) 0.1875 else sin(PI*.1875*k)/(PI*k)
    (sinc*(.54+.46*cos(PI*k/24))).toFloat()
}

private fun bandLimit(raw:ShortArray)=FloatArray(raw.size) { i ->
    var sample=0f
    for(j in pitchFilter.indices) {
        val index=i+j-24
        if(index in raw.indices) sample+=raw[index]*pitchFilter[j]
    }
    sample
}

internal data class VoiceFrame(val peak:Float,val hz:Float)

// 20 ms hops, 40 ms windows. AMDF over every second sample, first deep minimum.
internal fun voiceCurve(samples:ShortArray):List<VoiceFrame> {
    val signal=bandLimit(samples)
    val diff=DoubleArray(232)
    val frames=(0 until samples.size step 320).map { start ->
        val end=minOf(samples.size,start+640)
        var peak=0
        for(i in start until end) peak=maxOf(peak,abs(samples[i].toInt()))
        var pitch=0f
        if(peak>=300 && end-start==640) {
            for(lag in 2..231) {
                var sum=0.0
                for(i in start until start+408 step 2)
                    sum+=abs(signal[i]-signal[i+lag])
                diff[lag]=sum
            }
            val high=(3..230).maxOf { diff[it] }
            // Score only local minima. Refine at fractional sample periods so a
            // pure high tone is not penalized for falling between samples.
            val candidates=(3..230).filter { diff[it]<=diff[it-1] && diff[it]<diff[it+1] }.map { lag ->
                refinePeriod(signal,start,lag)
            }
            val low=candidates.minOfOrNull { it.second } ?: high
            if(low<high*.45) {
                val plausible=candidates.filter { it.second<=low+.05*(high-low) }
                val hz=resolveHarmonics(samples,start,plausible.map { it.first })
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

// Search the actual AMDF, not a parabola through three integer scores.
// Cubic interpolation limits attenuation of higher partials at fractional lags.
private fun refinePeriod(samples:FloatArray,start:Int,lag:Int):Pair<Float,Double> {
    fun error(period:Float):Double {
        val shift=period.toInt()
        val t=period-shift
        var sum=0.0
        for(i in start until start+408 step 2) {
            val j=i+shift
            val a=samples[j-1].toFloat()
            val b=samples[j].toFloat()
            val c=samples[j+1].toFloat()
            val d=samples[j+2].toFloat()
            val y=b+.5f*t*(c-a+t*(2*a-5*b+4*c-d+t*(3*(b-c)+d-a)))
            sum+=abs(samples[i]-y)
        }
        return sum
    }
    var period=lag.toFloat()
    var score=error(period)
    var step=.5f
    repeat(7) {
        val left=error(period-step)
        val right=error(period+step)
        if(left<score && left<=right) { period-=step; score=left }
        else if(right<score) { period+=step; score=right }
        step/=2
    }
    return (16000f/period) to score
}

// Recheck ambiguous periods on the unfiltered signal at full sample rate.
// A quiet fundamental may have strong odd partials above the analysis cutoff.
private val kernels=Array(65) { phase ->
    fun sinc(x:Double)=if(x==0.0) 1.0 else sin(PI*x)/(PI*x)
    FloatArray(32) { j ->
        val x=j-15-phase/64.0
        (sinc(x)*sinc(x/16)).toFloat()
    }
}

private fun resolveHarmonics(raw:ShortArray,start:Int,frequencies:List<Float>):Float {
    if(frequencies.size==1) return frequencies.first()
    val scores=frequencies.map { hz ->
        val period=16000f/hz
        val lag=period.toInt()
        val kernel=kernels[((period-lag)*64).roundToInt()]
        var energy=0.0
        var mismatch=0.0
        for(i in start+16 until start+390) {
            var shifted=0f
            for(k in kernel.indices) shifted+=kernel[k]*raw[i+lag-15+k]
            val difference=raw[i]-shifted
            mismatch+=difference*difference
            energy+=shifted*shifted+raw[i].toDouble()*raw[i]
        }
        mismatch/energy.coerceAtLeast(1.0)
    }
    val best=scores.min()
    // Do not let a quiet unrelated partial override a coherent short
    // period. Require substantial residual energy and a large improvement
    // at an integer multiple of that period, not just the best raw match.
    val first=frequencies.first()
    if(scores.first()<.15 || best>scores.first()*.35) return first
    for(i in 1 until frequencies.size) {
        val ratio=first/frequencies[i]
        if(ratio.roundToInt()>=2 && abs(ratio-ratio.roundToInt())<.025 &&
            scores[i]<=best+.01) return frequencies[i]
    }
    return first
}
