package org.openlearntube

import android.net.Network
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * One quantization of Cohere Transcribe 2 Nano (Apache-2.0), pinned to a revision of the GGUF
 * conversion on Hugging Face so the bytes, and the captions they produce, never change underneath.
 */
data class AsrModel(val file:String,val bytes:Long,val sha256:String,val revision:String=REVISION) {
    val url get()="https://huggingface.co/$REPO/resolve/$revision/$file"
    /** Stored with every generated track, so captions from another model can be told apart later. */
    val id get()="$file@${revision.take(12)}"

    companion object {
        const val REPO="cstr/cohere-transcribe-2.0-nano-GGUF"
        const val REVISION="e6ea048e799a67d0d41085ccb48d72f34a6aaecb"
        val Q8=AsrModel("cohere-transcribe-2-nano-q8_0.gguf",504_498_240,"190d17c4cc5eb57cea55d4b8dae41ec1c033c6f7e8a7bd1efcd526d0cc4e9037")
        val Q4K=AsrModel("cohere-transcribe-2-nano-q4_k.gguf",283_641_920,"8371a9b6f043166d2775094de78bf070f949959abb5739be247c5300b8deb3b6")
        val ALL=listOf(Q8,Q4K)

        /**
         * Q8_0 is the fastest on Arm but the runner holds about 1.06 GiB while it works; Q4_K needs
         * about 850 MiB and is about 12% slower. Phones sold with 4 GB report well under this line,
         * 6 GB ones report above it.
         */
        const val SMALL_RAM=4_831_838_208L // 4.5 GiB
        fun forDevice(totalRam:Long)=if(totalRam in 1 until SMALL_RAM) Q4K else Q8
    }
}

class ModelFailure(message:String,val noSpace:Boolean=false):IOException(message)

/** A response to a ranged GET: the status, its Content-Range and the body. */
/**
 * An answered request. [abort] ends a read blocked on another thread (for OkHttp it cancels the
 * call); [close] releases the response and runs only after the read has unwound, because closing an
 * OkHttp body drains it on the closing thread and would race the read in progress.
 */
class RangeBody(val code:Int,val contentRange:String?,val stream:InputStream,private val stop:()->Unit,private val release:()->Unit):Closeable {
    /** For a body whose release also ends a blocked read, as a plain stream does. */
    constructor(code:Int,contentRange:String?,stream:InputStream,release:()->Unit):this(code,contentRange,stream,release,release)
    fun abort()=stop()
    override fun close()=release()
}

/**
 * Runs [read] on this body. Cancelling the caller, or a [deadline] above zero passing first, aborts
 * the request so a blocked read ends with an IOException; a read that finishes in time leaves the
 * connection alone so it can be reused.
 */
internal suspend fun <T> RangeBody.guarded(deadline:Long=0,read:suspend ()->T):T = coroutineScope {
    val finished=AtomicBoolean(false)
    val watch=launch(Dispatchers.Default,start=CoroutineStart.UNDISPATCHED) {
        try { if(deadline>0) delay(deadline) else awaitCancellation() }
        finally { if(!finished.get()) abort() }
    }
    try { read() } finally { finished.set(true); watch.cancel() }
}

/**
 * Opens [url] for the bytes [from] to [last], both included. A negative [last] leaves the end open,
 * and from zero with an open end the request asks for the whole file without a Range header.
 */
fun interface RangeFetch {
    fun open(url:String,from:Long,last:Long):RangeBody

    /**
     * [open] for a coroutine: cancelling the caller abandons the request, also while it still
     * connects or waits for the response headers.
     */
    suspend fun request(url:String,from:Long,last:Long=OPEN_END):RangeBody =
        try { runInterruptible(Dispatchers.IO) { open(url,from,last) } }
        catch(e:IOException) {
            // An interrupted open surfaces as an I/O error; report the cancellation instead.
            currentCoroutineContext().ensureActive()
            throw e
        }

    companion object {
        /** [last] for a request that runs to the end of the file. */
        const val OPEN_END=-1L
    }
}

object HttpRangeFetch:RangeFetch {
    internal val client=OkHttpClient.Builder().retryOnConnectionFailure(false)
        .connectTimeout(15,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).build()

    override fun open(url:String,from:Long,last:Long)=openRange(client,url,from,last)
    override suspend fun request(url:String,from:Long,last:Long)=requestRange(client,url,from,last)
}

/**
 * Opens every connection of a fetch on [network] and resolves host names there too, redirects to
 * the CDN included, so a download held to an unmetered network cannot move to another one when
 * the default network changes. It keeps its own connection pool for the same reason.
 */
class NetworkRangeFetch(network:Network):RangeFetch,Closeable {
    private val client=HttpRangeFetch.client.newBuilder()
        .connectionPool(ConnectionPool())
        .socketFactory(network.socketFactory)
        .dns(object:Dns { override fun lookup(hostname:String)=network.getAllByName(hostname).toList() })
        .build()

    override fun open(url:String,from:Long,last:Long)=openRange(client,url,from,last)
    override suspend fun request(url:String,from:Long,last:Long)=requestRange(client,url,from,last)
    override fun close()=client.connectionPool.evictAll()
}

/** The Range header value for [from]..[last], or null for a request of the whole file. */
internal fun rangeHeader(from:Long,last:Long):String? = when {
    last>=0 -> { require(last>=from) { "Empty range" }; "bytes=$from-$last" }
    from>0 -> "bytes=$from-"
    else -> null
}

private fun rangeCall(client:OkHttpClient,url:String,from:Long,last:Long):Call =
    client.newCall(Request.Builder().url(url).apply { rangeHeader(from,last)?.let { header("Range",it) } }.build())

