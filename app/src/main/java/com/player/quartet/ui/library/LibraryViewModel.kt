package com.player.quartet.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.playback.PlayerController
import com.player.quartet.playback.PlayerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val isLoading: Boolean = true,
    val songs: List<Song> = emptyList(),
    val filteredSongs: List<Song> = emptyList(),
    val searchQuery: String = "",
    val errorMessage: String? = null,
)

class LibraryViewModel(
    private val musicRepository: MusicRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    val playerState: StateFlow<PlayerState> = playerController.state

    private var observeJob: Job? = null

    init {
        observeLibrary()
    }

    fun retry() {
        observeLibrary()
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
            playerController: PlayerController,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LibraryViewModel(musicRepository, playerController)
            }
        }
    }
}
