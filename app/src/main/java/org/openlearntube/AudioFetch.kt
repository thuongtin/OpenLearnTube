package org.openlearntube

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** Why the audio of a video could not be fetched, so the caption job can say what to do next. */
class AudioFetchFailure(val kind:Kind,message:String,cause:Throwable?=null):IOException(message,cause) {
    enum class Kind {
        /** The signed stream link is no longer accepted (403, 404, 410); a fresh resolve gets a new one. */
        EXPIRED,
        /** The server answered in a way a ranged download cannot use. */
        REFUSED,
        /** The connection kept failing without adding bytes, past the retry budget. */
        NETWORK,
        /** Every byte arrived but the container says the recording is longer. */
        INCOMPLETE,
    }
}

/** One answered range: bytes [first] to [last] of a file of [total] bytes (null when the server says `*`). */
internal data class ByteSpan(val first:Long,val last:Long,val total:Long?)

/**
 * How the audio of a video is fetched: in ranges of at most [SIZE] bytes. The stream server paces a
 * request without a Range header, and an open or larger range, at about twice the playback rate,
 * so a one-minute talk took 30 seconds and an hour-long one would take half an hour; each bounded
 * range comes at full speed. yt-dlp and Invidious use the same 10 MiB pieces for the same reason.
 */
internal object AudioChunks {
    const val SIZE=10L*1024*1024
    /** Attempts in a row that add no byte before the download gives up. */
    const val RETRIES=3
    /** A range still unfinished after this long is asked for again from the byte it reached. */
    const val DEADLINE_MS=60_000L

    /** The last byte to ask for with [have] bytes on disk of a file of [total] bytes (null while unknown). */
    fun last(have:Long,total:Long?,size:Long=SIZE):Long {
        require(have>=0 && size>0 && (total==null || have<total))
        return if(total==null) have+size-1 else minOf(total,have+size)-1
    }

    private val CONTENT_RANGE=Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")

    /** Reads a `Content-Range: bytes first-last/total` value; null when it is missing or malformed. */
    fun parse(contentRange:String?):ByteSpan? {
        val m=CONTENT_RANGE.matchEntire(contentRange?.trim() ?: return null) ?: return null
        val first=m.groupValues[1].toLongOrNull() ?: return null
        val last=m.groupValues[2].toLongOrNull() ?: return null
        val total=m.groupValues[3].let { if(it=="*") null else it.toLongOrNull() ?: return null }
        if(last<first || (total!=null && last>=total)) return null
        return ByteSpan(first,last,total)
    }

    private val UNSATISFIED=Regex("""bytes \*/(\d+)""")

    /** The file length stated in the Content-Range of a 416 answer; null when there is none. */
    fun length(contentRange:String?)=contentRange?.trim()?.let { UNSATISFIED.matchEntire(it) }?.groupValues?.get(1)?.toLongOrNull()

    /** Wait before attempt [failures] after a failed one: 1, 2, 4 seconds. */
    fun backoff(failures:Int)=1_000L shl (failures-1).coerceIn(0,4)
}

private class NoRoom:IOException("Not enough free space")

/** Without a length, assume a ten-minute talk at 128 kbit/s for the progress bar. */
private const val AUDIO_GUESS=10_000_000L

/**
 * Copies the audio stream at [url] to [out] in ranges of [chunk] bytes (see [AudioChunks]). A range
 * that fails or ends early is asked for again from the byte on disk; [retries] attempts in a row
 * that add nothing end the download, with [pause] between them. A range still open after
 * [deadline] is closed and continued the same way. A body that ends cleanly but early would decode
 * as a shorter recording and replace complete timing, so the file must fill the boxes or elements
 * its container declares, as an offline download must. [room] is checked every MiB.
 */
