package org.openlearntube

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.UUID

private const val EBML_HEADER_ID=0x1a45dfa3
private const val EBML_SEGMENT_ID=0x18538067L
private const val EBML_MAX_CHILD_HEADERS=4096
private const val EBML_TRUNCATED="Tệp WebM chưa đủ dữ liệu."

// See RFC 8794 sections 4 and 6: Element IDs keep the marker, sizes do not.
private fun RandomAccessFile.ebmlVint(length:Long,id:Boolean=false):Long? {
    check(filePointer<length) { EBML_TRUNCATED }
    val first=readUnsignedByte()
    check(first!=0) { EBML_TRUNCATED }
    var marker=0x80
    var width=1
    while(first and marker==0) { marker=marker ushr 1; width++ }
    check((!id || width<=4) && length-filePointer>=width-1) { EBML_TRUNCATED }
    var value=(if(id) first else first and (marker-1)).toLong()
    repeat(width-1) { value=(value shl 8) or readUnsignedByte().toLong() }
    return value.takeUnless { !id && it==(1L shl (7*width))-1 }
}

// A declared Segment or child extent can detect truncation even without Content-Length.
// Unknown-size children require schema-aware parsing; leave them to the extractor.
// Boundary-aligned EOF cannot prove completeness without an independent length.
private fun RandomAccessFile.verifyEbmlExtent(length:Long) {
    fun skip(size:Long?) {
        check(size!=null && size<=length-filePointer) { EBML_TRUNCATED }
        seek(filePointer+size)
    }
    skip(ebmlVint(length)) // EBML Header, after its ID.
    while(filePointer<length) {
        val id=ebmlVint(length,id=true)
        val size=ebmlVint(length)
        if(id==EBML_SEGMENT_ID) {
            if(size!=null) {
                check(size<=length-filePointer) { EBML_TRUNCATED }
            } else {
                // Bound work for inputs with many tiny elements. Only walk direct Segment children.
                repeat(EBML_MAX_CHILD_HEADERS) {
                    if(filePointer==length) return
                    ebmlVint(length,id=true)
                    val child=ebmlVint(length) ?: return
                    skip(child)
                }
            }
            return
        }
        skip(size)
    }
    error(EBML_TRUNCATED)
}

// Track metadata can survive a truncated fast-start MP4. Check declared top-level box boundaries,
// even when HTTP ended cleanly and neither the origin nor the extractor advertised byte length.
internal fun verifyContainerExtents(file:File) {
    RandomAccessFile(file,"r").use { media ->
        val length=media.length()
        if(length<4)return
        if(media.readInt()==EBML_HEADER_ID) {
            media.verifyEbmlExtent(length)
            return
        }
        if(length<8 || media.readInt()!=0x66747970)return // ftyp: leave other containers to their own extractor.
        media.seek(0)
        while(media.filePointer<length) {
            val offset=media.filePointer
            val remaining=length-offset
            check(remaining>=8) { "Tệp MP4 chưa đủ dữ liệu." }
            val compactSize=media.readInt().toLong() and 0xffffffffL
            val type=media.readInt()
            val headerSize=(if(compactSize==1L)16L else 8L)+(if(type==0x75756964)16L else 0L)
            check(remaining>=headerSize) { "Tệp MP4 chưa đủ dữ liệu." }
            val size=when(compactSize) {
                0L -> remaining // A top-level box with size zero extends to EOF.
                1L -> media.readLong()
                else -> compactSize
            }
            check(size in headerSize..remaining) { "Tệp MP4 chưa đủ dữ liệu." }
            media.seek(offset+size)
        }
    }
}