private fun openRange(client:OkHttpClient,url:String,from:Long,last:Long)=
    rangeCall(client,url,from,last).let { rangeBody(it,it.execute()) }

/** Cancelling the caller cancels the call, which also ends a connect or a wait for headers. */
private suspend fun requestRange(client:OkHttpClient,url:String,from:Long,last:Long):RangeBody {
    val call=rangeCall(client,url,from,last)
    val response=suspendCancellableCoroutine<Response> { cont ->
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object:Callback {
            override fun onFailure(call:Call,e:IOException)=cont.resumeWithException(e)
            override fun onResponse(call:Call,response:Response) {
                // A response that arrives after the cancellation is closed, not leaked.
                cont.resume(response) { response.close() }
            }
        })
    }
    return rangeBody(call,response)
}

private fun rangeBody(call:Call,response:Response):RangeBody {
    val body=response.body
    if(body==null) { response.close(); throw ModelFailure("Empty response") }
    return RangeBody(response.code,response.header("Content-Range"),body.byteStream(),{ call.cancel() }) { response.close() }
}

/**
 * The downloaded model under [dir] (filesDir/models, excluded from every backup by the backup
 * rules). A download writes `<file>.part` and resumes it with a Range request; only a file whose
 * size and SHA-256 match the pin is renamed into place, and a `.verified` marker records the check
 * so it is not repeated on every start.
 */
class ModelStore(val dir:File,private val fetch:RangeFetch=HttpRangeFetch,private val freeBytes:(File)->Long={ it.usableSpace }) {
    fun file(model:AsrModel)=File(dir,model.file)
    private fun part(model:AsrModel)=File(dir,model.file+".part")
    private fun marker(model:AsrModel)=File(dir,model.file+".verified")

    fun ready(model:AsrModel)=
        file(model).length()==model.bytes && runCatching { marker(model).readText() }.getOrNull()==model.sha256

    /** The verified model on disk, if any. */
    fun installed():AsrModel? = AsrModel.ALL.firstOrNull(::ready)

    /** Bytes of an unfinished download that the next attempt continues from. */
    fun partial(model:AsrModel)=part(model).length()

    /** Everything the models take, finished or not. */
    fun bytesOnDisk()=dir.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }

    fun delete() { dir.listFiles().orEmpty().forEach { it.delete() } }

    /**
     * Downloads [model], continuing a previous attempt, through [via] when given (else the store's
     * own fetch). [progress] gets the bytes on disk. Cancelling keeps the part file, so the next
     * call resumes it.
     */
    suspend fun download(model:AsrModel,via:RangeFetch?=null,progress:(Long)->Unit={}) = withContext(Dispatchers.IO) {
        if(ready(model)) return@withContext
        dir.mkdirs()
        val part=part(model)
        if(part.length()>model.bytes) part.delete()
        var have=part.length()
        if(freeBytes(dir)<model.bytes-have+SPACE_MARGIN) throw ModelFailure("Not enough free space",noSpace=true)
        if(have<model.bytes) {
            (via ?: fetch).request(model.url,have).use { body ->
                val append=when {
                    have>0 && body.code==206 && body.contentRange==contentRange(have,model.bytes) -> true
                    body.code==200 -> false
                    else -> throw ModelFailure("Unexpected response ${body.code} ${body.contentRange.orEmpty()}")
                }
                if(!append) have=0
                progress(have)
                copy(body,part,append,model.bytes) { have=it;progress(it) }
            }
        }
        if(part.length()!=model.bytes) {
            if(part.length()>model.bytes) part.delete()
            throw ModelFailure("Download ended early")
        }
        if(sha256(part)!=model.sha256) {
            part.delete()
            throw ModelFailure("Checksum mismatch")
        }
        val target=file(model)
        target.delete()
        if(!part.renameTo(target)) throw ModelFailure("Could not move the model into place")
        marker(model).writeText(model.sha256)
        // A model replaced by another one is not kept around.
        AsrModel.ALL.filter { it.file!=model.file }.forEach { other ->
            file(other).delete();marker(other).delete();part(other).delete()
        }
    }

    /** Copies [body] onto [part]; cancelling the caller aborts the request, which ends a blocked read. */
    private suspend fun copy(body:RangeBody,part:File,append:Boolean,limit:Long,progress:(Long)->Unit)=body.guarded {
        try {
            FileOutputStream(part,append).use { out ->
                var written=if(append) part.length() else 0L
                val buffer=ByteArray(BUFFER)
                var reported=written
                while(written<limit) {
                    currentCoroutineContext().ensureActive()
                    val n=body.stream.read(buffer,0,minOf(BUFFER.toLong(),limit-written).toInt())
                    if(n<0) break
                    out.write(buffer,0,n)
                    written+=n
                    if(written-reported>=REPORT_STEP || written==limit) { progress(written);reported=written }
                }
                progress(written)
            }
        } catch(e:IOException) {
            // A read cut by cancellation surfaces as a socket error; report the cancellation instead.
            currentCoroutineContext().ensureActive()
            throw e
        }
    }

    private suspend fun sha256(file:File):String {
        val md=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer=ByteArray(BUFFER)
            while(true) {
                currentCoroutineContext().ensureActive()
                val n=input.read(buffer)
                if(n<0) break
                md.update(buffer,0,n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val SPACE_MARGIN=64L*1024*1024
        private const val BUFFER=64*1024
        private const val REPORT_STEP=1L*1024*1024
        fun contentRange(from:Long,total:Long)="bytes $from-${total-1}/$total"
    }
}
