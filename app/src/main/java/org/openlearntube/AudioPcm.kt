package org.openlearntube

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** 16 kHz mono 16-bit PCM, the only input the recognizer takes. */
object Pcm {
    const val RATE=16_000
    /** Loudness is measured per 20 ms frame. */
    const val FRAME=RATE/50
    const val FRAME_MS=20L
    const val HEADER=44

    fun header(samples:Long):ByteArray {
        val data=samples*2
        val b=java.nio.ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt((36+data).toInt()).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE*2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(data.toInt())
        return b.array()
    }

    /**
     * Copies samples [from, until) of a WAV written by [WavWriter] into a WAV of its own. [until]
     * may run past the end by less than a frame, since the last frame of the audio is a short one.
     */
    fun slice(wav:File,from:Long,until:Long,out:File) {
        RandomAccessFile(wav,"r").use { input ->
            val end=minOf(until,(input.length()-HEADER)/2)
            if(until-end>=FRAME || end<=from) throw IOException("Audio ended early")
            out.outputStream().buffered().use { o ->
                o.write(header(end-from))
                input.seek(HEADER+from*2)
                var left=(end-from)*2
                val buf=ByteArray(64*1024)
                while(left>0) {
                    val n=input.read(buf,0,minOf(buf.size.toLong(),left).toInt())
                    if(n<0) throw IOException("Audio ended early")
                    o.write(buf,0,n); left-=n
                }
            }
        }
    }
}

/**
 * Streams mono samples at any rate into 16 kHz: a moving average as a cheap low-pass (enough
 * to keep the aliasing of 44.1 or 48 kHz audio out of the speech band) and linear interpolation.
 */
class Resampler(inRate:Int,private val out:(Float)->Unit) {
    private val step=inRate.toDouble()/Pcm.RATE
    private val width=maxOf(1,step.roundToInt())
    private val window=FloatArray(width)
    private var filled=0
    private var sum=0.0
    private var consumed=0L
    private var produced=0L
    private var prev=0f

    fun push(x:Float) {
        sum+=x-window[(consumed%width).toInt()]
        window[(consumed%width).toInt()]=x
        if(filled<width) filled++
        val s=(sum/filled).toFloat()
        // Sample k=consumed is now known; emit every output whose time falls in (k-1, k].
        val k=consumed
        while(true) {
            val t=produced*step
            if(t>k) break
            val f=(t-(k-1)).toFloat()
            out(if(k==0L) s else prev+(s-prev)*f)
            produced++
        }
        prev=s
        consumed++
    }
}

/** Writes 16 kHz samples into a WAV file and measures each 20 ms frame. */
class WavWriter(private val file:File) : AutoCloseable {
    private val stream:OutputStream=file.outputStream()
    private val buffer=ByteArray(64*1024)
    private var used=0
    private var frameSum=0.0
    private var frameCount=0
    private var energies=FloatArray(1024)
    var frames=0; private set
    var samples=0L; private set

    init { stream.write(Pcm.header(0)) }

    fun write(x:Float) {
        val v=(x.coerceIn(-1f,1f)*32767f).roundToInt()
        if(used==buffer.size) { stream.write(buffer); used=0 }
        buffer[used++]=v.toByte(); buffer[used++]=(v shr 8).toByte()
        samples++
        frameSum+=x.toDouble()*x
        if(++frameCount==Pcm.FRAME) endFrame()
    }

    private fun endFrame() {
        if(frames==energies.size) energies=energies.copyOf(frames*2)
        energies[frames++]=(frameSum/frameCount).toFloat()
        frameSum=0.0; frameCount=0
    }

    /** Mean square of every complete 20 ms frame. */
    fun energies():FloatArray=energies.copyOf(frames)

    private var closed=false

    override fun close() {
        if(closed) return
        closed=true
        if(frameCount>0) endFrame()
        stream.write(buffer,0,used); used=0
        stream.close()
        RandomAccessFile(file,"rw").use { it.seek(0); it.write(Pcm.header(samples)) }
    }
}

/** Where to cut long audio for the recognizer: windows of 15 to 30 seconds, cut in the quietest moment. */
object AudioWindows {
    const val MIN_MS=15_000L
    const val MAX_MS=30_000L
    /** Below about -55 dBFS a window holds no speech worth sending. */
    const val SILENT=3.2e-6f

