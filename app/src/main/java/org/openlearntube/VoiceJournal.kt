package org.openlearntube

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.UUID

internal class VoiceJournal(private val root:File,lesson:String,cue:Line) {
    private val prefix=MessageDigest.getInstance("SHA-256")
        .digest("${cue.start}:${cue.end}:${lesson.length}:$lesson:${cue.text}".toByteArray())
        .joinToString("") { "%02x".format(it) }+"_"

    fun list()=root.listFiles().orEmpty().filter { it.name.startsWith(prefix) && it.extension=="wav" }
        .sortedByDescending { it.lastModified() }

    fun writer():(ShortArray)->Unit {
        val epoch=generation.get()
        return { data ->
            synchronized(Companion) {
                check(epoch==generation.get())
                save(data)
                changes.value++
            }
        }
    }

    private fun save(data:ShortArray) {
        require(data.size in 1..320000)
        check(root.mkdirs() || root.isDirectory)
        val id=prefix+UUID.randomUUID()
        val tmp=File(root,"$id.tmp")
        try {
            val bytes=ByteBuffer.allocate(data.size*2).order(ByteOrder.LITTLE_ENDIAN)
            bytes.asShortBuffer().put(data)
            tmp.outputStream().use { it.write(Pcm.header(data.size.toLong())); it.write(bytes.array()) }
            check(tmp.renameTo(File(root,"$id.wav")))
        } finally { tmp.delete() }
    }

    fun remove(clip:File?):Boolean {
        if(clip!=null) {
            val removed=clip in list() && clip.delete()
            if(removed) changes.value++
            return removed
        }
        return clear(root)
    }

    companion object {
        val changes=kotlinx.coroutines.flow.MutableStateFlow(0L)
        private val generation=java.util.concurrent.atomic.AtomicLong()
        @Synchronized fun clear(root:File):Boolean {
            generation.incrementAndGet()
            val cleared=if(!root.exists()) true else {
                val items=root.listFiles()
                items!=null && items.map { it.delete() }.all { it }
            }
            changes.value++
            return cleared
        }
    }
}
