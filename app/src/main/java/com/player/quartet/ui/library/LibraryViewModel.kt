package com.player.quartet.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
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
    val errorMessage: String? = null,
)

class LibraryViewModel(
    private val musicRepository: MusicRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null

    init {
        observeLibrary()
    }

    fun retry() {
        observeLibrary()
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
                            errorMessage = null,
                        )
                    }
                }
        }
    }

    companion object {
        private const val DEFAULT_ERROR_MESSAGE = "Unable to read local audio library."

        fun factory(musicRepository: MusicRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    LibraryViewModel(musicRepository)
                }
            }
    }
}
