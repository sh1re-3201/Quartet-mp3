package com.player.quartet.ui.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.player.quartet.playback.PlayerController
import com.player.quartet.playback.PlayerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NowPlayingViewModel(
    private val playerController: PlayerController,
) : ViewModel() {

    val playerState: StateFlow<PlayerState> = playerController.state

    private val _scrubPositionMs = MutableStateFlow<Long?>(null)
    val scrubPositionMs: StateFlow<Long?> = _scrubPositionMs.asStateFlow()

    fun onSeekChange(fraction: Float) {
        val duration = playerState.value.durationMs.coerceAtLeast(0L)
        _scrubPositionMs.value = (fraction.coerceIn(0f, 1f) * duration).toLong()
    }

    fun onSeekFinished() {
        val target = _scrubPositionMs.value ?: return
        _scrubPositionMs.value = null
        playerController.seekTo(target)
    }

    fun onTogglePlayPause() {
        playerController.togglePlayPause()
    }

    fun onSkipNext() {
        playerController.seekToNext()
    }

    fun onSkipPrevious() {
        playerController.seekToPrevious()
    }

    fun onToggleShuffle() {
        playerController.toggleShuffle()
    }

    fun onCycleRepeatMode() {
        playerController.cycleRepeatMode()
    }

    companion object {
        fun factory(playerController: PlayerController): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    NowPlayingViewModel(playerController)
                }
            }
    }
}
