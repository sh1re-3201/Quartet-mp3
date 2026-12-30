package com.player.quartet.playback

import android.net.TestUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.player.quartet.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaItemMapperTest {

    private val mapper = MediaItemMapper(
        audioUriBuilder = { id -> TestUri("content://media/external/audio/media/$id") },
        artworkUriBuilder = { albumId ->
            if (albumId > 0L) TestUri("content://media/external/audio/albumart/$albumId") else null
        },
    )

    @Test
    fun toMediaItemAndToSong_roundTripPreservesAllFields() {
        val song = Song(
            id = 42L,
            title = "Purple Haze",
            artist = "Quartet Band",
            album = "Night Session",
            albumId = 9L,
            durationMs = 215_000L,
            contentUri = TestUri("content://media/external/audio/media/42"),
        )

        val item = mapper.toMediaItem(song)
        val restored = mapper.toSong(item)

        assertEquals(song, restored)
    }

    @Test
    fun toMediaItem_withZeroAlbumId_setsArtworkUriNull() {
        val song = Song(
            id = 5L,
            title = "Untitled",
            artist = "Unknown Artist",
            album = "Unknown Album",
            albumId = 0L,
            durationMs = 90_000L,
            contentUri = TestUri("content://media/external/audio/media/5"),
        )

        val item = mapper.toMediaItem(song)
        assertNull(item.mediaMetadata.artworkUri)
        assertEquals(0L, mapper.toSong(item)?.albumId)
    }

    @Test
    fun resolveForPlayback_andToSong_rebuildStrippedUriFromMediaId() {
        val stripped = MediaItem.Builder()
            .setMediaId("77")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Stripped Track")
                    .setArtist("Local Artist")
                    .setAlbumTitle("Local Album")
                    .setDurationMs(123_000L)
                    .build(),
            )
            .build()

        val resolved = mapper.resolveForPlayback(stripped)
        val song = mapper.toSong(stripped)

        assertEquals(
            TestUri("content://media/external/audio/media/77"),
            resolved.localConfiguration?.uri,
        )
        assertEquals(
            TestUri("content://media/external/audio/media/77"),
            song?.contentUri,
        )
        assertEquals("Stripped Track", song?.title)
    }

    @Test
    fun toSong_withNonNumericMediaId_returnsNull() {
        val invalid = MediaItem.Builder().setMediaId("not-a-number").build()

        assertNull(mapper.toSong(invalid))
    }

    @Test
    fun toSong_usesFallbacksForBlankMetadata_andClampsNegativeSongDuration() {
        val blank = MediaItem.Builder()
            .setMediaId("12")
            .setUri(TestUri("content://media/external/audio/media/12"))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("   ")
                    .setArtist("")
                    .setAlbumTitle(" ")
                    .build(),
            )
            .build()

        val song = mapper.toSong(blank)
        assertEquals("Unknown Title", song?.title)
        assertEquals("Unknown Artist", song?.artist)
        assertEquals("Unknown Album", song?.album)
        assertEquals(0L, song?.durationMs)
        assertEquals(blank.localConfiguration?.uri, mapper.resolveForPlayback(blank).localConfiguration?.uri)

        val negativeDurationSong = Song(
            id = 13L,
            title = "Short",
            artist = "Artist",
            album = "Album",
            albumId = 0L,
            durationMs = -100L,
            contentUri = TestUri("content://media/external/audio/media/13"),
        )
        assertEquals(0L, mapper.toMediaItem(negativeDurationSong).mediaMetadata.durationMs)
    }

    @Test
    fun repeatMode_cyclesAndRoundTripsMedia3Constants() {
        assertEquals(RepeatMode.ALL, RepeatMode.OFF.nextInCycle())
        assertEquals(RepeatMode.ONE, RepeatMode.ALL.nextInCycle())
        assertEquals(RepeatMode.OFF, RepeatMode.ONE.nextInCycle())

        for (mode in RepeatMode.entries) {
            assertEquals(mode, RepeatMode.fromMedia3(mode.toMedia3()))
        }
    }
}
