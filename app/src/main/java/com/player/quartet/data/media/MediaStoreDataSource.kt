package com.player.quartet.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.player.quartet.data.model.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface AudioMediaSource {
    fun observeSongs(): Flow<List<Song>>
    suspend fun querySongs(): List<Song>
}

class MediaStoreDataSource(
    private val contentResolver: ContentResolver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AudioMediaSource {

    override fun observeSongs(): Flow<List<Song>> = callbackFlow {
        val trigger = Channel<Unit>(Channel.CONFLATED)
        trigger.trySend(Unit)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trigger.trySend(Unit)
            }
        }

        try {
            contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
        } catch (e: SecurityException) {
            trigger.close()
            close(e)
            return@callbackFlow
        }

        val queryJob = launch {
            var isFirst = true
            for (signal in trigger) {
                if (!isFirst) {
                    delay(OBSERVER_DEBOUNCE_MS)
                    trigger.tryReceive()
                }
                isFirst = false
                send(querySongs())
            }
        }

        awaitClose {
            queryJob.cancel()
            runCatching { contentResolver.unregisterContentObserver(observer) }
            trigger.close()
        }
    }

    override suspend fun querySongs(): List<Song> = withContext(ioDispatcher) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        // IS_MUSIC != 0 returns all typical music formats indexed by MediaStore
        // (MP3, FLAC, M4A/AAC, WAV, OGG, OPUS, etc.).
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val songs = mutableListOf<Song>()
        contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                val displayName = cursor.getString(displayNameCol).orEmpty().trim()
                val title = rawTitle.ifBlank {
                    displayName.substringBeforeLast('.').ifBlank { UNKNOWN_TITLE }
                }
                val artist = normalizeMetadata(cursor.getString(artistCol), UNKNOWN_ARTIST)
                val album = normalizeMetadata(cursor.getString(albumCol), UNKNOWN_ALBUM)
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                )

                songs.add(
                    Song(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = durationMs,
                        contentUri = contentUri,
                    ),
                )
            }
        }
        songs
    }

    private fun normalizeMetadata(raw: String?, fallback: String): String {
        val trimmed = raw.orEmpty().trim()
        return if (trimmed.isBlank() || trimmed.equals("<unknown>", ignoreCase = true)) {
            fallback
        } else {
            trimmed
        }
    }

    private companion object {
        const val OBSERVER_DEBOUNCE_MS = 300L
        const val UNKNOWN_TITLE = "Unknown Title"
        const val UNKNOWN_ARTIST = "Unknown Artist"
        const val UNKNOWN_ALBUM = "Unknown Album"
    }
}
