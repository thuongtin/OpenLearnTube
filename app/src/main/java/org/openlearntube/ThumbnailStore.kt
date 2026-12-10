package org.openlearntube

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * The still image of each listed upload, fetched once and kept on disk. A few fetches run at a time,
 * the same image is never fetched twice at once, nothing is fetched without a network, and an image
 * the source could not give is not asked for again until the app restarts.
 */
internal class ThumbnailStore(
    private val dir:File,
    private val fetch:(String)->ByteArray?,
    private val online:()->Boolean={ true },
    parallel:Int=3,
    /** How many images stay on disk; the least recently shown go first. */
    private val keep:Int=300,
    private val io:CoroutineDispatcher=Dispatchers.IO,
) {
    private val slots=Semaphore(parallel)
    private val locks=HashMap<String,Mutex>()
    private val missing=HashSet<String>()

    private fun lock(id:String)=synchronized(locks) { locks.getOrPut(id) { Mutex() } }
    private fun file(id:String)=File(dir,"$id.jpg")

    /** The image of upload [id], from disk or the source, or null when there is none to show. */
    suspend fun bytes(id:String):ByteArray? {
        if(!ID.matches(id)) return null
        return lock(id).withLock {
            cached(id) ?: run {
                if(synchronized(missing) { id in missing } || !online()) return@withLock null
                val got=slots.withPermit { withContext(io) { runCatching { fetch(id) }.getOrNull() } }
                if(got==null || got.isEmpty() || got.size>MAX_BYTES) { synchronized(missing) { missing+=id }; null }
                else got.also { withContext(io) { store(id,it) } }
            }
        }
    }

    private suspend fun cached(id:String):ByteArray? = withContext(io) {
        val f=file(id)
        if(!f.isFile) null else try { f.readBytes().also { f.setLastModified(System.currentTimeMillis()) } } catch(_:IOException) { null }
    }

    private fun store(id:String,data:ByteArray) {
        try {
            dir.mkdirs()
            val part=File(dir,"$id.part")
            part.writeBytes(data)
            if(!part.renameTo(file(id))) part.delete()
            trim()
        } catch(_:IOException) { /* Not kept: the image is fetched again next time. */ }
    }

    private fun trim() {
        val all=dir.listFiles { f -> f.name.endsWith(".jpg") } ?: return
        if(all.size<=keep) return
        all.sortedBy { it.lastModified() }.take(all.size-keep).forEach { it.delete() }
    }

    companion object {
        val ID=Regex("[A-Za-z0-9_-]{11}")
        /** A list thumbnail is a few tens of kilobytes; anything far larger is not one. */
        const val MAX_BYTES=512*1024
    }
}

/** The medium list image YouTube serves for every video, through the client the NewPipe downloader uses. */
internal object YoutubeThumbnails {
    fun url(id:String)="https://i.ytimg.com/vi/$id/mqdefault.jpg"

    fun fetch(id:String):ByteArray? {
        val request=Request.Builder().url(url(id)).build()
        return YoutubeSource.http.newCall(request).execute().use { response ->
            val body=response.body
            if(!response.isSuccessful || body==null || body.contentLength()>ThumbnailStore.MAX_BYTES) null
            else body.byteStream().use(::readLimited)
        }
    }

    /** Reads at most one byte past the limit, so an oversized body is refused without loading it all. */
    private fun readLimited(input:InputStream):ByteArray? {
        val out=java.io.ByteArrayOutputStream()
        val chunk=ByteArray(16*1024)
        while(out.size()<=ThumbnailStore.MAX_BYTES) {
            val n=input.read(chunk,0,minOf(chunk.size,ThumbnailStore.MAX_BYTES+1-out.size()))
            if(n<0) break
            out.write(chunk,0,n)
        }
        return out.toByteArray().takeIf { it.size<=ThumbnailStore.MAX_BYTES }
    }
}
