package org.openlearntube

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** A channel named by the learner, before the source has confirmed it. */
sealed interface ChannelRef {
    /** The canonical page the source is asked for. */
    val url:String
    /** The stable UC channel ID; following it needs no request. */
    data class Id(val id:String):ChannelRef { override val url get()=channelUrl(id) }
    /** A handle such as @bbclearningenglish, without the @. */
    data class Handle(val handle:String):ChannelRef { override val url get()="https://www.youtube.com/@$handle" }
    /** A legacy /c/ or /user/ name. */
    data class Legacy(val kind:String,val name:String):ChannelRef { override val url get()="https://www.youtube.com/$kind/$name" }

    companion object {
        val id=Regex("UC[0-9A-Za-z_-]{22}")
        private val handle=Regex("[\\p{L}\\p{N}._-]{3,30}")
        private val legacy=Regex("[\\p{L}\\p{N}._-]{1,100}")
        private val hosts=setOf("youtube.com","www.youtube.com","m.youtube.com")

        /**
         * Reads a channel from typed or shared text: a channel link, an @handle or a UC channel ID.
         * Share text may wrap the link in prose; the first channel link wins. Video links are not channels.
         */
        fun parse(input:String):ChannelRef? {
            val raw=input.trim()
            single(raw)?.let { return it }
            return raw.splitToSequence(Regex("\\s+")).firstNotNullOfOrNull { token ->
                // A sentence may end right after the link.
                link(sharedUrlToken(token).trimEnd('.',',',';',':','!','?'))
            }
        }

        private fun single(raw:String):ChannelRef? = when {
            id.matches(raw) -> Id(raw)
            raw.startsWith("@") && handle.matches(raw.substring(1)) -> Handle(raw.substring(1))
            else -> null
        }

        private fun link(token:String):ChannelRef? {
            if(token.isEmpty()) return null
            val withScheme=if(hosts.any { token.startsWith("$it/",ignoreCase=true) }) "https://$token" else token
            val url=withScheme.toHttpUrlOrNull() ?: return null
            if(url.host.lowercase() !in hosts) return null
            val path=url.pathSegments.filter { it.isNotEmpty() }
            val first=path.firstOrNull() ?: return null
            return when {
                first.startsWith("@") -> first.substring(1).takeIf(handle::matches)?.let(::Handle)
                first=="channel" -> path.getOrNull(1)?.takeIf(id::matches)?.let(::Id)
                first=="c" || first=="user" -> path.getOrNull(1)?.takeIf(legacy::matches)?.let { Legacy(first,it) }
                else -> null
            }
        }
    }
}

// Share text may delimit a standalone URL with prose or quote marks.
// Do not look inside arbitrary tokens (for example, another URL's query).
internal fun sharedUrlToken(token:String):String {
    fun closing(open:Char):Char? = when(open) {
        '(' -> ')'
        '[' -> ']'
        '<' -> '>'
        '"' -> '"'
        '\'' -> '\''
        '“' -> '”'
        '‘' -> '’'
        else -> null
    }
    if(token.isEmpty() || closing(token.first())==null) return token
    var start=0
    var end=token.length
    while(end>0 && token[end-1] in ".,;:!?") end--
    while(end-start>1) {
        val last=closing(token[start]) ?: break
        if(token[end-1]!=last) return token
        start++
        end--
    }
    return token.substring(start,end)
}
