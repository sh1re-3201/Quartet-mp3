package com.player.quartet.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.player.quartet.data.model.AudioFolderSummary
import com.player.quartet.data.model.PlaylistSummary
import com.player.quartet.data.model.Song
import com.player.quartet.data.model.filterFolders
import com.player.quartet.data.model.groupSongsByFolder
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

enum class LibraryTab { FOLDERS, SONGS, PLAYLISTS }

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.FOLDERS,
    val isLoading: Boolean = true,
    val songs: List<Song> = emptyList(),
    val filteredSongs: List<Song> = emptyList(),
    val folders: List<AudioFolderSummary> = emptyList(),
    val filteredFolders: List<AudioFolderSummary> = emptyList(),
    val folderSearchQuery: String = "",
    val playlists: List<PlaylistSummary> = emptyList(),
    val isPlaylistsLoading: Boolean = true,
    val playlistsErrorMessage: String? = null,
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
    private var playlistsJob: Job? = null

    init {
        observeLibrary()
        observePlaylists()
    }

    fun retry() {
        musicRepository.refresh()
        observeLibrary()
        observePlaylists()
    }

    fun onSelectTab(tab: LibraryTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(searchQuery = query, filteredSongs = filterSongs(current.songs, query))
        }
    }

    fun onClearSearch() = onSearchQueryChange("")

    fun onFolderSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                folderSearchQuery = query,
                filteredFolders = filterFolders(current.folders, current.songs, query),
            )
        }
    }

    fun onClearFolderSearch() = onFolderSearchQueryChange("")

    fun onSongClick(song: Song) {
        val visibleSongs = _uiState.value.filteredSongs
        val index = visibleSongs.indexOfFirst { it.id == song.id }
        if (index >= 0) playerController.playQueue(visibleSongs, index)
        else playerController.playQueue(listOf(song), 0)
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

    fun onTogglePlayPause() = playerController.togglePlayPause()
    fun onSkipNext() = playerController.seekToNext()

    private fun observeLibrary() {
        observeJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeJob = viewModelScope.launch {
            musicRepository.observeSongs()
                .catch { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: DEFAULT_ERROR_MESSAGE)
                    }
                }
                .collect { songs ->
                    val folders = groupSongsByFolder(songs)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            songs = songs,
                            filteredSongs = filterSongs(songs, it.searchQuery),
                            folders = folders,
                            filteredFolders = filterFolders(folders, songs, it.folderSearchQuery),
                            errorMessage = null,
                        )
                    }
                }
        }
    }

    private fun observePlaylists() {
        playlistsJob?.cancel()
        _uiState.update { it.copy(isPlaylistsLoading = true, playlistsErrorMessage = null) }
        playlistsJob = viewModelScope.launch {
            playlistRepository.observePlaylists()
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            isPlaylistsLoading = false,
                            playlistsErrorMessage = error.message ?: DEFAULT_PLAYLISTS_ERROR,
                        )
                    }
                }
                .collect { playlists ->
                    _uiState.update {
                        it.copy(isPlaylistsLoading = false, playlists = playlists, playlistsErrorMessage = null)
                    }
                }
        }
    }

    private fun filterSongs(songs: List<Song>, query: String): List<Song> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return songs
        return songs.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.artist.contains(trimmed, ignoreCase = true)
        }
    }

    companion object {
        private const val DEFAULT_ERROR_MESSAGE = "Unable to read local audio library."
        private const val DEFAULT_PLAYLISTS_ERROR = "Unable to load playlists."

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
