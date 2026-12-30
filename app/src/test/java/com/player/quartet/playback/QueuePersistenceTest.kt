package com.player.quartet.playback

import android.net.TestUri
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.PlaybackSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueuePersistenceTest {

    @Test
    fun restoresExactQueueIndexAndPosition_whenAllSongsPresent() {
        val s1 = sampleSong(1L, "One")
        val s2 = sampleSong(2L, "Two")
        val s3 = sampleSong(3L, "Three")
        val snapshot = PlaybackSnapshot(
            queueSongIds = listOf(3L, 1L, 2L),
            currentIndex = 1,
            positionMs = 55_000L,
        )

        val restored = resolveRestoredQueue(snapshot, listOf(s1, s2, s3))

        assertEquals(listOf(s3, s1, s2), restored?.songs)
        assertEquals(1, restored?.startIndex)
        assertEquals(55_000L, restored?.startPositionMs)
    }

    @Test
    fun adjustsIndexPreservingCurrentSongAndPosition_whenEarlierSongsDeleted() {
        val s2 = sampleSong(2L, "Two")
        val s3 = sampleSong(3L, "Three")
        val snapshot = PlaybackSnapshot(
            queueSongIds = listOf(1L, 2L, 3L),
            currentIndex = 2,
            positionMs = 31_200L,
        )

        val restored = resolveRestoredQueue(snapshot, listOf(s2, s3))

        assertEquals(listOf(s2, s3), restored?.songs)
        assertEquals(1, restored?.startIndex)
        assertEquals(31_200L, restored?.startPositionMs)
    }

    @Test
    fun fallsBackToNextSurvivingSongAtPositionZero_whenCurrentSongDeleted() {
        val s1 = sampleSong(1L, "One")
        val s3 = sampleSong(3L, "Three")
        val s4 = sampleSong(4L, "Four")
        val snapshot = PlaybackSnapshot(
            queueSongIds = listOf(1L, 2L, 3L, 4L),
            currentIndex = 1,
            positionMs = 70_000L,
        )

        val restored = resolveRestoredQueue(snapshot, listOf(s1, s3, s4))

        assertEquals(listOf(s1, s3, s4), restored?.songs)
        assertEquals(1, restored?.startIndex)
        assertEquals(0L, restored?.startPositionMs)
    }

    @Test
    fun fallsBackToLastSurvivingSong_whenCurrentAndSubsequentSongsDeleted() {
        val s1 = sampleSong(1L, "One")
        val s2 = sampleSong(2L, "Two")
        val snapshot = PlaybackSnapshot(
            queueSongIds = listOf(1L, 2L, 3L, 4L),
            currentIndex = 2,
            positionMs = 15_000L,
        )

        val restored = resolveRestoredQueue(snapshot, listOf(s1, s2))

        assertEquals(listOf(s1, s2), restored?.songs)
        assertEquals(1, restored?.startIndex)
        assertEquals(0L, restored?.startPositionMs)
    }

    @Test
    fun restoresCorrectOccurrence_whenQueueContainsDuplicateSongIds() {
        val s10 = sampleSong(10L, "Ten")
        val s20 = sampleSong(20L, "Twenty")
        val snapshot = PlaybackSnapshot(
            queueSongIds = listOf(10L, 20L, 10L),
            currentIndex = 2,
            positionMs = 9_500L,
        )

        val restored = resolveRestoredQueue(snapshot, listOf(s10, s20))

        assertEquals(listOf(s10, s20, s10), restored?.songs)
        assertEquals(2, restored?.startIndex)
        assertEquals(9_500L, restored?.startPositionMs)
    }

    @Test
    fun returnsNull_whenQueueEmptyOrAllSavedSongsDeleted() {
        val s1 = sampleSong(1L, "One")
        assertNull(resolveRestoredQueue(PlaybackSnapshot(queueSongIds = emptyList()), listOf(s1)))
        assertNull(resolveRestoredQueue(PlaybackSnapshot(queueSongIds = listOf(99L, 100L)), listOf(s1)))
        assertNull(resolveRestoredQueue(PlaybackSnapshot(queueSongIds = listOf(1L)), emptyList()))
    }

    private fun sampleSong(id: Long, title: String) = Song(
        id = id,
        title = title,
        artist = "Artist $id",
        album = "Album $id",
        albumId = id,
        durationMs = 180_000L,
        contentUri = TestUri("content://media/external/audio/media/$id"),
    )
}
