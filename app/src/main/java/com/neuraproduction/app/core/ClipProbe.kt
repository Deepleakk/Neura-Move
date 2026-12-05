package com.neuraproduction.app.core

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

/**
 * Reads what a chosen video actually is.
 *
 * Why the container is asked and not assumed: the timeline length, the picture shape, and
 * the export size all come from this, and a wrong guess here shows up much later as a
 * stretched picture or a file that refuses to encode.
 */
object ClipProbe {

    data class Meta(val durationMs: Long, val width: Int, val height: Int, val name: String)

    fun read(context: Context, uri: Uri): Meta? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            fun value(key: Int): Long =
                retriever.extractMetadata(key)?.toLongOrNull() ?: 0L

            val duration = value(MediaMetadataRetriever.METADATA_KEY_DURATION)
            // Rotation is stored separately: a portrait clip is often a landscape stream
            // with a rotation flag, and ignoring it would lay the picture on its side.
            val rotation = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            var width = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            var height = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            if (rotation == 90L || rotation == 270L) {
                val swap = width
                width = height
                height = swap
            }
            if (duration <= 0L || width <= 0 || height <= 0) return null

            Meta(
                durationMs = duration,
                width = width,
                height = height,
                name = displayName(context, uri),
            )
        } catch (error: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** The name a person would recognise, taken from the provider rather than the path. */
    private fun displayName(context: Context, uri: Uri): String {
        val fromProvider = runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
        return fromProvider ?: uri.lastPathSegment ?: "clip"
    }
}
