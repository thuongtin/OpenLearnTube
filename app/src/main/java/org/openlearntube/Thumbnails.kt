package org.openlearntube

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.openlearntube.ui.AppIcons

/** Decoded list images over a [ThumbnailStore], so scrolling back shows them without reading the disk again. */
internal class Thumbnails(private val store:ThumbnailStore,size:Int=60) {
    private val decoded=LruCache<String,ImageBitmap>(size)

    fun remembered(id:String):ImageBitmap?=decoded.get(id)

    suspend fun load(id:String):ImageBitmap? {
        decoded.get(id)?.let { return it }
        val bytes=store.bytes(id) ?: return null
        return withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.asImageBitmap() }
            ?.also { decoded.put(id,it) }
    }
}

/** Test tag of a shown upload image, absent while the placeholder stands in for it. */
internal const val THUMBNAIL_TAG="video-thumbnail"

/**
 * The upload's image, or the camera placeholder until it arrives or when there is none. It is decoration:
 * the row's button already names the video, so screen readers skip it.
 */
@Composable internal fun VideoThumbnail(id:String,thumbnails:Thumbnails?) {
    val scheme=MaterialTheme.colorScheme
    // Keyed so another video in the same slot starts from its own image, never the previous one's.
    val image by key(id,thumbnails) {
        produceState(thumbnails?.remembered(id)) {
            // Written on the main thread for the same reason as collectOnMain: load() resumes off it.
            if(value==null) withContext(Dispatchers.Main.immediate) { value=thumbnails?.load(id) }
        }
    }
    Box(Modifier.size(120.dp,68.dp).clip(MaterialTheme.shapes.medium).background(scheme.inverseSurface),
        contentAlignment=Alignment.Center) {
        val shown=image
        if(shown!=null) Image(shown,null,Modifier.fillMaxSize().testTag(THUMBNAIL_TAG),contentScale=ContentScale.Crop)
        else Icon(AppIcons.Videocam,null,tint=scheme.inverseOnSurface)
    }
}
