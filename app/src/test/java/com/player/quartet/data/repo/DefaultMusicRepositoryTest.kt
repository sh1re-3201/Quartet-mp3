package com.player.quartet.data.repo

import android.net.TestUri
import com.player.quartet.data.media.AudioMediaSource
import com.player.quartet.data.model.Song
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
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

    @Test
    fun sharedObserveSongs_sharesSingleUpstreamSubscriptionAndRecoversOnRefresh() = runTest {
        val expected = listOf(sampleSong(1L, "Recovered"))
        val fakeSource = FlakyAudioMediaSource(expected)
        val repository = DefaultMusicRepository(fakeSource, shareScope = backgroundScope)

        val errors = mutableListOf<Throwable>()
        val emissions = mutableListOf<List<Song>>()
        val job1 = launch {
            runCatching { repository.observeSongs().first() }
                .onSuccess { emissions.add(it) }
                .onFailure { errors.add(it) }
        }
        val job2 = launch {
            runCatching { repository.observeSongs().first() }
                .onSuccess { emissions.add(it) }
                .onFailure { errors.add(it) }
        }
        advanceUntilIdle()
        job1.join()
        job2.join()

        assertEquals(1, fakeSource.subscriptions)
        assertEquals(2, errors.size)
        assertTrue(emissions.isEmpty())

        fakeSource.shouldFail = false
        repository.refresh()
        assertEquals(expected, repository.observeSongs().first())
        assertEquals(2, fakeSource.subscriptions)
    }

    private class FakeAudioMediaSource(initial: List<Song>) : AudioMediaSource {
        private val songs = MutableStateFlow(initial)
        fun emit(newSongs: List<Song>) { songs.value = newSongs }
        override fun observeSongs(): Flow<List<Song>> = songs
        override suspend fun querySongs(): List<Song> = songs.value
    }

    private class FlakyAudioMediaSource(private val songs: List<Song>) : AudioMediaSource {
        var shouldFail = true
        var subscriptions = 0
        override fun observeSongs(): Flow<List<Song>> = flow {
            if (shouldFail) throw SecurityException("Permission revoked")
            emit(songs)
        }.onStart { subscriptions++ }
        override suspend fun querySongs(): List<Song> = songs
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
