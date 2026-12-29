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
            val rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED) ||
                _state.value.queue.size != player.mediaItemCount
            syncState(player, rebuildQueue = rebuildQueue)
        }
    }

    override fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val mediaController = runCatching { future.get() }.getOrNull() ?: return@addListener
                if (controllerFuture !== future) {
                    MediaController.releaseFuture(future)
                    return@addListener
                }
                controller = mediaController
                mediaController.addListener(playerListener)
                pendingAction?.invoke(mediaController)
                pendingAction = null
                syncState(mediaController, rebuildQueue = true)
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    override fun setUiVisible(visible: Boolean) {
        isUiVisible = visible
        if (visible) {
            controller?.let { syncState(it, rebuildQueue = false) }
        } else {
            updatePolling()
        }
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) {
        startQueue(songs, startIndex, enableShuffle = null)
    }

    override fun shufflePlayQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        startQueue(songs, songs.indices.random(), enableShuffle = true)
    }

    private fun startQueue(songs: List<Song>, startIndex: Int, enableShuffle: Boolean?) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val items = songs.map(mapper::toMediaItem)
        val action: (MediaController) -> Unit = { mc ->
            if (enableShuffle != null) mc.shuffleModeEnabled = enableShuffle
            mc.setMediaItems(items, safeIndex, 0L)
            mc.prepare()
            mc.play()
        }
        val active = controller
        if (active != null) action(active) else { pendingAction = action; connect() }
    }

    override fun togglePlayPause() {
        val active = controller ?: return
        if (active.isPlaying) {
            active.pause()
        } else {
            if (active.playbackState == Player.STATE_IDLE) active.prepare()
            active.play()
        }
    }

    override fun seekToNext() { controller?.seekToNext() }
    override fun seekToPrevious() { controller?.seekToPrevious() }

    override fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        controller?.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    override fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    override fun cycleRepeatMode() { controller?.let { it.repeatMode = _state.value.repeatMode.nextInCycle().toMedia3() } }

    override fun release() {
        pollingJob?.cancel()
        pollingJob = null
        pendingAction = null
        controller?.removeListener(playerListener)
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }

    private fun syncState(player: Player, rebuildQueue: Boolean) {
        val queue = if (rebuildQueue) {
            List(player.mediaItemCount) { index ->
                mapper.toSong(player.getMediaItemAt(index))
            }.filterNotNull()
        } else {
            _state.value.queue
        }
        val currentSong = player.currentMediaItem?.let(mapper::toSong)
        val rawDuration = player.duration
        val durationMs = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) {
            rawDuration
        } else {
            currentSong?.durationMs ?: 0L
        }
        _state.value = PlayerState(
            currentSong = currentSong,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = durationMs,
            shuffle = player.shuffleModeEnabled,
            repeatMode = RepeatMode.fromMedia3(player.repeatMode),
            queue = queue,
        )
        updatePolling()
    }

    private fun updatePolling() {
        val shouldPoll = isUiVisible && controller?.isPlaying == true
        if (shouldPoll && pollingJob == null) {
            pollingJob = scope.launch {
                while (isActive) {
                    delay(POSITION_POLL_INTERVAL_MS)
                    val active = controller ?: break
                    _state.update { it.copy(positionMs = active.currentPosition.coerceAtLeast(0L)) }
                }
            }
        } else if (!shouldPoll) {
            pollingJob?.cancel()
            pollingJob = null
        }
    }

    private companion object {
        const val POSITION_POLL_INTERVAL_MS = 500L
    }
}
