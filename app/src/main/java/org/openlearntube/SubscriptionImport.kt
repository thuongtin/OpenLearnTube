package org.openlearntube

import org.json.JSONException
import org.json.JSONObject

/** One channel read from a subscription export. */
data class ImportedChannel(val id:String,val name:String)

/** What a subscription file contained: usable channels, in file order, and rows that could not be used. */
data class ImportedList(val channels:List<ImportedChannel>,val skipped:Int)

class ImportFormatException:Exception("Unsupported subscription file")

/**
 * Reads the two subscription exports people already have: Google Takeout `subscriptions.csv`
 * and the NewPipe subscription JSON. Parsing is local; it never asks the source anything.
 * Only rows that carry a UC channel ID are used, because a name or handle would need a request.
 */
internal object SubscriptionImport {
    /** Larger files are refused before parsing; a real export of thousands of channels is far smaller. */
    const val MAX_BYTES=5*1024*1024
    /** NewPipe's service ID for YouTube. */
    private const val YOUTUBE_SERVICE=0

    fun parse(text:String):ImportedList {
        val body=text.removePrefix("\uFEFF")
        return if(body.trimStart().startsWith("{")) newPipe(body) else takeout(body)
    }

    fun newPipe(text:String):ImportedList {
        val list=try { JSONObject(text).getJSONArray("subscriptions") } catch(_:JSONException) { throw ImportFormatException() }
        val found=ArrayList<ImportedChannel>()
        var skipped=0
        for(i in 0 until list.length()) {
            val row=list.optJSONObject(i)
            // Other NewPipe services (SoundCloud, PeerTube, ...) are not YouTube channels.
            if(row==null || row.optInt("service_id",-1)!=YOUTUBE_SERVICE) { skipped++; continue }
            val id=(ChannelRef.parse(row.optString("url")) as? ChannelRef.Id)?.id
            if(id==null) { skipped++; continue }
            found+=ImportedChannel(id,row.optString("name").trim().ifEmpty { id })
        }
        return ImportedList(found.distinctBy { it.id },skipped)
    }

    /** Takeout writes `Channel Id,Channel Url,Channel Title` with a header in the account language. */
    fun takeout(text:String):ImportedList {
        val rows=csv(text).filter { row -> row.any { it.isNotBlank() } }
        if(rows.isEmpty()) throw ImportFormatException()
        val found=ArrayList<ImportedChannel>()
        var skipped=0
        for((index,row) in rows.withIndex()) {
            val id=row.getOrNull(0)?.trim()?.takeIf(ChannelRef.id::matches)
                ?: (row.getOrNull(1)?.trim()?.let(ChannelRef::parse) as? ChannelRef.Id)?.id
            if(id==null) {
                // The header row is not a skipped channel.
                if(index>0) skipped++
                continue
            }
            found+=ImportedChannel(id,row.getOrNull(2)?.trim().orEmpty().ifEmpty { id })
        }
        if(found.isEmpty() && skipped==0) throw ImportFormatException()
        return ImportedList(found.distinctBy { it.id },skipped)
    }

    /** RFC 4180 records: quoted fields may hold commas, doubled quotes and line breaks; CRLF or LF ends a record. */
    fun csv(text:String):List<List<String>> {
        val rows=ArrayList<List<String>>()
        var row=ArrayList<String>()
        val field=StringBuilder()
        var quoted=false
        // Whether the current record has started, so a final record of one empty quoted field is kept.
        var open=false
        var i=0
        fun endField() { row.add(field.toString()); field.setLength(0) }
        fun endRow() { endField(); rows.add(row); row=ArrayList(); open=false }
        while(i<text.length) {
            val c=text[i]
            open=true
            if(quoted) {
                if(c=='"') {
                    if(i+1<text.length && text[i+1]=='"') { field.append('"'); i++ } else quoted=false
                } else field.append(c)
            } else when(c) {
                '"' -> if(field.isEmpty()) quoted=true else field.append(c)
                ',' -> endField()
                '\r' -> { if(i+1<text.length && text[i+1]=='\n') i++; endRow() }
                '\n' -> endRow()
                else -> field.append(c)
            }
            i++
        }
        if(open) endRow()
        return rows
    }
}
