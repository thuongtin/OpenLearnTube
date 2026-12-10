package org.openlearntube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import kotlin.concurrent.thread

/** One word the recognizer heard, timed in milliseconds from the start of the source. */
data class HeardWord(val text:String,val start:Long,val end:Long)

class AsrFailure(message:String):Exception(message)

/** Reads the JSON that CrispASR writes for `-ojf`. */
object AsrJson {
    /**
     * Every word of every segment, shifted by [offset] milliseconds. Word times come from
     * `offsets.from/to` (milliseconds). Words without text or with broken times are dropped, and
     * starts never move backwards, so callers can treat the list as sorted.
     */
    fun words(json:String,offset:Long=0):List<HeardWord> {
        val segments=JSONObject(json).optJSONArray("transcription") ?: throw AsrFailure("ASR output has no transcription")
        val out=ArrayList<HeardWord>()
        var last=offset
        for(i in 0 until segments.length()) {
            val words=segments.optJSONObject(i)?.optJSONArray("words") ?: continue
            for(j in 0 until words.length()) {
                val word=words.optJSONObject(j) ?: continue
                val text=word.optString("text").trim()
                val times=word.optJSONObject("offsets") ?: continue
                val from=times.optLong("from",-1)
                val to=times.optLong("to",-1)
                if(text.isEmpty() || from<0 || to<from) continue
                val start=maxOf(from+offset,last)
                out+=HeardWord(text,start,maxOf(to+offset,start))
                last=start
            }
        }
        return out
    }
}

/**
 * The CrispASR command line runner, packaged as lib/<abi>/libcrispasr_cli.so so the installer
 * extracts it into [nativeDir], the one app directory Android lets the app execute from.
 * The shared ggml libraries sit next to it; ggml picks the libggml-cpu-<variant>.so that matches
 * the CPU at start-up, so devices without i8mm, dotprod or fp16 run a slower variant instead of
 * crashing on an illegal instruction.
 *
 * Each call is a separate process: a crash or an out-of-memory kill in native code never takes
 * the app down, and cancelling the coroutine kills the process.
 */
class CrispAsr(private val nativeDir:File,private val threads:Int=DEFAULT_THREADS) {
    val binary get()=File(nativeDir,BINARY)
    val available get()=binary.isFile

    /** `-ng` is required: without it CrispASR ignores `-t` (upstream bug at the pinned commit). */
    fun command(model:File,wav:File,outBase:File)=listOf(
        binary.path,"-m",model.path,"-f",wav.path,"-l","en","-t",threads.toString(),"-ng","-ojf","-of",outBase.path,
    )

    /** Transcribes a 16 kHz mono PCM WAV; word times are shifted by [offset] milliseconds. */
    suspend fun transcribe(model:File,wav:File,work:File,offset:Long=0):List<HeardWord> {
        val base=File(work,"asr")
        val json=File(work,"asr.json")
        json.delete()
        try {
            run(command(model,wav,base),work)
            if(!json.isFile) throw AsrFailure("ASR wrote no output")
            return withContext(Dispatchers.IO) { AsrJson.words(json.readText(),offset) }
        } finally {
            json.delete()
        }
    }

    /**
     * The command for several WAVs in one run, so the model loads once: CrispASR pairs each `-f`
     * with the `-of` after it. Below normal priority when the system `nice` exists, so playback and
     * the interface keep the CPU they need.
     */
    fun batchCommand(model:File,wavs:List<File>,outBases:List<File>):List<String> {
        require(wavs.isNotEmpty() && wavs.size==outBases.size)
        val nice=File(NICE)
        return (if(nice.canExecute()) listOf(nice.path,"-n","10") else emptyList()) +
            listOf(binary.path,"-m",model.path,"-l","en","-t",threads.toString(),"-ng","-ojf") +
            wavs.indices.flatMap { listOf("-f",wavs[it].path,"-of",outBases[it].path) }
    }

    /** Words heard in each WAV, each shifted by its own offset; every WAV must produce output. */
    suspend fun transcribeAll(model:File,wavs:List<File>,offsets:List<Long>,work:File):List<List<HeardWord>> {
        val bases=wavs.indices.map { File(work,"asr-$it") }
        val outputs=bases.map { File(it.path+".json") }
        outputs.forEach { it.delete() }
        try {
            run(batchCommand(model,wavs,bases),work)
            return withContext(Dispatchers.IO) {
                outputs.mapIndexed { i,json ->
                    if(!json.isFile) throw AsrFailure("ASR wrote no output for part ${i+1}")
                    AsrJson.words(json.readText(),offsets[i])
                }
            }
        } finally {
            outputs.forEach { it.delete() }
        }
    }

    /** The runner's build banner: proves the libraries load and a CPU variant was chosen. */
    suspend fun version(work:File):String=run(listOf(binary.path,"--version"),work)

    private suspend fun run(command:List<String>,work:File):String=withContext(Dispatchers.IO) {
        if(!available) throw AsrFailure("ASR runner is not packaged for this device")
        work.mkdirs()
        // ProcessBuilder.redirectOutput(File) needs API 26, so the output is drained here instead.
        val builder=ProcessBuilder(command).directory(work).redirectErrorStream(true)
        builder.environment()["LD_LIBRARY_PATH"]=nativeDir.path
        val process=builder.start()
        val log=Tail(LOG_TAIL)
        val drain=thread(name="asr-output",isDaemon=true) {
            runCatching { process.inputStream.use { log.drain(it) } }
        }
        try {
            val exit=runInterruptible { process.waitFor() }
            drain.join(DRAIN_GRACE_MS)
            val output=log.text()
            if(exit!=0) throw AsrFailure("ASR exited with $exit: ${output.lineSequence().lastOrNull { it.isNotBlank() }.orEmpty()}")
            output
        } finally {
            // Harmless after a normal exit; kills the runner when the coroutine is cancelled,
            // which also ends the drain thread at end of stream.
            process.destroy()
        }
    }

    companion object {
        const val BINARY="libcrispasr_cli.so"
        private const val NICE="/system/bin/nice"
        const val DEFAULT_THREADS=4
        private const val LOG_TAIL=4096
        /** The runner has exited; its pipe closes with it, so the drain ends almost at once. */
        private const val DRAIN_GRACE_MS=2_000L
    }
}

/** Keeps only the last [limit] bytes of a stream: enough for a diagnosis, bounded in memory. */
class Tail(private val limit:Int) {
    private val ring=ByteArray(limit)
    private var written=0L

    fun drain(input:InputStream) {
        val chunk=ByteArray(8192)
        while(true) {
            val n=input.read(chunk)
            if(n<0) return
            append(chunk,n)
        }
    }

    @Synchronized fun append(bytes:ByteArray,count:Int=bytes.size) {
        val from=maxOf(0,count-limit)
        for(i in from until count) ring[((written+i-from)%limit).toInt()]=bytes[i]
        written+=count-from
    }

    @Synchronized fun text():String {
        val size=minOf(written,limit.toLong()).toInt()
        val start=((written-size)%limit).toInt()
        val out=ByteArray(size) { ring[(start+it)%limit] }
        return String(out,Charsets.UTF_8)
    }
}
