package com.player.quartet.ui.library

import android.net.TestUri
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.FakePlaylistRepository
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
        val vm = LibraryViewModel(FakeMusicRepository(), FakePlaylistRepository(), FakePlayerController())
        assertEquals(LibraryTab.FOLDERS, vm.uiState.value.selectedTab)
        assertTrue(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.songs.isEmpty())
        assertTrue(vm.uiState.value.folders.isEmpty())
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun observeSongs_emitsLoadedSongsAndEmptyState() = runTest {
        val repo = FakeMusicRepository()
        val vm = LibraryViewModel(repo, FakePlaylistRepository(), FakePlayerController())
        val songs = listOf(sampleSong(1L, "Midnight Drive"), sampleSong(2L, "Violet Rain"))
        repo.emit(songs)
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(songs, vm.uiState.value.songs)
        assertEquals(songs, vm.uiState.value.filteredSongs)
        repo.emit(emptyList())
        assertTrue(vm.uiState.value.songs.isEmpty())
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun observeSongs_errorThenRetryRecoversToSongs() = runTest {
        val repo = FakeMusicRepository(errorToThrow = SecurityException("Permission denied"))
        val playlistRepo = FakePlaylistRepository(musicRepository = repo)
        val vm = LibraryViewModel(repo, playlistRepo, FakePlayerController())
        assertEquals("Permission denied", vm.uiState.value.errorMessage)
        assertEquals("Permission denied", vm.uiState.value.playlistsErrorMessage)
        assertFalse(vm.uiState.value.isPlaylistsLoading)
        val recovered = listOf(sampleSong(42L, "After Grant"))
        repo.errorToThrow = null
        vm.retry()
        repo.emit(recovered)
        assertEquals(1, repo.refreshCalls)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isPlaylistsLoading)
        assertNull(vm.uiState.value.errorMessage)
        assertNull(vm.uiState.value.playlistsErrorMessage)
        assertEquals(recovered, vm.uiState.value.songs)
    }

    @Test
    fun playbackActions_delegateToPlayerController() = runTest {
        val repo = FakeMusicRepository()
        val vm = LibraryViewModel(repo, FakePlaylistRepository(), FakePlayerController())
        val first = sampleSong(1L, "First")
        val second = sampleSong(2L, "Second")
        val third = sampleSong(3L, "Third")
        repo.emit(listOf(first, second, third))
        vm.onSongClick(second)
        assertEquals(second, vm.playerState.value.currentSong)
        assertEquals(listOf(first, second, third), vm.playerState.value.queue)
        assertTrue(vm.playerState.value.isPlaying)
        vm.onTogglePlayPause()
        assertFalse(vm.playerState.value.isPlaying)
        vm.onSkipNext()
        assertEquals(third, vm.playerState.value.currentSong)
    }

    @Test
    fun searchQuery_filtersByTitleOrArtist_andPlaysFilteredQueue() = runTest {
        val repo = FakeMusicRepository()
        val vm = LibraryViewModel(repo, FakePlaylistRepository(), FakePlayerController())
        val a = sampleSong(1L, "Starlight", artist = "Alpha")
        val b = sampleSong(2L, "Noise", artist = "Beta")
        val c = sampleSong(3L, "Starfall", artist = "Starband")
        repo.emit(listOf(a, b, c))
        vm.onSearchQueryChange("starband")
        assertEquals(listOf(c), vm.uiState.value.filteredSongs)
        vm.onSearchQueryChange("star")
        assertEquals(listOf(a, c), vm.uiState.value.filteredSongs)
        vm.onSongClick(c)
        assertEquals(listOf(a, c), vm.playerState.value.queue)
        assertEquals(c, vm.playerState.value.currentSong)
        val d = sampleSong(4L, "Stardust", artist = "Gamma")
        repo.emit(listOf(a, b, c, d))
        assertEquals(listOf(a, c, d), vm.uiState.value.filteredSongs)
        vm.onClearSearch()
        assertEquals(listOf(a, b, c, d), vm.uiState.value.filteredSongs)
    }

    @Test
    fun playlistsTab_supportsCreateRenameAndDelete() = runTest {
        val vm = LibraryViewModel(FakeMusicRepository(), FakePlaylistRepository(), FakePlayerController())
        vm.onSelectTab(LibraryTab.PLAYLISTS)
        assertEquals(LibraryTab.PLAYLISTS, vm.uiState.value.selectedTab)
        vm.onCreatePlaylist("Driving")
        val created = vm.uiState.value.playlists.single()
        assertEquals("Driving", created.name)
        vm.onRenamePlaylist(created.id, "Night Drive")
        assertEquals("Night Drive", vm.uiState.value.playlists.single().name)
        vm.onDeletePlaylist(created.id)
        assertTrue(vm.uiState.value.playlists.isEmpty())
    }

    @Test
    fun foldersTab_groupsByFolderAndSearchesByFolderPathOrSong() = runTest {
        val repo = FakeMusicRepository()
        val vm = LibraryViewModel(repo, FakePlaylistRepository(), FakePlayerController())
        val ost1 = sampleSong(1L, "Sunrise", artist = "Sawano", folderName = "OST", folderPath = "Music/OST")
        val ost2 = sampleSong(2L, "Sunset", artist = "Sawano", folderName = "OST", folderPath = "Music/OST")
        val dl = sampleSong(3L, "Demo Tape", artist = "Indie", folderName = "Download", folderPath = "Download")
        repo.emit(listOf(ost1, ost2, dl))

        assertEquals(listOf("Download", "OST"), vm.uiState.value.folders.map { it.name })
        assertEquals(2, vm.uiState.value.folders.first { it.name == "OST" }.songCount)

        vm.onFolderSearchQueryChange("sawano")
        assertEquals(listOf("OST"), vm.uiState.value.filteredFolders.map { it.name })

        vm.onFolderSearchQueryChange("music/ost")
        assertEquals(listOf("OST"), vm.uiState.value.filteredFolders.map { it.name })

        vm.onFolderSearchQueryChange("demo")
        assertEquals(listOf("Download"), vm.uiState.value.filteredFolders.map { it.name })

        vm.onClearFolderSearch()
        assertEquals(2, vm.uiState.value.filteredFolders.size)
    }

    @Test
    fun formatDuration_formatsEdgeCases() {
        assertEquals("0:00", formatDuration(-500L))
        assertEquals("0:00", formatDuration(0L))
        assertEquals("1:05", formatDuration(65_000L))
        assertEquals("1:01:01", formatDuration(3_661_000L))
    }

    private class FakeMusicRepository(var errorToThrow: Throwable? = null) : MusicRepository {
        private val updates = MutableSharedFlow<List<Song>>(extraBufferCapacity = 4)
        var refreshCalls = 0
        suspend fun emit(songs: List<Song>) = updates.emit(songs)
        override fun observeSongs(): Flow<List<Song>> =
            errorToThrow?.let { err -> flow { throw err } } ?: updates
        override suspend fun getSongs(): List<Song> = emptyList()
        override fun refresh() { refreshCalls++ }
    }

    private fun sampleSong(
        id: Long,
        title: String,
        artist: String = "Artist $id",
        folderName: String = "Music",
        folderPath: String = "Music",
    ) = Song(
        id, title, artist, "Album $id", id, 200_000L,
        TestUri("content://media/external/audio/media/$id"),
        folderName = folderName,
        folderPath = folderPath,
    )
}
