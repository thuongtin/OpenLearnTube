package org.openlearntube

/** One upload as a channel listing shows it, before it is merged into the cache. */
data class ListedVideo(val id:String,val title:String,val seconds:Long,val published:Long,val approximate:Boolean,
                       val captions:CaptionState=CaptionState.UNKNOWN)

/** The first page of a channel's uploads, newest first, as the source lists them. */
data class ChannelPage(val id:String,val name:String,val handle:String?,val videos:List<ListedVideo>)

/** Pure rules that keep the local upload cache stable across refreshes. */
internal object FeedMerge {
    /** The most uploads kept per channel; older ones are dropped from the cache only. */
    const val KEEP=60

    /** Caption knowledge never goes back to unknown; a newer answer from the source replaces an older one. */
    fun captions(old:CaptionState,fresh:CaptionState)=if(fresh==CaptionState.UNKNOWN) old else fresh

    /**
     * An exact date always wins. Between two approximate dates the older reading is kept: "2 hours ago"
     * read yesterday is more precise than "1 day ago" read today, and keeping it stops the order shifting.
     * A missing date ([MISSING]) never replaces a known one, and any known date replaces a missing one.
     */
    fun published(old:FeedVideo,fresh:ListedVideo):Pair<Long,Boolean> = when {
        fresh.published<=MISSING -> old.published to old.approximate
        old.published<=MISSING -> fresh.published to fresh.approximate
        !fresh.approximate -> fresh.published to false
        !old.approximate -> old.published to false
        else -> old.published to true
    }

    /** The listing gave no upload date. Such uploads sort last and never move a known date. */
    const val MISSING=0L

    /**
     * Listing text such as "1 month ago" gives many uploads the same time. The listing itself is
     * newest first, so approximate times are nudged to keep that order. Exact times and missing dates
     * are left alone, and a missing date does not bound the uploads listed after it.
     */
    fun ordered(videos:List<ListedVideo>):List<ListedVideo> {
        var previous=Long.MAX_VALUE
        return videos.map { v ->
            if(v.published<=MISSING) return@map v
            val next=if(v.approximate && v.published>=previous) v.copy(published=(previous-1).coerceAtLeast(MISSING+1)) else v
            previous=minOf(previous,next.published)
            next
        }
    }

    /**
     * Merges a freshly listed page of [channel] into its [old] cached rows.
     * Uploads already owned by another channel ([elsewhere]) stay with that channel, duplicates in the
     * page keep their first listing, and the result holds at most [keep] rows, newest first.
     * Rows with the same date keep the page's own order, so refreshing an unchanged page keeps the
     * same rows even when undated uploads compete for the last places. New rows read as seen at
     * [now] minus their position on the page, so the stored order matches the listing too.
     */
    fun merge(channel:String,old:List<FeedVideo>,page:List<ListedVideo>,elsewhere:Set<String>,now:Long,keep:Int=KEEP):List<FeedVideo> {
        val byId=old.filter { it.channel==channel }.associateBy { it.id }.toMutableMap()
        val fresh=ordered(page.filter { it.id !in elsewhere }.distinctBy { it.id })
        val position=HashMap<String,Int>()
        for((i,v) in fresh.withIndex()) {
            position[v.id]=i
            val before=byId[v.id]
            byId[v.id]=if(before==null) FeedVideo(v.id,channel,v.title,v.seconds,v.published,v.approximate,v.captions.code,now-i)
            else {
                val (at,approximate)=published(before,v)
                before.copy(
                    title=v.title.ifBlank { before.title },
                    seconds=if(v.seconds>0) v.seconds else before.seconds,
                    published=at,approximate=approximate,
                    captions=captions(CaptionState.of(before.captions),v.captions).code,
                )
            }
        }
        val listedFirst=compareByDescending<FeedVideo> { it.published }.thenBy { position[it.id] ?: Int.MAX_VALUE }.then(newestFirst)
        return byId.values.sortedWith(listedFirst).take(keep.coerceAtLeast(0))
    }

    val newestFirst:Comparator<FeedVideo> = compareByDescending<FeedVideo> { it.published }.thenByDescending { it.seen }.thenBy { it.id }
}

/** What the list marks on an upload, from local history only. */
enum class StudyMark { NONE, OPENED, STUDIED }

internal fun studyMark(id:String,opened:Set<String>,studied:Set<String>)=when(id) {
    in studied -> StudyMark.STUDIED
    in opened -> StudyMark.OPENED
    else -> StudyMark.NONE
}