data class Transfer(val bytes:Long,val total:Long?,val finalizing:Boolean=false)
internal data class PackFileStamp(val exists:Boolean,val bytes:Long,val modified:Long)
class DownloadRepository(private val ctx:Context,private val dao:StudyDao, private val freeBytes:(File)->Long={it.usableSpace}) {
    private val root = File(ctx.noBackupFilesDir,"packs").apply { mkdirs() }
    companion object {
        private val lock=Mutex()
        private val bulk=okhttp3.OkHttpClient.Builder().retryOnConnectionFailure(false)
            .connectTimeout(15,java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30,java.util.concurrent.TimeUnit.SECONDS).build()
    }
    private suspend fun readRemote(url:String,action:suspend (okhttp3.Response)->Unit)=coroutineScope {
        val call=bulk.newCall(Request.Builder().url(url).build())
        val cancelWatch=launch(Dispatchers.Default,start=CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() } finally { call.cancel() }
        }
        try {
            call.execute().use { action(it) }
        } catch (e: java.io.IOException) {
            // Closing a blocked OkHttp read during user cancellation can surface as a socket error.
            // Preserve job cancellation, but leave genuine transport failures unchanged.
            currentCoroutineContext().ensureActive()
            throw e
        } finally { cancelWatch.cancel() }
    }
    private suspend fun digest(file:File):String {
        val job=currentCoroutineContext()
        job.ensureActive()
        return file.inputStream().use { input ->
            val md=MessageDigest.getInstance("SHA-256"); val buf=ByteArray(65536)
            // Check between reads so an obsolete Library validation doesn't scan the rest of the pack.
            while(true) {
                job.ensureActive()
                val n=input.read(buf)
                if(n<0) break
                md.update(buf,0,n)
            }
            job.ensureActive()
            md.digest().joinToString("") { "%02x".format(it) }
        }
    }
    // Word timing rides as an optional fourth element of each line and "model" marks captions made
    // on the device; packs written before either existed read the same as before.
    private fun track(t:Track) = JSONObject().put("lang",t.language).put("auto",t.auto).apply { t.model?.let { put("model",it) } }.put("lines",JSONArray().apply {
        t.lines.forEach { l -> put(JSONArray().put(l.start).put(l.end).put(l.text).apply {
            if(l.words.isNotEmpty()) put(JSONArray().apply { l.words.forEach { put(it.start); put(it.end) } })
        }) }
    })
    private fun track(j:JSONObject) = Track(j.getString("lang"),j.getBoolean("auto"),j.getJSONArray("lines").let { a ->
        (0 until a.length()).map { a.getJSONArray(it).let { v ->
            val line=Line(v.getLong(0),v.getLong(1),v.getString(2))
            val flat=v.optJSONArray(3)
            val words=if(flat==null) emptyList() else (0 until flat.length()/2).map { k -> WordTime(flat.getLong(2*k),flat.getLong(2*k+1)) }
            if(TimedLines.valid(line,words)) line.copy(words=words) else line
        } }
    },j.optString("model").takeIf { it.isNotEmpty() })
    // Caption validity is independent of the stored hashes for the media files.
    private fun requireStudyTrack(t:Track,language:String):Track {
        check(t.language==language && t.lines.isNotEmpty() && t.lines.withIndex().all { (i,cue) ->
            cue.start>=0 && cue.end>cue.start && cue.text.isNotBlank() &&
                (i==0 || cue.start>=t.lines[i-1].start)
        }) { "Gói có phụ đề học không hợp lệ." }
        return t
    }

    private fun tracks(file:File):Set<String> {
        val x=MediaExtractor()
        return try { x.setDataSource(file.path); (0 until x.trackCount).mapNotNull { x.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.substringBefore('/') }.toSet() }
        finally { x.release() }
    }
    private fun requireMediaTracks(file:File,key:String,muxed:Boolean) {
        val media=tracks(file)
        val sound="audio" in media
        val picture="video" in media
        // Media3 discovers tracks inside each file, not just those named in the manifest.
        // A split picture file must not compete with the separate audio source.
        val matches=when(key) {
            "audio" -> sound && !picture
            "video" -> picture && sound==muxed
            else -> false
        }
        check(matches) { "Track hình/tiếng không khớp loại gói." }
    }

    suspend fun download(v:Video,kind:String,includeVi:Boolean,report:suspend (Transfer)->Unit):OfflinePack = withContext(Dispatchers.IO) { lock.withLock {
        require(kind in setOf("audio","video"))
        val en=requireStudyTrack(requireNotNull(v.en) { "Thiếu lời EN để học ngoại tuyến." },"en")
        val vi=if(includeVi) v.vi?.let { requireStudyTrack(it,"vi") } else null
        val uuid=UUID.randomUUID().toString()
        val stage=File(root,"$uuid.part").apply { check(mkdir()) }
        val final=File(root,uuid)
        var committed=false
        try {
            val files=linkedMapOf<String,String>()
            if(kind=="video") files["video"]=requireNotNull(v.video) { "Không có video." }
            if(kind=="audio" || v.split) files["audio"]=requireNotNull(v.audio) { "Không có luồng âm thanh." }
            val manifest=JSONObject().put("en",track(en)).put("split",kind=="video" && v.split)
            if(vi!=null) manifest.put("vi",track(vi))
            var finished=0L
            files.entries.forEachIndexed { index, (name,url) ->
                val f=File(stage,name)
                suspend fun copy(input:InputStream,length:Long) {
                    require(length<0 || freeBytes(stage) > length+1024*1024) { "Không đủ dung lượng." }
                    val total=if(index==files.size-1 && length>0) finished+length else null
                    val buf=ByteArray(65536); var count=0L; var last=0L
                    f.outputStream().use { out ->
                        while(true) { currentCoroutineContext().ensureActive(); val n=input.read(buf); if(n<0) break
                            out.write(buf,0,n); count+=n
                            if(count-last>=131072 || last==0L) { report(Transfer(finished+count,total)); last=count }
                        }
                    }
                    check(count>0 && (length<0 || length==count)) { "Tệp tải chưa đủ." }
                    finished+=count; report(Transfer(finished,total))
                }
                if(url.startsWith("asset:///sample/")) {
                    ctx.assets.open(url.removePrefix("asset:///")).use { copy(it,it.available().toLong()) }
                } else {
                    require(url.startsWith("https://"))
                    readRemote(url) { response ->
                        check(response.isSuccessful) { "Tải thất bại: HTTP ${response.code}" }
                        val body=requireNotNull(response.body)
                        if(response.code==206) {
                            val bytes=body.contentLength()
                            check(bytes>0 && response.header("Content-Range")=="bytes 0-${bytes-1}/$bytes") { "Nguồn chỉ trả một phần tệp." }
                        }
                        body.byteStream().use { copy(it,body.contentLength()) }
                        val expected=if(name=="audio") v.audioBytes else v.videoBytes
                        check(expected==null || f.length()==expected) { "Dung lượng tệp khác metadata nguồn." }
                    }
                }
                verifyContainerExtents(f)
                requireMediaTracks(f,name,muxed=name=="video" && !v.split)
                manifest.put(name,digest(f))
            }
            File(stage,"lesson.json").writeText(manifest.toString())
            val p=OfflinePack(v.id,kind,uuid,v.title)
            val old=dao.forId(v.id).find { it.kind==kind }
            // Publish the end of the cancellable phase before the filesystem/Room commit.
            report(Transfer(finished,finished,finalizing=true))
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) {
                check(stage.renameTo(final)); dao.record(p); committed=true
                old?.let { File(root,it.directory).deleteRecursively() }
            }
            p
        } finally { stage.deleteRecursively(); if(!committed) final.deleteRecursively() }
    } }
    // A cheap cache key for the screen only. Playback still performs the full digest check in open().
    internal fun stamp(p:OfflinePack):List<PackFileStamp> =
        File(root,p.directory).let { dir ->
            listOf("lesson.json","audio","video").map { name ->
                val file=File(dir,name)
                PackFileStamp(file.isFile,file.length(),file.lastModified())
            }
        }

    suspend fun open(p:OfflinePack):Video {
        currentCoroutineContext().ensureActive()
        val dir=File(root,p.directory); val j=JSONObject(File(dir,"lesson.json").readText())
        val split=j.getBoolean("split")
        val hasVideo=j.has("video")
        val hasAudio=j.has("audio")
        check((p.kind=="audio" && hasAudio && !hasVideo && !split) ||
            (p.kind=="video" && hasVideo && hasAudio==split)) { "Cấu hình track của gói không hợp lệ." }
        val en=requireStudyTrack(track(j.getJSONObject("en")),"en")
        val vi=if(j.has("vi"))requireStudyTrack(track(j.getJSONObject("vi")),"vi") else null
        suspend fun uri(key:String):String {
            val f=File(dir,key)
            check(f.isFile) { "Gói hỏng: $key." }
            verifyContainerExtents(f)
            check(digest(f)==j.getString(key)) { "Gói hỏng: $key." }
            // A matching digest does not prove the file contains the promised track.
            requireMediaTracks(f,key,muxed=key=="video" && !split)
            currentCoroutineContext().ensureActive()
            return Uri.fromFile(f).toString()
        }
        val v=if(hasVideo) uri("video") else null
        val a=if(hasAudio) uri("audio") else null
        return Video(p.source,p.title,v,a,split,en,vi)
    }
    suspend fun remove(p:OfflinePack)=withContext(Dispatchers.IO) { lock.withLock { if(dao.forget(p.source,p.kind,p.directory)==1) File(root,p.directory).deleteRecursively() } }
    suspend fun cleanup()=withContext(Dispatchers.IO) { lock.withLock { val known=dao.directories().toSet()
        root.listFiles()?.filter { it.name.endsWith(".part") || (runCatching { UUID.fromString(it.name) }.isSuccess && it.name !in known) }?.forEach { it.deleteRecursively() } } }
}
object Sample {
    const val id="sample-local"
    fun read(ctx:Context):Video {
        fun t(lang:String)=Track(lang,false,Transcript.parse(ctx.assets.open("sample/$lang.ttml").bufferedReader().use { it.readText() }))
        return Video(id,"Bài mẫu cục bộ: At the station","asset:///sample/video.mp4","asset:///sample/audio.m4a",false,t("en"),t("vi"))
    }
}