internal suspend fun downloadAudio(
    fetch:RangeFetch,url:String,out:File,room:()->Boolean,progress:(Float)->Unit,
    chunk:Long=AudioChunks.SIZE,retries:Int=AudioChunks.RETRIES,deadline:Long=AudioChunks.DEADLINE_MS,
    pause:suspend (Int)->Unit={ delay(AudioChunks.backoff(it)) },
) {
    out.delete()
    out.createNewFile()
    var total:Long?=null
    var failures=0
    fun report() { progress(minOf(0.99f,out.length()/(total ?: AUDIO_GUESS).toFloat())) }
    while(total==null || out.length()<total) {
        if(!room()) throw NoRoom()
        val have=out.length()
        val last=AudioChunks.last(have,total,chunk)
        val failure=try {
            val got=fetchRange(fetch,url,out,have,last,total,room,deadline,::report)
            when {
                got.whole -> total=out.length()
                got.span!=null -> {
                    // A short range with `*` does not mark the end; only a stated length or a 416 does.
                    if(total==null) total=got.span.total
                    else if(got.span.total!=null && got.span.total!=total) throw AudioFetchFailure(AudioFetchFailure.Kind.REFUSED,"The stream changed size")
                }
                else -> total=have // 416 stating the length already on disk
            }
            null
        } catch(e:AudioFetchFailure) { throw e }
        catch(e:NoRoom) { throw e }
        catch(e:IOException) {
            // A read cut by cancellation surfaces as a socket error; report the cancellation instead.
            currentCoroutineContext().ensureActive()
            e
        }
        val added=out.length()>have
        val done=total!=null && out.length()>=total
        if(failure==null && (added || done)) { failures=0; continue }
        failures=if(added) 0 else failures+1
        if(failures>retries) throw AudioFetchFailure(AudioFetchFailure.Kind.NETWORK,"Audio download kept failing",failure)
        if(failures>0) pause(failures)
    }
    if(out.length()!=total) throw AudioFetchFailure(AudioFetchFailure.Kind.REFUSED,"The stream sent more than its size")
    if(total==0L) throw AudioFetchFailure(AudioFetchFailure.Kind.INCOMPLETE,"The stream is empty")
    try { verifyContainerExtents(out) } catch(e:IllegalStateException) {
        throw AudioFetchFailure(AudioFetchFailure.Kind.INCOMPLETE,"Audio download ended early",e)
    }
    progress(1f)
}

/** What one request gave: a ranged [span], the [whole] file from a server without ranges, or neither for the end. */
private class Got(val span:ByteSpan?,val whole:Boolean=false)

/**
 * Asks for bytes [have]..[last] and appends what arrives to [out]. Throws [AudioFetchFailure] for an
 * answer that retrying cannot fix and IOException for one that it may; an early end is not an
 * error here, the caller sees it in the file length.
 */
private suspend fun fetchRange(fetch:RangeFetch,url:String,out:File,have:Long,last:Long,total:Long?,
    room:()->Boolean,deadline:Long,report:()->Unit):Got =
    fetch.request(url,have,last).use { body ->
        when(body.code) {
            206 -> {
                val span=AudioChunks.parse(body.contentRange)
                if(span==null || span.first!=have || span.last>last)
                    throw AudioFetchFailure(AudioFetchFailure.Kind.REFUSED,"Unexpected range ${body.contentRange.orEmpty()}")
                copyInto(body,out,span.last-have+1,room,deadline,report)
                Got(span)
            }
            // A server that ignores ranges sends the whole file; only usable when nothing is on disk yet.
            200 -> {
                if(have>0) throw AudioFetchFailure(AudioFetchFailure.Kind.REFUSED,"The server ignores ranges")
                copyInto(body,out,Long.MAX_VALUE,room,deadline=0,report)
                Got(null,whole=true)
            }
            // Past the end of a file of unknown size: the end only when the stated length is what is on disk.
            416 -> if(total==null && have>0 && AudioChunks.length(body.contentRange)==have) Got(null)
                else throw AudioFetchFailure(AudioFetchFailure.Kind.REFUSED,"Range not satisfiable")
            403,404,410 -> throw AudioFetchFailure(AudioFetchFailure.Kind.EXPIRED,"Audio link refused: HTTP ${body.code}")
            408,429,in 500..599 -> throw IOException("Audio download failed: HTTP ${body.code}")
            else -> throw AudioFetchFailure(AudioFetchFailure.Kind.REFUSED,"Audio download failed: HTTP ${body.code}")
        }
    }

/**
 * Appends at most [limit] bytes of [body] to [out]. Cancelling the caller aborts the request, which
 * ends a blocked read; so does a [deadline] above zero that passes first.
 */
private suspend fun copyInto(body:RangeBody,out:File,limit:Long,room:()->Boolean,deadline:Long,report:()->Unit)=body.guarded(deadline) {
    FileOutputStream(out,true).use { o ->
        val buf=ByteArray(64*1024); var count=0L
        while(count<limit) {
            currentCoroutineContext().ensureActive()
            val n=body.stream.read(buf,0,minOf(buf.size.toLong(),limit-count).toInt())
            if(n<0) break
            o.write(buf,0,n); count+=n
            if(count%(1L shl 20)<n) {
                if(!room()) throw NoRoom()
                report()
            }
        }
    }
}
