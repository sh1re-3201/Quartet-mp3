package com.player.quartet.ui.folder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.player.quartet.data.model.AudioFolderDetail
import com.player.quartet.data.model.Song
import com.player.quartet.data.model.buildFolderDetail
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

data class FolderUiState(
    val isLoading: Boolean = true,
    val folder: AudioFolderDetail? = null,
    val searchQuery: String = "",
    val filteredSongs: List<Song> = emptyList(),
    val errorMessage: String? = null,
)

class FolderViewModel(
    private val folderKey: String,
    private val musicRepository: MusicRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FolderUiState())
    val uiState: StateFlow<FolderUiState> = _uiState.asStateFlow()
    val playerState: StateFlow<PlayerState> = playerController.state

    private var observeJob: Job? = null

    init {
        observeFolder()
    }

    fun retry() {
        musicRepository.refresh()
        observeFolder()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredSongs = filterSongs(current.folder?.songs.orEmpty(), query),
            )
        }
    }

    fun onClearSearch() = onSearchQueryChange("")

    fun onPlayFolder() {
        val songs = _uiState.value.folder?.songs.orEmpty()
        if (songs.isNotEmpty()) playerController.playQueue(songs, 0)
    }

    fun onShufflePlay() {
        val songs = _uiState.value.folder?.songs.orEmpty()
        if (songs.isNotEmpty()) playerController.shufflePlayQueue(songs)
    }

    fun onSongClick(song: Song) {
        val visibleSongs = _uiState.value.filteredSongs
        val index = visibleSongs.indexOfFirst { it.id == song.id }
        if (index >= 0) playerController.playQueue(visibleSongs, index)
        else playerController.playQueue(listOf(song), 0)
    }

    fun onTogglePlayPause() = playerController.togglePlayPause()
    fun onSkipNext() = playerController.seekToNext()

    private fun observeFolder() {
        observeJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeJob = viewModelScope.launch {
            musicRepository.observeSongs()
                .catch { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: DEFAULT_ERROR)
                    }
                }
                .collect { songs ->
                    val detail = buildFolderDetail(folderKey, songs)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            folder = detail,
                            filteredSongs = filterSongs(detail?.songs.orEmpty(), it.searchQuery),
                            errorMessage = null,
                        )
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
        private const val DEFAULT_ERROR = "Unable to load folder."

        fun factory(
            folderKey: String,
            musicRepository: MusicRepository,
            playerController: PlayerController,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                FolderViewModel(folderKey, musicRepository, playerController)
            }
        }
    }
}
