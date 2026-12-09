package org.openlearntube

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** A followed YouTube channel, stored only on this device. [id] is the stable UC channel ID. */
@Entity data class Channel(
    @PrimaryKey val id:String,
    val name:String,
    val handle:String?=null,
    val added:Long,
    /** When the last refresh of this channel finished, successfully or not. */
    val refreshed:Long?=null,
    /** A [ChannelProblem] code from the last refresh. */
    val problem:Int=ChannelProblem.NONE,
) {
    val url get()=channelUrl(id)
}

internal object ChannelProblem {
    const val NONE=0
    /** The source says the channel no longer exists or cannot be shown. */
    const val UNAVAILABLE=1
}

internal fun channelUrl(id:String)="https://www.youtube.com/channel/$id"

/**
 * One recent upload of a followed channel. Only listing metadata: no stream or caption location.
 * [published] is exact when [approximate] is false; otherwise it is derived from text such as "2 days ago".
 * [seen] is when this device first listed the video.
 */
@Entity(
    indices=[Index("channel"),Index("published")],
    foreignKeys=[ForeignKey(entity=Channel::class,parentColumns=["id"],childColumns=["channel"],onDelete=ForeignKey.CASCADE)],
)
data class FeedVideo(
    @PrimaryKey val id:String,
    val channel:String,
    val title:String,
    val seconds:Long,
    val published:Long,
    val approximate:Boolean,
    /** A [CaptionState] code. */
    val captions:Int=CaptionState.UNKNOWN.code,
    val seen:Long,
)

/** What this device knows about the English captions of one video. */
enum class CaptionState(val code:Int) {
    UNKNOWN(0),
    /** The source has listed English captions written by a person. */
    EN_MANUAL(1),
    /** The source has listed only automatic English captions. */
    EN_AUTO(2),
    /** The source has answered with a playable video and no English captions. */
    NO_EN(3);
    val hasEnglish get()=this==EN_MANUAL || this==EN_AUTO
    companion object {
        fun of(code:Int)=entries.firstOrNull { it.code==code } ?: UNKNOWN
    }
}

/** One cached upload with the current name of its channel. */
data class FeedRow(@Embedded val video:FeedVideo,val channelName:String)

@Dao abstract class ChannelDao {
    @Query("SELECT * FROM Channel ORDER BY name COLLATE NOCASE, id") abstract fun channels():Flow<List<Channel>>
    @Query("SELECT * FROM Channel ORDER BY refreshed IS NOT NULL, refreshed, id") abstract suspend fun refreshOrder():List<Channel>
    @Query("SELECT * FROM Channel WHERE id=:id") abstract suspend fun channel(id:String):Channel?
    @Query("SELECT id FROM Channel") abstract suspend fun ids():List<String>
    @Insert(onConflict=OnConflictStrategy.IGNORE) abstract suspend fun insert(c:Channel):Long
    /** Returns false when the channel was already followed; the existing row is kept as it is. */
    suspend fun follow(c:Channel)=insert(c)!=-1L
    /** Follows every channel not yet followed and returns how many were new. */
    @Transaction open suspend fun followAll(rows:List<Channel>):Int = rows.count { insert(it)!=-1L }
    /** Unfollowing also removes the cached uploads of that channel; learning data is untouched. */
    @Query("DELETE FROM Channel WHERE id=:id") abstract suspend fun remove(id:String)
    @Transaction open suspend fun unfollow(id:String) { clear(id); remove(id) }

