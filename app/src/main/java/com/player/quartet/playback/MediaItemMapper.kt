package com.player.quartet.playback

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.player.quartet.data.model.Song

private val ALBUM_ART_BASE_URI: Uri = Uri.parse("content://media/external/audio/albumart")

fun defaultAudioContentUri(songId: Long): Uri =
    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)

fun defaultAlbumArtUri(albumId: Long): Uri? =
    if (albumId > 0L) ContentUris.withAppendedId(ALBUM_ART_BASE_URI, albumId) else null

class MediaItemMapper(
    private val audioUriBuilder: (Long) -> Uri = ::defaultAudioContentUri,
    private val artworkUriBuilder: (Long) -> Uri? = ::defaultAlbumArtUri,
) {

    fun toMediaItem(song: Song): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setDurationMs(song.durationMs.coerceAtLeast(0L))
            .setArtworkUri(artworkUriBuilder(song.albumId))
            .build()

        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun toSong(mediaItem: MediaItem): Song? {
        val id = mediaItem.mediaId.toLongOrNull() ?: return null
        val metadata = mediaItem.mediaMetadata
        val albumId = metadata.artworkUri
            ?.toString()
            ?.substringAfterLast('/')
            ?.toLongOrNull()
            ?: 0L
        val uri = mediaItem.localConfiguration?.uri ?: audioUriBuilder(id)

        return Song(
            id = id,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: UNKNOWN_TITLE,
            artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: UNKNOWN_ARTIST,
            album = metadata.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: UNKNOWN_ALBUM,
            albumId = albumId,
            durationMs = (metadata.durationMs ?: 0L).coerceAtLeast(0L),
            contentUri = uri,
        )
    }

    /**
     * Rebuilds `localConfiguration.uri` from `mediaId` when Media3 IPC strips it
     * across the `MediaController` -> `MediaSession` boundary.
     */
    fun resolveForPlayback(mediaItem: MediaItem): MediaItem {
        if (mediaItem.localConfiguration?.uri != null) return mediaItem
        val id = mediaItem.mediaId.toLongOrNull() ?: return mediaItem
        return mediaItem.buildUpon()
            .setUri(audioUriBuilder(id))
            .build()
    }

    private companion object {
        const val UNKNOWN_TITLE = "Unknown Title"
        const val UNKNOWN_ARTIST = "Unknown Artist"
        const val UNKNOWN_ALBUM = "Unknown Album"
    }
}
