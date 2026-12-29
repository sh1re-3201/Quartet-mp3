package com.player.quartet.ui.library

import android.net.TestUri
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.ui.components.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialState_isLoadingBeforeFirstEmission() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo)

        val state = viewModel.uiState.value
        assertTrue(state.isLoading)
        assertTrue(state.songs.isEmpty())
        assertNull(state.errorMessage)
    }

    @Test
    fun observeSongs_emitsLoadedSongs() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo)
        val songs = listOf(sampleSong(1L, "Midnight Drive"), sampleSong(2L, "Violet Rain"))

        fakeRepo.emit(songs)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(songs, state.songs)
        assertNull(state.errorMessage)
    }

    @Test
    fun observeSongs_emitsEmptyState() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo)

        fakeRepo.emit(emptyList())

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.songs.isEmpty())
        assertNull(state.errorMessage)
    }

    @Test
    fun observeSongs_updatesReactivelyOnSubsequentEmission() = runTest {
        val fakeRepo = FakeMusicRepository()
        val viewModel = LibraryViewModel(fakeRepo)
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
        val viewModel = LibraryViewModel(fakeRepo)

        val errorState = viewModel.uiState.value
        assertFalse(errorState.isLoading)
        assertEquals("Permission denied", errorState.errorMessage)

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
            return if (error != null) {
                flow { throw error }
            } else {
                updates
            }
        }

        override suspend fun getSongs(): List<Song> = emptyList()
    }

    private fun sampleSong(id: Long, title: String) = Song(
        id = id,
        title = title,
        artist = "Artist $id",
        album = "Album $id",
        albumId = id,
        durationMs = 200_000L,
        contentUri = TestUri("content://media/external/audio/media/$id"),
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val testDispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
