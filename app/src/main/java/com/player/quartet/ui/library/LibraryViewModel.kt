package com.player.quartet.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.player.quartet.data.model.PlaylistSummary
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.data.repo.PlaylistRepository
import com.player.quartet.playback.PlayerController
import com.player.quartet.playback.PlayerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTab { SONGS, PLAYLISTS }

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.SONGS,
    val isLoading: Boolean = true,
    val songs: List<Song> = emptyList(),
    val filteredSongs: List<Song> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val searchQuery: String = "",
    val errorMessage: String? = null,
)

class LibraryViewModel(
    private val musicRepository: MusicRepository,
    private val playlistRepository: PlaylistRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    val playerState: StateFlow<PlayerState> = playerController.state

    private var observeJob: Job? = null

    init {
        observeLibrary()
        observePlaylists()
    }

    fun retry() {
        observeLibrary()
    }

    fun onSelectTab(tab: LibraryTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredSongs = filterSongs(current.songs, query),
            )
        }
    }

    fun onClearSearch() {
        onSearchQueryChange("")
    }

    fun onSongClick(song: Song) {
        val visibleSongs = _uiState.value.filteredSongs
        val index = visibleSongs.indexOfFirst { it.id == song.id }
        if (index >= 0) {
            playerController.playQueue(visibleSongs, index)
        } else {
            playerController.playQueue(listOf(song), 0)
        }
    }

    fun onCreatePlaylist(name: String) {
        viewModelScope.launch { playlistRepository.createPlaylist(name) }
    }

    fun onRenamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { playlistRepository.renamePlaylist(playlistId, newName) }
    }

    fun onDeletePlaylist(playlistId: Long) {
        viewModelScope.launch { playlistRepository.deletePlaylist(playlistId) }
    }

    fun onTogglePlayPause() {
        playerController.togglePlayPause()
    }

    fun onSkipNext() {
        playerController.seekToNext()
    }

    private fun observeLibrary() {
        observeJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeJob = viewModelScope.launch {
            musicRepository.observeSongs()
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: DEFAULT_ERROR_MESSAGE,
                        )
                    }
                }
                .collect { songs ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            songs = songs,
                            filteredSongs = filterSongs(songs, it.searchQuery),
                            errorMessage = null,
                        )
                    }
                }
        }
    }

    private fun observePlaylists() {
        viewModelScope.launch {
            playlistRepository.observePlaylists()
                .collect { playlists ->
                    _uiState.update { it.copy(playlists = playlists) }
                }
        }
    }

    private fun filterSongs(songs: List<Song>, query: String): List<Song> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return songs
        return songs.filter { song ->
            song.title.contains(trimmed, ignoreCase = true) ||
                song.artist.contains(trimmed, ignoreCase = true)
        }
    }

    companion object {
        private const val DEFAULT_ERROR_MESSAGE = "Unable to read local audio library."

        fun factory(
            musicRepository: MusicRepository,
            playlistRepository: PlaylistRepository,
            playerController: PlayerController,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LibraryViewModel(musicRepository, playlistRepository, playerController)
            }
        }
    }
}