    @Query("SELECT FeedVideo.*, Channel.name AS channelName FROM FeedVideo JOIN Channel ON Channel.id=FeedVideo.channel " +
        "ORDER BY published DESC, seen DESC, FeedVideo.id LIMIT :limit")
    abstract fun feed(limit:Int=FEED_LIMIT):Flow<List<FeedRow>>
    @Query("SELECT FeedVideo.*, Channel.name AS channelName FROM FeedVideo JOIN Channel ON Channel.id=FeedVideo.channel " +
        "WHERE channel=:id ORDER BY published DESC, seen DESC, FeedVideo.id")
    abstract fun uploads(id:String):Flow<List<FeedRow>>
    @Query("SELECT * FROM FeedVideo WHERE channel=:id") abstract suspend fun stored(id:String):List<FeedVideo>
    @Query("SELECT id FROM FeedVideo WHERE channel!=:id AND id IN (:ids)") abstract suspend fun ownedElsewhere(id:String,ids:List<String>):List<String>
    @Query("SELECT * FROM FeedVideo WHERE id=:id") abstract suspend fun video(id:String):FeedVideo?
    @Upsert abstract suspend fun put(rows:List<FeedVideo>)
    @Query("DELETE FROM FeedVideo WHERE channel=:id AND id NOT IN (:keep)") abstract suspend fun prune(id:String,keep:List<String>)
    @Query("DELETE FROM FeedVideo WHERE channel=:id") abstract suspend fun clear(id:String)
    @Query("UPDATE Channel SET name=:name, handle=COALESCE(:handle,handle), refreshed=:at, problem=0 WHERE id=:id")
    abstract suspend fun refreshed(id:String,name:String,handle:String?,at:Long)
    @Query("UPDATE Channel SET refreshed=:at, problem=:problem WHERE id=:id") abstract suspend fun problem(id:String,problem:Int,at:Long)
    @Query("UPDATE FeedVideo SET captions=:code WHERE id=:id") abstract suspend fun setCaptions(id:String,code:Int)

    /**
     * Merges one fetched channel page into the cache. A page for a channel unfollowed meanwhile
     * is dropped. Returns how many uploads were not listed before.
     */
    @Transaction open suspend fun store(page:ChannelPage,now:Long):Int {
        if(channel(page.id)==null) return 0
        val old=stored(page.id)
        val elsewhere=if(page.videos.isEmpty()) emptySet() else ownedElsewhere(page.id,page.videos.map { it.id }.distinct()).toSet()
        val merged=FeedMerge.merge(page.id,old,page.videos,elsewhere,now)
        if(merged.isEmpty()) clear(page.id) else prune(page.id,merged.map { it.id })
        put(merged)
        refreshed(page.id,page.name,page.handle,now)
        val known=old.mapTo(HashSet()) { it.id }
        return merged.count { it.id !in known }
    }
    /** Records new caption knowledge for a cached upload without ever losing what is known. */
    @Transaction open suspend fun learnCaptions(id:String,state:CaptionState):Boolean {
        val row=video(id) ?: return false
        val next=FeedMerge.captions(CaptionState.of(row.captions),state)
        if(next.code==row.captions) return false
        setCaptions(id,next.code)
        return true
    }
    companion object {
        /** The most uploads shown across all channels. */
        const val FEED_LIMIT=300
    }
}

/** The exact statements Room generates for [Channel] and [FeedVideo]; see app/schemas/.../3.json. */
internal val CHANNEL_TABLES=listOf(
    "CREATE TABLE IF NOT EXISTS `Channel` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `handle` TEXT, `added` INTEGER NOT NULL, " +
        "`refreshed` INTEGER, `problem` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `FeedVideo` (`id` TEXT NOT NULL, `channel` TEXT NOT NULL, `title` TEXT NOT NULL, `seconds` INTEGER NOT NULL, " +
        "`published` INTEGER NOT NULL, `approximate` INTEGER NOT NULL, `captions` INTEGER NOT NULL, `seen` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
        "FOREIGN KEY(`channel`) REFERENCES `Channel`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE INDEX IF NOT EXISTS `index_FeedVideo_channel` ON `FeedVideo` (`channel`)",
    "CREATE INDEX IF NOT EXISTS `index_FeedVideo_published` ON `FeedVideo` (`published`)",
)
