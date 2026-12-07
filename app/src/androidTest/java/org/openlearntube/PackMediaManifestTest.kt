package org.openlearntube

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PackMediaManifestTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun audioPackDoesNotOpenWithVideoDeclared() = withPack("audio") { repo, pack, dir, _ ->
        val original = repo.open(pack)
        assertNotNull(original.audio)
        assertNull(original.video)
        val video = File(dir,"video")
        ctx.assets.open("sample/video.mp4").use { input -> video.outputStream().use { input.copyTo(it) } }
        val manifest = File(dir,"lesson.json")
        manifest.writeText(JSONObject(manifest.readText()).put("video",sha(video)).toString())
        val rejected = runCatching { repo.open(pack) }.isFailure
        assertTrue("Audio pack accepted a video file as its playback source",rejected)
    }

    @Test fun audioFileMustNotContainVideo() = withPack("audio") { repo, pack, dir, dao ->
        val sample=Sample.read(ctx)
        val audio=File(dir,"audio")
        val original=sha(audio)
        assertNull(repo.open(pack).video)
        val published=runCatching { repo.download(sample.copy(audio=sample.video),"audio",true){} }.isSuccess
        val entries=dao.forId(pack.source)
        val preserved=entries==listOf(pack) && audio.isFile && sha(audio)==original
        val target=if (published) entries.single() else pack
        try {
            val folder=File(ctx.noBackupFilesDir,"packs/${target.directory}")
            val payload=File(folder,"audio")
            val manifest=File(folder,"lesson.json")
            copySample("video.mp4",payload)
            manifest.writeText(JSONObject(manifest.readText()).put("audio",sha(payload)).toString())
            val reopened=runCatching { repo.open(target) }.getOrNull()
            assertTrue("wrong-role audio was accepted: published=$published reopened=${reopened!=null}",
                !published && reopened==null)
            assertTrue("Failed download replaced the existing audio pack",preserved)
            assertEquals(listOf(pack),dao.forId(pack.source))
        } finally {
            if (target!=pack) repo.remove(target)
        }
    }

    @Test fun splitPictureFileMustNotContainAnotherAudioTrack() = withPack("video") { repo, pack, dir, dao ->
        val sample=Sample.read(ctx)
        val video=File(dir,"video")
        val original=sha(video)
        assertFalse(repo.open(pack).split)
        val published=runCatching { repo.download(sample.copy(split=true),"video",true){} }.isSuccess
        val entries=dao.forId(pack.source)
        val preserved=entries==listOf(pack) && video.isFile && sha(video)==original
        val target=if (published) entries.single() else pack
        try {
            val folder=File(ctx.noBackupFilesDir,"packs/${target.directory}")
            val audio=File(folder,"audio")
            if (!audio.isFile) copySample("audio.m4a",audio)
            val manifest=File(folder,"lesson.json")
            manifest.writeText(JSONObject(manifest.readText()).put("audio",sha(audio)).put("split",true).toString())
            val reopened=runCatching { repo.open(target) }.getOrNull()
            assertTrue("wrong-role split video was accepted: published=$published reopened=${reopened!=null}",
                !published && reopened==null)
            assertTrue("Failed download replaced the existing video pack",preserved)
            assertEquals(listOf(pack),dao.forId(pack.source))
        } finally {
            if (target!=pack) repo.remove(target)
        }
    }

    private fun copySample(name:String,file:File) {
        ctx.assets.open("sample/$name").use { input -> file.outputStream().use { input.copyTo(it) } }
    }

    @Test fun muxedVideoPackMustContainAudioEvenIfItsChecksumMatches() =
        withPack("video") { repo, pack, dir, dao ->
            val original = repo.open(pack)
            assertTrue(!original.split && original.audio==null && original.video!=null && original.vi!=null)
            val card=dao.save(Card(source=pack.source,title=pack.title,start=3000,end=6000,
                sentence="A train ticket",lo=8,hi=14,gloss="Vé.",createdDay=10))
            assertTrue(dao.grade(card,0,5,10))
            val before=dao.schedule(card)
            val video=File(dir,"video")
            val manifest=File(dir,"lesson.json")
            val silent=File(dir,"silent-control.mp4")
            copyVideoTrack(video,silent)
            assertTrue(silent.renameTo(video))
            val body=JSONObject(manifest.readText()).put("video",sha(video))
            manifest.writeText(body.toString())

            val silentRejected=runCatching { repo.open(pack) }.isFailure
            val audio=File(dir,"audio")
            ctx.assets.open("sample/audio.m4a").use { input -> audio.outputStream().use { input.copyTo(it) } }
            body.put("audio",sha(audio)).put("split",true)
            manifest.writeText(body.toString())
            val valid=repo.open(pack)
            assertTrue(valid.split && valid.audio!=null && valid.video!=null && valid.vi!=null)

            body.put("split",false)
            manifest.writeText(body.toString())
            val contradicted=runCatching { repo.open(pack) }.isFailure
            assertEquals(before,dao.schedule(card))
            assertNotNull(dao.card(card))
            assertEquals(listOf(pack),dao.forId(pack.source))
            assertTrue("A silent video file was accepted as a complete video-with-sound pack",silentRejected)
            assertTrue("A split pack was accepted after its split flag was lost",contradicted)
        }

    private fun withPack(kind:String, checks:suspend CoroutineScope.(DownloadRepository,OfflinePack,File,StudyDao)->Unit):Unit =
        runBlocking {
            val db=Room.inMemoryDatabaseBuilder(ctx,StudyDb::class.java).build()
            val dao=db.dao()
            val repo=DownloadRepository(ctx,dao)
            var pack:OfflinePack?=null
            try {
                val fixture=repo.download(Sample.read(ctx),kind,true){}
                pack=fixture
                checks(repo,fixture,File(ctx.noBackupFilesDir,"packs/${fixture.directory}"),dao)
            } finally {
                try { pack?.let { repo.remove(it) } } finally { db.close() }
            }
        }

    private fun sha(file:File)=MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        .joinToString("") { "%02x".format(it) }

    // Build a real MP4 with the fixture's original video samples and no audio track.
    private fun copyVideoTrack(source:File,dest:File) {
        val extractor=MediaExtractor()
        try {
            extractor.setDataSource(source.path)
            val track=(0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/")==true
            }
            val muxer=MediaMuxer(dest.path,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                val output=muxer.addTrack(extractor.getTrackFormat(track))
                muxer.start()
                extractor.selectTrack(track)
                val bytes=ByteBuffer.allocate(256*1024)
                val info=MediaCodec.BufferInfo()
                // Repeat an independent sync sample at a new timestamp. No B-frames are
                // muxed, so the same valid video-only control works on API 24 too.
                extractor.seekTo(0,MediaExtractor.SEEK_TO_NEXT_SYNC)
                assertTrue(extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0)
                val size=extractor.readSampleData(bytes,0)
                assertTrue(size>0)
                for(timestamp in listOf(0L,1_000_000L)) {
                    info.set(0,size,timestamp,MediaCodec.BUFFER_FLAG_KEY_FRAME)
                    muxer.writeSampleData(output,bytes,info)
                }
                muxer.stop()
            } finally { muxer.release() }
        } finally { extractor.release() }
    }
}
