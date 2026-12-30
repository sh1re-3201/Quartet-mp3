package com.player.quartet.ui.playlist

import android.net.TestUri
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.FakePlaylistRepository
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.playback.FakePlayerController
import com.player.quartet.util.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaylistViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun onShufflePlay_enablesShuffleAndStartsPlaylistQueue() = runTest {
        val songs = listOf(sampleSong(1L, "A"), sampleSong(2L, "B"), sampleSong(3L, "C"))
        val musicRepo = InMemoryMusicRepo(songs)
        val playlistRepo = FakePlaylistRepository(MutableStateFlow(songs))
        val id = playlistRepo.createPlaylist("Chill")
        playlistRepo.addSongsToPlaylist(id, listOf(1L, 2L, 3L))
        val player = FakePlayerController()
        val viewModel = PlaylistViewModel(id, playlistRepo, musicRepo, player)

        viewModel.onShufflePlay()

        assertTrue(viewModel.playerState.value.shuffle)
        assertTrue(viewModel.playerState.value.isPlaying)
        assertEquals(songs, viewModel.playerState.value.queue)
    }

    @Test
    fun onPlayPlaylist_and_onSongClick_startPlaylistQueue() = runTest {
        val songs = listOf(sampleSong(1L, "One"), sampleSong(2L, "Two"))
        val musicRepo = InMemoryMusicRepo(songs)
        val playlistRepo = FakePlaylistRepository(MutableStateFlow(songs))
        val id = playlistRepo.createPlaylist("Focus")
        playlistRepo.addSongsToPlaylist(id, listOf(1L, 2L))
        val player = FakePlayerController()
        val viewModel = PlaylistViewModel(id, playlistRepo, musicRepo, player)

        viewModel.onPlayPlaylist()
        assertEquals(songs[0], viewModel.playerState.value.currentSong)
        assertEquals(songs, viewModel.playerState.value.queue)

        viewModel.onSongClick(songs[1])
        assertEquals(songs[1], viewModel.playerState.value.currentSong)
    }

    @Test
    fun addRemoveReorderRenameAndDelete_updatePlaylistState() = runTest {
        val s1 = sampleSong(1L, "One")
        val s2 = sampleSong(2L, "Two")
        val s3 = sampleSong(3L, "Three")
        val musicRepo = InMemoryMusicRepo(listOf(s1, s2, s3))
        val playlistRepo = FakePlaylistRepository(MutableStateFlow(listOf(s1, s2, s3)))
        val id = playlistRepo.createPlaylist("Gym")
        val viewModel = PlaylistViewModel(id, playlistRepo, musicRepo, FakePlayerController())

        viewModel.onAddSongs(listOf(1L, 2L, 3L, 2L))
        assertEquals(listOf(s1, s2, s3), viewModel.uiState.value.playlist?.songs)

        viewModel.onReorderSongs(listOf(3L, 1L, 2L))
        assertEquals(listOf(s3, s1, s2), viewModel.uiState.value.playlist?.songs)

        viewModel.onRemoveSong(1L)
        assertEquals(listOf(s3, s2), viewModel.uiState.value.playlist?.songs)

        viewModel.onRenamePlaylist("Workout")
        assertEquals("Workout", viewModel.uiState.value.playlist?.name)

        viewModel.onDeletePlaylist()
        assertTrue(viewModel.uiState.value.isDeleted)
        assertNull(viewModel.uiState.value.playlist)
    }

    @Test
    fun emptyPlaylist_playAndShuffleAreSafeNoOps_andRepositoryErrorUpdatesUiState() = runTest {
        val playlistRepo = FakePlaylistRepository()
        val id = playlistRepo.createPlaylist("Empty")
        val player = FakePlayerController()
        val emptyVm = PlaylistViewModel(id, playlistRepo, InMemoryMusicRepo(emptyList()), player)

        emptyVm.onPlayPlaylist()
        emptyVm.onShufflePlay()
        assertNull(emptyVm.playerState.value.currentSong)
        assertFalse(emptyVm.playerState.value.isPlaying)

        val failingRepo = FlakyMusicRepo(error = IllegalStateException("Disk error"))
        val errorVm = PlaylistViewModel(id, playlistRepo, failingRepo, FakePlayerController())
        assertFalse(errorVm.uiState.value.isLoading)
        assertEquals("Disk error", errorVm.uiState.value.errorMessage)

        val recovered = listOf(sampleSong(7L, "Back"))
        failingRepo.error = null
        failingRepo.emit(recovered)
        errorVm.retry()
        assertEquals(1, failingRepo.refreshCalls)
        assertFalse(errorVm.uiState.value.isLoading)
        assertNull(errorVm.uiState.value.errorMessage)
        assertEquals(recovered, errorVm.uiState.value.allLibrarySongs)
    }

    @Test
    fun missingPlaylistId_finishesLoadingWithNullPlaylist() = runTest {
        val playlistRepo = FakePlaylistRepository()
        val vm = PlaylistViewModel(999L, playlistRepo, InMemoryMusicRepo(emptyList()), FakePlayerController())
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.playlist)
        assertNull(vm.uiState.value.errorMessage)
    }

    private class FlakyMusicRepo(var error: Throwable?) : MusicRepository {
        private val flow = MutableStateFlow<List<Song>>(emptyList())
        var refreshCalls = 0
        fun emit(songs: List<Song>) { flow.value = songs }
        override fun observeSongs(): Flow<List<Song>> =
            error?.let { err -> flow { throw err } } ?: flow
        override suspend fun getSongs(): List<Song> = flow.value
        override fun refresh() { refreshCalls++ }
    }

    private class InMemoryMusicRepo(songs: List<Song>) : MusicRepository {
        private val flow = MutableStateFlow(songs)
        override fun observeSongs(): Flow<List<Song>> = flow
        override suspend fun getSongs(): List<Song> = flow.value
    }

    private fun sampleSong(id: Long, title: String) = Song(
        id = id,
        title = title,
        artist = "Artist $id",
        album = "Album $id",
        albumId = id,
        durationMs = 190_000L,
        contentUri = TestUri("content://media/external/audio/media/$id"),
    )
}
