package org.openlearntube

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Lesson(@PrimaryKey val id: String, val title: String, val position: Long, val opened: Long)
@Entity data class Bookmark(@PrimaryKey val id:String,val title:String)
@Entity(primaryKeys=["source","language"]) data class CaptionTrack(val source: String, val language: String, val auto: Boolean, val format: String="ttml")
@Entity(primaryKeys=["source","language","ordinal"]) data class Cue(val source:String,val language:String,val ordinal:Int,val start:Long,val end:Long,val text:String)
@Entity(indices=[Index(value=["source","start","end","sentence","lo","hi"], unique=true)])
data class Card(@PrimaryKey(autoGenerate=true) val id:Long=0,val source:String,val title:String,val start:Long,val end:Long,val sentence:String,
                val lo:Int,val hi:Int,val gloss:String,val createdDay:Long,
                @ColumnInfo(defaultValue="''") val note:String="") {
    fun word() = sentence.substring(lo,hi)
    fun cloze() = clozePrompt(sentence,lo,hi)
    /** The cloze with the answers of [cards] saved from this same sentence covered as well. */
    fun cloze(cards:List<Card>) = clozePrompt(sentence,lo,hi,
        cards.filter { it.id!=id && it.sentence==sentence && (it.lo!=lo || it.hi!=hi) }.map { it.lo until it.hi })
}
@Entity(foreignKeys=[ForeignKey(entity=Card::class,parentColumns=["id"],childColumns=["card"],onDelete=ForeignKey.CASCADE)])
data class ReviewState(@PrimaryKey val card:Long,val due:Long,val streak:Int=0,val days:Int=0,val ease:Double=2.5,val revision:Int=0)
@Entity(indices=[Index("card"), Index(value=["card","revision"],unique=true)],foreignKeys=[ForeignKey(entity=Card::class,parentColumns=["id"],childColumns=["card"],onDelete=ForeignKey.CASCADE)])
data class ReviewEvent(@PrimaryKey(autoGenerate=true) val id:Long=0,val card:Long,val revision:Int,val quality:Int,val day:Long,val at:Long)
/**
 * Word timing heard on the device for one caption track of [source]. With [origin] "device" the
 * captions themselves were made on the device; with "source" they are the source's own captions
 * and [cues] fingerprints the exact cues the times were aligned to, so changed captions never show
 * stale highlights. [model] names the model file and revision that heard the words. [body] holds
 * the timed cues in the [TimedLines] format.
 */
