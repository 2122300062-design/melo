/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options

/** The address of one local track's own cover: `content://media/external/audio/media/<id>/albumart`. */
internal fun localTrackArt(trackId: Long): String =
    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI.buildUpon().appendPath(trackId.toString()).appendPath("albumart").build().toString()

/**
 * Reads the cover of the file itself rather than of its album: files that share an album entry
 * (untagged ones in one folder, say) would otherwise all show the first cover found for it.
 */
internal class LocalTrackArtFetcher(
    private val context: Context,
    private val data: Uri,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val id = data.pathSegments.getOrNull(data.pathSegments.size - 2)?.toLongOrNull() ?: return null
        val track = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
        val bitmap: Bitmap = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(track, Size(512, 512), null)
            } else null
        }.getOrNull() ?: embeddedArt(track) ?: return null
        return DrawableResult(BitmapDrawable(context.resources, bitmap), false, DataSource.DISK)
    }

    private fun embeddedArt(track: Uri): Bitmap? = MediaMetadataRetriever().let { retriever ->
        try {
            retriever.setDataSource(context, track)
            retriever.embeddedPicture?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val segments = data.pathSegments
            val own = data.scheme == "content" && data.authority == MediaStore.AUTHORITY &&
                segments.size == 5 && segments[1] == "audio" && segments[2] == "media" && segments[4] == "albumart"
            return if (own) LocalTrackArtFetcher(options.context, data, options) else null
        }
    }
}
