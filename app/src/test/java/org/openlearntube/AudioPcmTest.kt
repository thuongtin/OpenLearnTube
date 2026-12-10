package org.openlearntube

import io.kotest.property.Arb
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioPcmTest {
    @get:Rule val temp=TemporaryFolder()

    private fun resample(rate:Int,x:FloatArray):FloatArray {
        val out=ArrayList<Float>()
        val r=Resampler(rate) { out+=it }
        x.forEach(r::push)
        return out.toFloatArray()
    }

    @Test fun anySampleRateComesOutAtSixteenKilohertz() { runBlocking {
        checkAll(50,Arb.int(8_000..96_000),Arb.int(0..20_000)) { rate,n ->
            val out=resample(rate,FloatArray(n) { 0.25f })
            // One output per 1/16000 s of input, give or take the last partial step.
            val expected=n.toLong()*Pcm.RATE/rate
            assertTrue("$rate $n ${out.size}",abs(out.size-expected)<=1)
            assertTrue(out.all { abs(it-0.25f)<1e-5f })
        }
    } }

    @Test fun speechBandSurvivesResampling() {
        // A 440 Hz tone at 48 kHz keeps its loudness at 16 kHz; a 15 kHz tone mostly disappears.
        fun rms(x:FloatArray)=kotlin.math.sqrt(x.drop(100).map { it*it }.average())
        fun tone(hz:Double)=FloatArray(48_000) { sin(2*PI*hz*it/48_000).toFloat()*0.5f }
        val low=rms(resample(48_000,tone(440.0)))
        val high=rms(resample(48_000,tone(15_000.0)))
        assertEquals(0.5/kotlin.math.sqrt(2.0),low,0.02)
        assertTrue("$high",high<low*0.4)
    }

    @Test fun theWavHeaderMatchesTheSamplesWritten() {
        val f=temp.newFile("a.wav")
        val w=WavWriter(f)
        repeat(Pcm.FRAME*3+10) { w.write(if(it<Pcm.FRAME) 0f else 0.5f) }
        w.close(); w.close()
        val bytes=f.readBytes()
        assertEquals(Pcm.HEADER+(Pcm.FRAME*3+10)*2,bytes.size)
        val b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(bytes.size-8,b.getInt(4))
        assertEquals(Pcm.RATE,b.getInt(24))
        assertEquals((Pcm.FRAME*3+10)*2,b.getInt(40))
        assertEquals(16384,b.getShort(Pcm.HEADER+Pcm.FRAME*2).toInt())
        val e=w.energies()
        assertEquals(4,e.size)
        assertEquals(0f,e[0])
        assertEquals(0.25f,e[1],1e-6f)
    }

    @Test fun aSliceIsAWavOfJustThoseSamples() {
        val f=temp.newFile("a.wav")
        WavWriter(f).use { w -> repeat(1000) { w.write(it/1000f) } }
        val part=temp.newFile("b.wav")
        Pcm.slice(f,100,300,part)
        val a=f.readBytes(); val b=part.readBytes()
        assertArrayEquals(Pcm.header(200),b.copyOf(Pcm.HEADER))
        assertArrayEquals(a.copyOfRange(Pcm.HEADER+200,Pcm.HEADER+600),b.copyOfRange(Pcm.HEADER,b.size))
    }

    @Test fun theLastWindowEndsWithTheShortLastFrame() {
        val f=temp.newFile("a.wav")
        val frames=WavWriter(f).use { w -> repeat(Pcm.FRAME*3+10) { w.write(0.1f) }; w.close(); w.energies().size }
        assertEquals(4,frames)
        val part=temp.newFile("b.wav")
        Pcm.slice(f,Pcm.FRAME*2L,frames*Pcm.FRAME.toLong(),part)
        assertArrayEquals(Pcm.header(Pcm.FRAME+10L),part.readBytes().copyOf(Pcm.HEADER))
        assertEquals(Pcm.HEADER+(Pcm.FRAME+10)*2L,part.length())
        assertThrows(IOException::class.java) { Pcm.slice(f,0,(frames+1)*Pcm.FRAME.toLong(),part) }
    }

    @Test fun windowsCoverEveryFrameAndCutInQuietMoments() { runBlocking {
        checkAll(100,Arb.list(Arb.float(0f..1f),0..12_000)) { e ->
            val energy=e.toFloatArray()
            val windows=AudioWindows.split(energy)
            var next=0L
            for((i,w) in windows.withIndex()) {
                assertEquals(next,w.first)
                val frames=w.last-w.first+1
                assertTrue(frames*Pcm.FRAME_MS<=AudioWindows.MAX_MS)
                if(i<windows.lastIndex) assertTrue(frames*Pcm.FRAME_MS>=AudioWindows.MIN_MS)
                next=w.last+1
            }
            assertEquals(energy.size.toLong(),next)
        }
    } }

    @Test fun theCutLandsInTheGapBetweenWords() {
        val frames=(45_000/Pcm.FRAME_MS).toInt()
        val gapAt=(21_000/Pcm.FRAME_MS).toInt()
        val energy=FloatArray(frames) { if(it in gapAt..gapAt+10) 0f else 0.1f }
        val first=AudioWindows.split(energy).first()
        assertTrue(first.last+1 in gapAt..gapAt+10)
        assertTrue(AudioWindows.silent(energy,gapAt.toLong()..gapAt+10L))
    }

    @Test fun timedLinesRoundTripAndRejectBrokenTiming() {
        val good=Line(0,1_000,"Hello there",listOf(WordTime(0,400),WordTime(500,1_000)))
        val noWords=Line(1_000,2_000,"No timing")
        val lines=listOf(good,noWords)
        assertEquals(lines,TimedLines.decode(TimedLines.encode(lines)))
        val backwards=Line(2_000,3_000,"Wrong order",listOf(WordTime(2_500,2_600),WordTime(2_100,2_200)))
        assertEquals(listOf(backwards.copy(words=emptyList())),TimedLines.decode(TimedLines.encode(listOf(backwards))))
        assertEquals(null,TimedLines.decode("[[5,1,\"bad\",[]]]"))
        assertEquals(null,TimedLines.decode("not json"))
        assertEquals(null,TimedLines.decode("[]"))
    }

    @Test fun timingOnlyAttachesToTheSameCues() {
        val plain=listOf(Line(0,1_000,"Hello there"))
        val timed=listOf(plain[0].copy(words=listOf(WordTime(0,400),WordTime(500,1_000))))
        assertEquals(timed,TimedLines.attach(plain,timed))
        assertEquals(TimedLines.fingerprint(plain),TimedLines.fingerprint(timed))
        val edited=listOf(Line(0,1_000,"Hello, there"))
        assertEquals(edited,TimedLines.attach(edited,timed))
        assertTrue(TimedLines.fingerprint(edited)!=TimedLines.fingerprint(plain))
    }
}
