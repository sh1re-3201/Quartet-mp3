package com.player.quartet.ui.folder

import android.net.TestUri
import com.player.quartet.data.model.Song
import com.player.quartet.data.model.encodeFolderKey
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

class FolderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsOnlyFolderSongs_andScopesPlayShuffleAndTapQueueToFolder() = runTest {
        val ost1 = sampleSong(1L, "Theme", "Sawano", "OST", "Music/OST")
        val ost2 = sampleSong(2L, "Finale", "Sawano", "OST", "Music/OST")
        val other = sampleSong(3L, "Noise", "Other", "Downloads", "Download")
        val repo = FlakyMusicRepo(listOf(ost1, ost2, other))
        val player = FakePlayerController()
        val vm = FolderViewModel(encodeFolderKey("Music/OST"), repo, player)

        assertFalse(vm.uiState.value.isLoading)
        assertEquals("OST", vm.uiState.value.folder?.name)
        assertEquals(listOf(ost1, ost2), vm.uiState.value.filteredSongs)

        vm.onPlayFolder()
        assertEquals(listOf(ost1, ost2), vm.playerState.value.queue)
        assertEquals(ost1, vm.playerState.value.currentSong)
        assertTrue(vm.playerState.value.isPlaying)

        vm.onTogglePlayPause()
        assertFalse(vm.playerState.value.isPlaying)

        vm.onShufflePlay()
        assertTrue(vm.playerState.value.shuffle)
        assertEquals(listOf(ost1, ost2), vm.playerState.value.queue)

        vm.onSongClick(ost2)
        assertEquals(ost2, vm.playerState.value.currentSong)
        assertEquals(listOf(ost1, ost2), vm.playerState.value.queue)

        vm.onSongClick(ost1)
        vm.onSkipNext()
        assertEquals(ost2, vm.playerState.value.currentSong)
    }

    @Test
    fun searchFiltersWithinFolder_andPlaysFilteredQueue() = runTest {
        val s1 = sampleSong(1L, "Starlight", "Alpha", "Rock", "Music/Rock")
        val s2 = sampleSong(2L, "Rain", "Beta", "Rock", "Music/Rock")
        val s3 = sampleSong(3L, "Stardust", "Gamma", "Rock", "Music/Rock")
        val vm = FolderViewModel(
            encodeFolderKey("Music/Rock"),
            FlakyMusicRepo(listOf(s1, s2, s3)),
            FakePlayerController(),
        )

        vm.onSearchQueryChange("star")
        assertEquals(listOf(s1, s3), vm.uiState.value.filteredSongs)

        vm.onSongClick(s3)
        assertEquals(listOf(s1, s3), vm.playerState.value.queue)
        assertEquals(s3, vm.playerState.value.currentSong)

        vm.onClearSearch()
        assertEquals(listOf(s1, s2, s3), vm.uiState.value.filteredSongs)
    }

    @Test
    fun missingFolderAndErrorRecovery_updateUiStateCleanly() = runTest {
        val missingVm = FolderViewModel(
            encodeFolderKey("Music/Deleted"),
            FlakyMusicRepo(listOf(sampleSong(1L, "A", "B", "Rock", "Music/Rock"))),
            FakePlayerController(),
        )
        assertFalse(missingVm.uiState.value.isLoading)
        assertNull(missingVm.uiState.value.folder)
        assertNull(missingVm.uiState.value.errorMessage)

        val repo = FlakyMusicRepo(emptyList(), error = SecurityException("Denied"))
        val errorVm = FolderViewModel(encodeFolderKey("Music/Rock"), repo, FakePlayerController())
        assertEquals("Denied", errorVm.uiState.value.errorMessage)

        val recovered = sampleSong(9L, "Back", "Artist", "Rock", "Music/Rock")
        repo.error = null
        repo.emit(listOf(recovered))
        errorVm.retry()

        assertEquals(1, repo.refreshCalls)
        assertNull(errorVm.uiState.value.errorMessage)
        assertEquals(listOf(recovered), errorVm.uiState.value.filteredSongs)
    }

    private class FlakyMusicRepo(
        initial: List<Song>,
        var error: Throwable? = null,
    ) : MusicRepository {
        private val songs = MutableStateFlow(initial)
        var refreshCalls = 0
        fun emit(newSongs: List<Song>) { songs.value = newSongs }
        override fun observeSongs(): Flow<List<Song>> =
            error?.let { err -> flow { throw err } } ?: songs
        override suspend fun getSongs(): List<Song> = songs.value
        override fun refresh() { refreshCalls++ }
    }

    private fun sampleSong(
        id: Long,
        title: String,
        artist: String,
        folderName: String,
        folderPath: String,
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = "Album $id",
        albumId = id,
        durationMs = 190_000L,
        contentUri = TestUri("content://media/external/audio/media/$id"),
        folderName = folderName,
        folderPath = folderPath,
    )
}
