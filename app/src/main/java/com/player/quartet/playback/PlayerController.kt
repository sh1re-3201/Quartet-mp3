package com.player.quartet.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.player.quartet.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface PlayerController {
    val state: StateFlow<PlayerState>
    fun connect()
    fun setUiVisible(visible: Boolean)
    fun playQueue(songs: List<Song>, startIndex: Int = 0)
    fun shufflePlayQueue(songs: List<Song>)
    fun togglePlayPause()
    fun seekToNext()
    fun seekToPrevious()
    fun seekTo(positionMs: Long)
    fun toggleShuffle()
    fun cycleRepeatMode()
    fun release()
}

class DefaultPlayerController(
    context: Context,
    private val mapper: MediaItemMapper = MediaItemMapper(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : PlayerController {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pollingJob: Job? = null
    private var pendingAction: ((MediaController) -> Unit)? = null
    private var isUiVisible = false

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val rebuild = events.contains(Player.EVENT_TIMELINE_CHANGED) ||
                _state.value.queue.size != player.mediaItemCount
            syncState(player, rebuildQueue = rebuild)
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(mc: MediaController) {
            if (controller === mc || controller == null) {
                stopPolling()
                controller = null
                controllerFuture = null
                _state.update { it.copy(isPlaying = false, isBuffering = false) }
            }
        }
    }

    private fun connected(): MediaController? = controller?.takeIf { it.isConnected }

    override fun connect() {
        if (controller?.isConnected == false) {
            controller?.removeListener(playerListener)
            controller = null
            controllerFuture?.let(MediaController::releaseFuture)
            controllerFuture = null
        }
        if (controllerFuture != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).setListener(controllerListener).buildAsync()
        controllerFuture = future
        future.addListener({
            val mc = runCatching { future.get() }.getOrNull()
            if (mc == null || controllerFuture !== future || !mc.isConnected) {
                if (controllerFuture === future) controllerFuture = null
                MediaController.releaseFuture(future)
                return@addListener
            }
            controller = mc
            mc.addListener(playerListener)
            pendingAction?.invoke(mc)
            pendingAction = null
            syncState(mc, rebuildQueue = true)
        }, ContextCompat.getMainExecutor(appContext))
    }

    override fun setUiVisible(visible: Boolean) {
        isUiVisible = visible
        val active = connected()
        if (visible && active != null) syncState(active, rebuildQueue = false) else updatePolling()
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) = startQueue(songs, startIndex, null)
    override fun shufflePlayQueue(songs: List<Song>) {
        if (songs.isNotEmpty()) startQueue(songs, C.INDEX_UNSET, true)
    }

    private fun startQueue(songs: List<Song>, startIndex: Int, enableShuffle: Boolean?) {
        if (songs.isEmpty()) return
        val idx = if (startIndex == C.INDEX_UNSET) C.INDEX_UNSET else startIndex.coerceIn(0, songs.lastIndex)
        val pos = if (idx == C.INDEX_UNSET) C.TIME_UNSET else 0L
        val items = songs.map(mapper::toMediaItem)
        val action: (MediaController) -> Unit = { mc ->
            if (enableShuffle != null) mc.shuffleModeEnabled = enableShuffle
            mc.setMediaItems(items, idx, pos)
            mc.prepare()
            mc.play()
        }
        val active = connected()
        if (active != null) action(active) else { pendingAction = action; connect() }
    }

    override fun togglePlayPause() {
        val active = connected() ?: return
        if (active.isPlaying) {
            active.pause()
        } else {
            when (active.playbackState) {
                Player.STATE_ENDED -> active.seekToDefaultPosition()
                Player.STATE_IDLE -> active.prepare()
            }
            active.play()
        }
    }

    override fun seekToNext() { connected()?.seekToNext() }
    override fun seekToPrevious() { connected()?.seekToPrevious() }
    override fun toggleShuffle() { connected()?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    override fun cycleRepeatMode() {
        connected()?.let { it.repeatMode = _state.value.repeatMode.nextInCycle().toMedia3() }
    }
    override fun seekTo(positionMs: Long) {
        val active = connected() ?: return
        val dur = _state.value.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        active.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }
    override fun release() {
        stopPolling(); pendingAction = null
        controller?.removeListener(playerListener); controller = null
        controllerFuture?.let(MediaController::releaseFuture); controllerFuture = null
    }
    private fun syncState(player: Player, rebuildQueue: Boolean) {
        val queue = if (rebuildQueue) {
            List(player.mediaItemCount) { mapper.toSong(player.getMediaItemAt(it)) }.filterNotNull()
        } else _state.value.queue
        val currentSong = player.currentMediaItem?.let(mapper::toSong)
        val rawDur = player.duration
        val dur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else currentSong?.durationMs ?: 0L
        _state.value = PlayerState(
            currentSong = currentSong, isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0L), durationMs = dur,
            shuffle = player.shuffleModeEnabled, repeatMode = RepeatMode.fromMedia3(player.repeatMode),
            queue = queue, errorMessage = player.playerError?.let { PLAYBACK_ERROR_MESSAGE },
        )
        updatePolling()
    }

    private fun updatePolling() {
        val shouldPoll = isUiVisible && connected()?.isPlaying == true
        if (shouldPoll && pollingJob?.isActive != true) {
            pollingJob = scope.launch {
                try {
                    while (isActive) {
                        delay(POSITION_POLL_INTERVAL_MS)
                        val active = connected() ?: break
                        _state.update { it.copy(positionMs = active.currentPosition.coerceAtLeast(0L)) }
                    }
                } finally { pollingJob = null }
            }
        } else if (!shouldPoll) stopPolling()
    }

    private fun stopPolling() { pollingJob?.cancel(); pollingJob = null }

    private companion object {
        const val POSITION_POLL_INTERVAL_MS = 500L
        const val PLAYBACK_ERROR_MESSAGE = "Unable to play this audio file."
    }
}
