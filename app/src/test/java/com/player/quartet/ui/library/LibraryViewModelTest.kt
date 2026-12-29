package com.player.quartet.ui.library

import android.net.TestUri
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.playback.FakePlayerController
import com.player.quartet.ui.components.formatDuration
import com.player.quartet.util.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialState_isLoadingBeforeFirstEmission() = runTest {
        val viewModel = LibraryViewModel(FakeMusicRepository(), FakePlayerController())

        val state = viewModel.uiState.value
        assertTrue(state.isLoading)
        assertTrue(state.songs.isEmpty())
        assertNull(state.errorMessage)
    }

    @Test
    fun observeSongs_emitsLoadedSongs() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo, FakePlayerController())
        val songs = listOf(sampleSong(1L, "Midnight Drive"), sampleSong(2L, "Violet Rain"))

        fakeRepo.emit(songs)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(songs, state.songs)
        assertEquals(songs, state.filteredSongs)
        assertNull(state.errorMessage)
    }

    @Test
    fun observeSongs_emitsEmptyState() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo, FakePlayerController())

        fakeRepo.emit(emptyList())

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.songs.isEmpty())
        assertNull(state.errorMessage)
    }

    @Test
    fun observeSongs_updatesReactivelyOnSubsequentEmission() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo, FakePlayerController())
        val first = listOf(sampleSong(1L, "Track One"))
        val second = listOf(sampleSong(1L, "Track One"), sampleSong(2L, "Track Two"))

        fakeRepo.emit(first)
        assertEquals(first, viewModel.uiState.value.songs)

        fakeRepo.emit(second)
        assertEquals(second, viewModel.uiState.value.songs)
    }

    @Test
    fun observeSongs_errorThenRetryRecoversToSongs() = runTest {
        val fakeRepo = FakeMusicRepository(errorToThrow = SecurityException("Permission denied"))
        val viewModel = LibraryViewModel(fakeRepo, FakePlayerController())

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Permission denied", viewModel.uiState.value.errorMessage)

        val recovered = listOf(sampleSong(42L, "After Grant"))
        fakeRepo.errorToThrow = null
        viewModel.retry()
        fakeRepo.emit(recovered)

        val recoveredState = viewModel.uiState.value
        assertFalse(recoveredState.isLoading)
        assertNull(recoveredState.errorMessage)
        assertEquals(recovered, recoveredState.songs)
    }

    @Test
    fun playbackActions_delegateToPlayerController() = runTest {
        val fakeRepo = FakeMusicRepository()
        val fakePlayer = FakePlayerController()
        val viewModel = LibraryViewModel(fakeRepo, fakePlayer)
        val first = sampleSong(1L, "First")
        val second = sampleSong(2L, "Second")
        val third = sampleSong(3L, "Third")
        fakeRepo.emit(listOf(first, second, third))

        viewModel.onSongClick(second)
        assertEquals(second, viewModel.playerState.value.currentSong)
        assertEquals(listOf(first, second, third), viewModel.playerState.value.queue)
        assertTrue(viewModel.playerState.value.isPlaying)

        viewModel.onTogglePlayPause()
        assertFalse(viewModel.playerState.value.isPlaying)

        viewModel.onSkipNext()
        assertEquals(third, viewModel.playerState.value.currentSong)
    }

    @Test
    fun searchQuery_filtersByTitleOrArtistCaseInsensitively_andClearRestoresAll() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo, FakePlayerController())
        val a = sampleSong(1L, "Midnight Drive", artist = "Luna")
        val b = sampleSong(2L, "Violet Rain", artist = "Solaris")
        val c = sampleSong(3L, "Dawnlight", artist = "Midnight Echo")
        fakeRepo.emit(listOf(a, b, c))

        viewModel.onSearchQueryChange("midnight")
        assertEquals(listOf(a, c), viewModel.uiState.value.filteredSongs)

        viewModel.onSearchQueryChange("SOLARIS")
        assertEquals(listOf(b), viewModel.uiState.value.filteredSongs)

        viewModel.onSearchQueryChange("zzzz")
        assertTrue(viewModel.uiState.value.filteredSongs.isEmpty())

        viewModel.onClearSearch()
        assertEquals("", viewModel.uiState.value.searchQuery)
        assertEquals(listOf(a, b, c), viewModel.uiState.value.filteredSongs)
    }

    @Test
    fun onSongClick_whenSearchActive_playsFilteredQueueStartingAtClickedSong() = runTest {
        val fakeRepo = FakeMusicRepository()
        val fakePlayer = FakePlayerController()
        val viewModel = LibraryViewModel(fakeRepo, fakePlayer)
        val a = sampleSong(1L, "Starlight", artist = "Alpha")
        val b = sampleSong(2L, "Noise", artist = "Beta")
        val c = sampleSong(3L, "Starfall", artist = "Gamma")
        fakeRepo.emit(listOf(a, b, c))

        viewModel.onSearchQueryChange("star")
        viewModel.onSongClick(c)

        assertEquals(listOf(a, c), viewModel.playerState.value.queue)
        assertEquals(c, viewModel.playerState.value.currentSong)
        assertTrue(viewModel.playerState.value.isPlaying)
    }

    @Test
    fun formatDuration_formatsEdgeCases() {
        assertEquals("0:00", formatDuration(-500L))
        assertEquals("0:00", formatDuration(0L))
        assertEquals("1:05", formatDuration(65_000L))
        assertEquals("1:01:01", formatDuration(3_661_000L))
    }

    private class FakeMusicRepository(
        var errorToThrow: Throwable? = null,
    ) : MusicRepository {
        private val updates = MutableSharedFlow<List<Song>>(extraBufferCapacity = 4)

        suspend fun emit(songs: List<Song>) {
            updates.emit(songs)
        }

        override fun observeSongs(): Flow<List<Song>> {
            val error = errorToThrow
            return if (error != null) flow { throw error } else updates
        }

        override suspend fun getSongs(): List<Song> = emptyList()
    }

    private fun sampleSong(id: Long, title: String, artist: String = "Artist $id") = Song(
        id = id,
        title = title,
        artist = artist,
        album = "Album $id",
        albumId = id,
        durationMs = 200_000L,
        contentUri = TestUri("content://media/external/audio/media/$id"),
    )
}
