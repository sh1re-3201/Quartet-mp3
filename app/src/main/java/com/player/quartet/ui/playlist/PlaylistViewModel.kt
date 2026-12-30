package com.player.quartet.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.player.quartet.data.model.PlaylistDetail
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaylistUiState(
    val isLoading: Boolean = true,
    val playlist: PlaylistDetail? = null,
    val allLibrarySongs: List<Song> = emptyList(),
    val isDeleted: Boolean = false,
    val errorMessage: String? = null,
)

class PlaylistViewModel(
    private val playlistId: Long,
    private val playlistRepository: PlaylistRepository,
    private val musicRepository: MusicRepository,
    private val playerController: PlayerController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistUiState())
    val uiState: StateFlow<PlaylistUiState> = _uiState.asStateFlow()

    val playerState: StateFlow<PlayerState> = playerController.state

    private var observeJob: Job? = null

    init {
        observePlaylist()
    }

    fun retry() {
        musicRepository.refresh()
        observePlaylist()
    }

    fun onPlayPlaylist() {
        val songs = _uiState.value.playlist?.songs.orEmpty()
        if (songs.isNotEmpty()) playerController.playQueue(songs, 0)
    }

    fun onShufflePlay() {
        val songs = _uiState.value.playlist?.songs.orEmpty()
        if (songs.isNotEmpty()) playerController.shufflePlayQueue(songs)
    }

    fun onSongClick(song: Song) {
        val songs = _uiState.value.playlist?.songs.orEmpty()
        val index = songs.indexOfFirst { it.id == song.id }
        if (index >= 0) playerController.playQueue(songs, index)
    }

    fun onAddSongs(songIds: List<Long>) {
        viewModelScope.launch { playlistRepository.addSongsToPlaylist(playlistId, songIds) }
    }

    fun onRemoveSong(songId: Long) {
        viewModelScope.launch { playlistRepository.removeSongFromPlaylist(playlistId, songId) }
    }

    fun onReorderSongs(orderedSongIds: List<Long>) {
        viewModelScope.launch { playlistRepository.reorderPlaylistSongs(playlistId, orderedSongIds) }
    }

    fun onRenamePlaylist(newName: String) {
        viewModelScope.launch { playlistRepository.renamePlaylist(playlistId, newName) }
    }

    fun onDeletePlaylist() {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    fun onTogglePlayPause() {
        playerController.togglePlayPause()
    }

    fun onSkipNext() {
        playerController.seekToNext()
    }

    private fun observePlaylist() {
        observeJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeJob = viewModelScope.launch {
            combine(
                playlistRepository.observePlaylistDetail(playlistId),
                musicRepository.observeSongs(),
            ) { detail, librarySongs ->
                detail to librarySongs
            }
                .catch { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: DEFAULT_ERROR)
                    }
                }
                .collect { (detail, librarySongs) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            playlist = detail,
                            allLibrarySongs = librarySongs,
                            errorMessage = null,
                        )
                    }
                }
        }
    }

    companion object {
        private const val DEFAULT_ERROR = "Unable to load playlist."

        fun factory(
            playlistId: Long,
            playlistRepository: PlaylistRepository,
            musicRepository: MusicRepository,
            playerController: PlayerController,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PlaylistViewModel(playlistId, playlistRepository, musicRepository, playerController)
            }
        }
    }
}