    /** Window bounds in frames, covering every frame once. */
    fun split(energy:FloatArray):List<LongRange> {
        val min=(MIN_MS/Pcm.FRAME_MS).toInt(); val max=(MAX_MS/Pcm.FRAME_MS).toInt()
        val out=ArrayList<LongRange>()
        var start=0
        while(start<energy.size) {
            if(energy.size-start<=max) { out+=start.toLong() until energy.size.toLong(); break }
            var best=start+max; var bestValue=Float.MAX_VALUE
            // Smooth over 100 ms so a single quiet frame inside a word does not win.
            for(c in start+min..start+max) {
                var s=0f
                for(k in c-2..c+2) s+=energy[k.coerceIn(0,energy.size-1)]
                if(s<bestValue) { bestValue=s; best=c }
            }
            out+=start.toLong() until best.toLong()
            start=best
        }
        return out
    }

    fun silent(energy:FloatArray,frames:LongRange):Boolean {
        for(f in frames) if(energy[f.toInt()]>SILENT) return false
        return true
    }
}

/**
 * Decodes the first audio track of [source] into a 16 kHz mono WAV. [progress] gets the share of
 * the source decoded so far, when the container knows its duration.
 */
suspend fun decodeToWav(source:File,wav:File,clip:LongRange?=null,progress:(Float)->Unit={}):FloatArray {
    val extractor=MediaExtractor()
    var codec:MediaCodec?=null
    try {
        extractor.setDataSource(source.path)
        val track=(0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true
        } ?: throw IOException("No audio track")
        extractor.selectTrack(track)
        if(clip!=null) extractor.seekTo(clip.first*1000,MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val format=extractor.getTrackFormat(track)
        val duration=if(format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else -1L
        val decoder=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec=decoder
        decoder.configure(format,null,null,0)
        decoder.start()
        WavWriter(wav).use { writer ->
            var channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var resampler=Resampler(rate,writer::write)
            var float=false
            val info=MediaCodec.BufferInfo()
            var inputDone=false
            var lastReport=-1f
            while(true) {
                currentCoroutineContext().ensureActive()
                if(!inputDone) {
                    val i=decoder.dequeueInputBuffer(TIMEOUT_US)
                    if(i>=0) {
                        val buf=decoder.getInputBuffer(i)!!
                        val n=extractor.readSampleData(buf,0)
                        if(n<0) { decoder.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone=true }
                        else {
                            decoder.queueInputBuffer(i,0,n,extractor.sampleTime,0)
                            if(duration>0) {
                                val p=(extractor.sampleTime.toFloat()/duration).coerceIn(0f,1f)
                                if(p-lastReport>=0.01f) { lastReport=p; progress(p) }
                            }
                            extractor.advance()
                        }
                    }
                }
                val o=decoder.dequeueOutputBuffer(info,TIMEOUT_US)
                if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f=decoder.outputFormat
                    channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    resampler=Resampler(rate,writer::write)
                    float=f.containsKey(MediaFormat.KEY_PCM_ENCODING) && f.getInteger(MediaFormat.KEY_PCM_ENCODING)==AudioFormat.ENCODING_PCM_FLOAT
                } else if(o>=0) {
                    val buf=decoder.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                    buf.position(info.offset); buf.limit(info.offset+info.size)
                    if(clip!=null) {
                        val stride=channels*(if(float) 4 else 2)
                        fun offset(ms:Long)=info.offset+((ms*1000-info.presentationTimeUs)*rate/1_000_000)
                            .coerceIn(0L,(info.size/stride).toLong()).toInt()*stride
                        buf.limit(offset(clip.last+1))
                        buf.position(offset(clip.first))
                    }
                    if(float) {
                        val fb=buf.asFloatBuffer()
                        while(fb.remaining()>=channels) { var s=0f; repeat(channels) { s+=fb.get() }; resampler.push(s/channels) }
                    } else {
                        val sb=buf.asShortBuffer()
                        while(sb.remaining()>=channels) { var s=0f; repeat(channels) { s+=sb.get()/32768f }; resampler.push(s/channels) }
                    }
                    decoder.releaseOutputBuffer(o,false)
                    if(clip!=null && info.presentationTimeUs>clip.last*1000) break
                    if(info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0) break
                }
            }
            writer.close()
            progress(1f)
            return writer.energies()
        }
    } finally {
        runCatching { codec?.stop() }
        codec?.release()
        extractor.release()
    }
}

private const val TIMEOUT_US=10_000L
