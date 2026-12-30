package com.player.quartet.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.Dimension
import com.player.quartet.playback.defaultAlbumArtUri

data class AlbumArtRequest(
    val albumId: Long,
    val songUri: Uri? = null,
)

class LocalAlbumArtKeyer : Keyer<AlbumArtRequest> {
    override fun key(data: AlbumArtRequest, options: Options): String? {
        if (data.albumId <= 0L && data.songUri == null) return null
        return "quartet_art:${data.albumId}:${data.songUri ?: ""}"
    }
}

class LocalAlbumArtFetcher(
    private val data: AlbumArtRequest,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val context = options.context
        val resolver = context.contentResolver
        val width = (options.size.width as? Dimension.Pixels)?.px ?: DEFAULT_SIZE_PX
        val height = (options.size.height as? Dimension.Pixels)?.px ?: DEFAULT_SIZE_PX
        val size = Size(width.coerceAtLeast(1), height.coerceAtLeast(1))

        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            loadApi29Plus(resolver, size)
        } else {
            loadLegacy(context, resolver)
        } ?: return null

        return ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    private fun loadApi29Plus(resolver: ContentResolver, size: Size): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            data.songUri?.let { uri ->
                runCatching { resolver.loadThumbnail(uri, size, null) }.getOrNull()?.let { return it }
            }
            if (data.albumId > 0L) {
                val albumUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI,
                    data.albumId,
                )
                runCatching { resolver.loadThumbnail(albumUri, size, null) }.getOrNull()?.let { return it }
            }
        }
        return decodeLegacyAlbumArt(resolver, data.albumId)
    }

    private fun loadLegacy(context: Context, resolver: ContentResolver): Bitmap? {
        decodeLegacyAlbumArt(resolver, data.albumId)?.let { return it }
        val songUri = data.songUri ?: return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, songUri)
            retriever.embeddedPicture?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeLegacyAlbumArt(resolver: ContentResolver, albumId: Long): Bitmap? {
        val artUri = defaultAlbumArtUri(albumId) ?: return null
        return runCatching {
            resolver.openInputStream(artUri)?.use(BitmapFactory::decodeStream)
        }.getOrNull()
    }

    class Factory : Fetcher.Factory<AlbumArtRequest> {
        override fun create(
            data: AlbumArtRequest,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = LocalAlbumArtFetcher(data, options)
    }

    private companion object {
        const val DEFAULT_SIZE_PX = 512
    }
}