@Entity(primaryKeys=["source","language","origin"])
data class WordTiming(val source:String,val language:String,val origin:String,val model:String,val created:Long,val cues:String,val body:String)
@Entity(primaryKeys=["source","kind"]) data class OfflinePack(val source:String,val kind:String,val directory:String,val title:String)
data class Due(val id:Long,val revision:Int)
@Dao abstract class StudyDao {
    @Upsert abstract suspend fun bookmark(b:Bookmark)
    @Query("DELETE FROM Bookmark WHERE id=:id") abstract suspend fun unmark(id:String)
    @Query("SELECT * FROM Bookmark ORDER BY title") abstract fun bookmarks():Flow<List<Bookmark>>
    @Upsert abstract suspend fun visit(v:Lesson)
    @Query("UPDATE Lesson SET position=:position WHERE id=:id") abstract suspend fun position(id:String,position:Long)
    @Query("SELECT * FROM Lesson WHERE id=:id") abstract suspend fun lesson(id:String):Lesson?
    @Query("SELECT * FROM Lesson ORDER BY opened DESC") abstract fun history():Flow<List<Lesson>>
    @Query("DELETE FROM Lesson") abstract suspend fun clearHistory()
    @Upsert abstract suspend fun track(row:CaptionTrack)
    @Insert abstract suspend fun putCues(rows:List<Cue>)
    @Query("DELETE FROM Cue WHERE source=:id AND language=:lang") abstract suspend fun removeCues(id:String,lang:String)
    @Transaction open suspend fun transcript(id:String,t:Track) {
        // Captions made on the device live in WordTiming; the cue cache holds the source's own.
        if(t.model!=null) return
        removeCues(id,t.language); track(CaptionTrack(id,t.language,t.auto))
        putCues(t.lines.mapIndexed { i,l -> Cue(id,t.language,i,l.start,l.end,l.text) })
    }
    @Query("SELECT * FROM CaptionTrack WHERE source=:id AND language=:language")
    abstract suspend fun captionTrack(id:String,language:String):CaptionTrack?
    @Query("SELECT * FROM Cue WHERE source=:id AND language=:language ORDER BY ordinal")
    abstract suspend fun captionCues(id:String,language:String):List<Cue>
    @Transaction open suspend fun savedTranscript(id:String,language:String,auto:Boolean):Track? {
        val saved=captionTrack(id,language)?.takeIf { it.auto==auto && it.format=="ttml" } ?: return null
        val cues=captionCues(id,language)
        if(cues.isEmpty() || cues.withIndex().any { (i,c) ->
            c.ordinal!=i || c.start<0 || c.end<=c.start || c.text.isBlank() ||
                (i>0 && c.start<cues[i-1].start)
        })return null
        return Track(saved.language,saved.auto,cues.map { Line(it.start,it.end,it.text) })
    }
    @Upsert abstract suspend fun timing(row:WordTiming)
    @Query("SELECT * FROM WordTiming WHERE source=:id AND language=:language AND origin=:origin")
    abstract suspend fun timing(id:String,language:String,origin:String):WordTiming?
    @Query("DELETE FROM WordTiming WHERE source=:id") abstract suspend fun forgetTiming(id:String)
    @Query("SELECT * FROM Card ORDER BY id DESC") abstract fun cards():Flow<List<Card>>
    @Query("SELECT * FROM Card WHERE id=:id") abstract suspend fun card(id:Long):Card?
    @Query("SELECT id FROM Card WHERE source=:source AND start=:start AND end=:end AND sentence=:sentence AND lo=:lo AND hi=:hi") abstract suspend fun existing(source:String,start:Long,end:Long,sentence:String,lo:Int,hi:Int):Long
    @Query("SELECT * FROM Card WHERE source=:source AND start=:start AND end=:end AND sentence=:sentence AND lo=:lo AND hi=:hi") abstract suspend fun savedSelection(source:String,start:Long,end:Long,sentence:String,lo:Int,hi:Int):Card?
    @Insert(onConflict=OnConflictStrategy.IGNORE) abstract suspend fun insert(c:Card):Long
    @Query("UPDATE Card SET gloss=:gloss WHERE id=:id") abstract suspend fun edit(id:Long,gloss:String)
    @Query("UPDATE Card SET gloss=:gloss,note=:note WHERE id=:id")
    abstract suspend fun editDetails(id:Long,gloss:String,note:String)
    @Query("DELETE FROM Card WHERE id=:id") abstract suspend fun delete(id:Long)
    @Query("DELETE FROM Card") abstract suspend fun clearCards()
    @Insert abstract suspend fun state(s:ReviewState)
    @Transaction open suspend fun save(c:Card):Long {
        require(c.lo in c.sentence.indices && c.hi in c.lo+1..c.sentence.length)
        val id=insert(c)
        if(id!=-1L) { state(ReviewState(id,c.createdDay)); return id }
        val old=existing(c.source,c.start,c.end,c.sentence,c.lo,c.hi)
        editDetails(old,c.gloss,c.note); return old
    }
    @Query("SELECT card AS id,revision FROM ReviewState WHERE due<=:day ORDER BY due, revision=0, card")
    abstract fun due(day:Long):Flow<List<Due>>
    @Query("SELECT * FROM ReviewState WHERE card=:id") abstract suspend fun schedule(id:Long):ReviewState?
    @Update abstract suspend fun updateState(row:ReviewState)
    @Insert abstract suspend fun log(e:ReviewEvent)
    @Query("SELECT COUNT(*) FROM ReviewEvent WHERE day=:day") abstract fun reviewed(day:Long):Flow<Int>
    @Transaction open suspend fun grade(c:Long,revision:Int,q:Int,day:Long=today()):Boolean {
        val s=schedule(c) ?: return false
        if(s.revision!=revision || s.due>day) return false
        val n=Schedule(s.streak,s.days,s.ease).answer(q)
        updateState(ReviewState(c,day+n.days,n.streak,n.days,n.ease,revision+1))
        log(ReviewEvent(card=c,revision=revision,quality=q,day=day,at=System.currentTimeMillis()))
        return true
    }
    @Upsert abstract suspend fun record(p:OfflinePack)
    @Query("SELECT * FROM OfflinePack ORDER BY title,kind") abstract fun packs():Flow<List<OfflinePack>>
    @Query("SELECT * FROM OfflinePack WHERE source=:id ORDER BY kind DESC") abstract suspend fun forId(id:String):List<OfflinePack>
    @Query("DELETE FROM OfflinePack WHERE source=:source AND kind=:kind AND directory=:directory") abstract suspend fun forget(source:String,kind:String,directory:String):Int
    @Query("SELECT directory FROM OfflinePack") abstract suspend fun directories():List<String>
}
@Database(entities=[Bookmark::class,Lesson::class,CaptionTrack::class,Cue::class,Card::class,ReviewState::class,ReviewEvent::class,OfflinePack::class,
    Channel::class,FeedVideo::class,WordTiming::class],version=5)
abstract class StudyDb:RoomDatabase() {
    abstract fun dao():StudyDao
    abstract fun channels():ChannelDao
    companion object {
        val migration1to2=object:androidx.room.migration.Migration(1,2) {
            override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS Bookmark (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
            }
        }
        /** Adds the followed channels and their cached uploads; every version 2 table is left as it is. */
        val migration2to3=object:androidx.room.migration.Migration(2,3) {
            override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                CHANNEL_TABLES.forEach(db::execSQL)
            }
        }
        /** Adds word timing heard on the device; every version 3 table is left as it is. */
        val migration3to4=object:androidx.room.migration.Migration(3,4) {
            override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `WordTiming` (`source` TEXT NOT NULL, `language` TEXT NOT NULL, `origin` TEXT NOT NULL, " +
                    "`model` TEXT NOT NULL, `created` INTEGER NOT NULL, `cues` TEXT NOT NULL, `body` TEXT NOT NULL, PRIMARY KEY(`source`, `language`, `origin`))")
            }
        }
        val migration4to5=object:androidx.room.migration.Migration(4,5) {
            override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Card ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }
        @Volatile private var instance:StudyDb?=null
        fun get(c:Context):StudyDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(c.applicationContext,StudyDb::class.java,"study.db").addMigrations(migration1to2,migration2to3,migration3to4,migration4to5).build().also { instance=it }
        }
    }
}
