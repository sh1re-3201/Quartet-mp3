package com.player.quartet.data.repo

import android.net.TestUri
import com.player.quartet.data.media.AudioMediaSource
import com.player.quartet.data.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultMusicRepositoryTest {

    @Test
    fun getSongs_returnsSongsFromMediaSource() = runTest {
        val expected = listOf(sampleSong(1L, "Alpha"), sampleSong(2L, "Beta"))
        val repository = DefaultMusicRepository(FakeAudioMediaSource(expected))

        val actual = repository.getSongs()

        assertEquals(expected, actual)
    }

    @Test
    fun observeSongs_emitsLiveUpdatesFromMediaSource() = runTest {
        val initial = listOf(sampleSong(1L, "Alpha"))
        val updated = listOf(sampleSong(1L, "Alpha"), sampleSong(2L, "Gamma"))
        val fakeSource = FakeAudioMediaSource(initial)
        val repository = DefaultMusicRepository(fakeSource)

        assertEquals(initial, repository.observeSongs().first())

        fakeSource.emit(updated)
        assertEquals(updated, repository.observeSongs().first())
    }

    private class FakeAudioMediaSource(initial: List<Song>) : AudioMediaSource {
        private val songs = MutableStateFlow(initial)

        fun emit(newSongs: List<Song>) {
            songs.value = newSongs
        }

        override fun observeSongs(): Flow<List<Song>> = songs

        override suspend fun querySongs(): List<Song> = songs.value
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
