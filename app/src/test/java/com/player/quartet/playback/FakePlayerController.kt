package com.player.quartet.playback

import com.player.quartet.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakePlayerController : PlayerController {
    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    var connectCalls = 0
    var releaseCalls = 0
    var isUiVisible = false
        private set
    private var currentIndex = -1

    override fun connect() {
        connectCalls++
    }

    override fun setUiVisible(visible: Boolean) {
        isUiVisible = visible
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty()) return
        currentIndex = startIndex.coerceIn(0, songs.lastIndex)
        val song = songs[currentIndex]
        _state.update {
            it.copy(
                queue = songs,
                currentSong = song,
                durationMs = song.durationMs,
                positionMs = 0L,
                isPlaying = true,
            )
        }
    }

    override fun shufflePlayQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        currentIndex = 0
        val song = songs[currentIndex]
        _state.update {
            it.copy(
                queue = songs,
                currentSong = song,
                durationMs = song.durationMs,
                positionMs = 0L,
                shuffle = true,
                isPlaying = true,
            )
        }
    }

    override fun togglePlayPause() {
        _state.update { it.copy(isPlaying = !it.isPlaying) }
    }

    override fun seekToNext() {
        val queue = _state.value.queue
        if (queue.isEmpty() || currentIndex !in queue.indices) return
        if (currentIndex < queue.lastIndex) {
            currentIndex++
            val song = queue[currentIndex]
            _state.update { it.copy(currentSong = song, durationMs = song.durationMs, positionMs = 0L) }
        }
    }

    override fun seekToPrevious() {
        val queue = _state.value.queue
        if (queue.isEmpty() || currentIndex !in queue.indices) return
        if (currentIndex > 0) {
            currentIndex--
            val song = queue[currentIndex]
            _state.update { it.copy(currentSong = song, durationMs = song.durationMs, positionMs = 0L) }
        }
    }

    override fun seekTo(positionMs: Long) {
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    override fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
    }

    override fun cycleRepeatMode() {
        _state.update { it.copy(repeatMode = it.repeatMode.nextInCycle()) }
    }

    override fun release() {
        releaseCalls++
    }
}
