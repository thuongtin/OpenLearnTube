package org.openlearntube

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The channel cache against a real Room database, as the app opens it. */
class ChannelStoreTest {
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),StudyDb::class.java).build()
    private val channels=db.channels()
    private val a="UCHaHD477h-FeBbVh9Sh7syA"
    private val b="UCz4tgANd4yy8Oe0iXCdSWfA"

    @After fun close() = db.close()

    private fun listed(id:String,at:Long,approximate:Boolean=true)=ListedVideo(id,"title $id",120,at,approximate)

    @Test fun followIsIdempotentAndUnfollowKeepsLearningData() { runBlocking {
        assertTrue(channels.follow(Channel(a,"BBC",added=1)))
        assertFalse(channels.follow(Channel(a,"Renamed",added=2)))
        assertEquals(1,channels.followAll(listOf(Channel(a,"BBC",added=3),Channel(b,"Rachel",added=3))))
        assertEquals(listOf("BBC","Rachel"),channels.channels().first().map { it.name })
        db.dao().visit(Lesson("vid00000001","Lesson",5,9))
        channels.store(ChannelPage(a,"BBC Learning English","bbclearningenglish",listOf(listed("vid00000001",50),listed("vid00000002",40))),now=100)
        assertEquals(2,channels.feed().first().size)
        channels.unfollow(a)
        assertNull(channels.channel(a))
        assertTrue(channels.feed().first().isEmpty())
        assertEquals(5L,db.dao().lesson("vid00000001")?.position)
    } }

    @Test fun storeMergesPrunesAndNamesTheChannel() { runBlocking {
        channels.follow(Channel(a,"Old name",added=1))
        channels.follow(Channel(b,"Other",added=1))
        assertEquals(1,channels.store(ChannelPage(b,"Other",null,listOf(listed("shared00001",500))),now=10))
        val page=(0 until FeedMerge.KEEP+5).map { listed("vid${it.toString().padStart(8,'0')}",10_000L-it) }+listed("shared00001",1)
        assertEquals(FeedMerge.KEEP,channels.store(ChannelPage(a,"BBC Learning English","bbc",page),now=20))
        val mine=channels.uploads(a).first()
        assertEquals(FeedMerge.KEEP,mine.size)
        assertTrue(mine.all { it.channelName=="BBC Learning English" })
        // An upload already listed under another channel stays there.
        assertEquals(b,channels.video("shared00001")?.channel)
        val stored=channels.channel(a)!!
        assertEquals("BBC Learning English",stored.name)
        assertEquals("bbc",stored.handle)
        assertEquals(20L,stored.refreshed)
        // A second refresh with one new upload reports only that one.
        assertEquals(1,channels.store(ChannelPage(a,"BBC Learning English",null,listOf(listed("brandnew001",20_000L))+page),now=30))
        assertEquals("bbc",channels.channel(a)?.handle)
        assertEquals("brandnew001",channels.feed().first().first().video.id)
    } }

    @Test fun pageForAnUnfollowedChannelIsDropped() { runBlocking {
        assertEquals(0,channels.store(ChannelPage(a,"BBC",null,listOf(listed("vid00000001",1))),now=1))
        assertTrue(channels.feed().first().isEmpty())
    } }

    @Test fun captionKnowledgeOnlyGrows() { runBlocking {
        channels.follow(Channel(a,"BBC",added=1))
        channels.store(ChannelPage(a,"BBC",null,listOf(listed("vid00000001",1))),now=1)
        assertTrue(channels.learnCaptions("vid00000001",CaptionState.EN_AUTO))
        assertFalse(channels.learnCaptions("vid00000001",CaptionState.UNKNOWN))
        // A refresh that lists the upload again does not forget what was learned.
        channels.store(ChannelPage(a,"BBC",null,listOf(listed("vid00000001",1))),now=2)
        assertEquals(CaptionState.EN_AUTO.code,channels.video("vid00000001")?.captions)
        assertFalse(channels.learnCaptions("not-cached0",CaptionState.EN_MANUAL))
    } }

    @Test fun problemsAreRecordedAndClearedByTheNextListing() { runBlocking {
        channels.follow(Channel(a,"BBC",added=1))
        channels.problem(a,ChannelProblem.UNAVAILABLE,at=5)
        assertEquals(ChannelProblem.UNAVAILABLE,channels.channel(a)?.problem)
        channels.store(ChannelPage(a,"BBC",null,emptyList()),now=6)
        assertEquals(ChannelProblem.NONE,channels.channel(a)?.problem)
        // Never-refreshed channels come first, then the least recently refreshed.
        channels.follow(Channel(b,"Other",added=1))
        assertEquals(listOf(b,a),channels.refreshOrder().map { it.id })
    } }
}
