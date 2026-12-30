package com.player.quartet.playback

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.player.quartet.data.model.Song
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.data.repo.PlaybackSnapshot
import com.player.quartet.data.repo.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RestoredQueue(val songs: List<Song>, val startIndex: Int, val startPositionMs: Long)

fun resolveRestoredQueue(snapshot: PlaybackSnapshot, availableSongs: List<Song>): RestoredQueue? {
    if (snapshot.queueSongIds.isEmpty() || availableSongs.isEmpty()) return null
    val songsById = availableSongs.associateBy { it.id }
    val safeSavedIndex = snapshot.currentIndex.coerceIn(0, snapshot.queueSongIds.lastIndex)
    val resolvedSongs = mutableListOf<Song>()
    var exactResolvedIndex = -1
    var firstSurvivingAfterIndex = -1
    snapshot.queueSongIds.forEachIndexed { idx, id ->
        val song = songsById[id] ?: return@forEachIndexed
        resolvedSongs.add(song)
        if (idx == safeSavedIndex) exactResolvedIndex = resolvedSongs.lastIndex
        else if (idx > safeSavedIndex && firstSurvivingAfterIndex < 0) {
            firstSurvivingAfterIndex = resolvedSongs.lastIndex
        }
    }
    if (resolvedSongs.isEmpty()) return null
    return if (exactResolvedIndex >= 0) {
        RestoredQueue(resolvedSongs, exactResolvedIndex, snapshot.positionMs.coerceAtLeast(0L))
    } else {
        val fallback = if (firstSurvivingAfterIndex >= 0) firstSurvivingAfterIndex else resolvedSongs.lastIndex
        RestoredQueue(resolvedSongs, fallback, 0L)
    }
}

class QueuePersistenceHelper(
    private val settingsRepository: SettingsRepository,
    private val musicRepository: MusicRepository,
    private val mapper: MediaItemMapper,
    private val scope: CoroutineScope,
    private val hasAudioPermission: () -> Boolean,
    private val ioScope: CoroutineScope = scope,
) {
    private val writeMutex = Mutex()
    private var isRestoring = false
    private var userModifiedModes = false
    private var hasFlushed = false
    private var restoreJob: Job? = null
    private var checkpointJob: Job? = null

    fun attachToPlayer(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                val modesChanged = events.containsAny(
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                )
                val playbackChanged = events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY,
                )
                handlePlayerEvents(player, modesChanged, playbackChanged)
            }
        })
        restoreJob = scope.launch { restoreIntoPlayerIfEmpty(player) }
    }

    internal fun handlePlayerEvents(
        player: Player,
        modesChanged: Boolean,
        playbackChanged: Boolean,
    ) {
        if (isRestoring) return
        hasFlushed = false
        updateCheckpointing(player)
        if (modesChanged) userModifiedModes = true
        if (player.mediaItemCount == 0) {
            if (modesChanged) {
                val shuffle = player.shuffleModeEnabled
                val repeat = RepeatMode.fromMedia3(player.repeatMode)
                scope.launch { writeMutex.withLock { settingsRepository.savePlaybackModes(shuffle, repeat) } }
            }
            return
        }
        if (modesChanged || playbackChanged) enqueueSave(captureSnapshot(player))
    }

    @OptIn(UnstableApi::class)
    suspend fun loadResumptionItems(
        player: Player,
        isForPlayback: Boolean = true,
    ): MediaSession.MediaItemsWithStartPosition? {
        if (isForPlayback) { restoreJob?.cancel(); restoreJob = null }
        if (!hasAudioPermission()) return null
        val snapshot = settingsRepository.getSnapshot()
        val songs = runCatching { musicRepository.getSongs() }.getOrDefault(emptyList())
        val restored = resolveRestoredQueue(snapshot, songs) ?: return null
        if (isForPlayback) {
            isRestoring = true
            try {
                player.shuffleModeEnabled = snapshot.shuffle
                player.repeatMode = snapshot.repeatMode.toMedia3()
            } finally { isRestoring = false }
        }
        return MediaSession.MediaItemsWithStartPosition(
            restored.songs.map(mapper::toMediaItem), restored.startIndex, restored.startPositionMs,
        )
    }

    fun flushSnapshot(player: Player) {
        checkpointJob?.cancel(); checkpointJob = null
        if (!hasFlushed && !isRestoring && player.mediaItemCount > 0) {
            hasFlushed = true
            val snapshot = captureSnapshot(player)
            ioScope.launch { writeMutex.withLock { settingsRepository.saveSnapshot(snapshot) } }
        }
    }

    private suspend fun restoreIntoPlayerIfEmpty(player: Player) {
        if (player.mediaItemCount > 0) return
        val snapshot = settingsRepository.getSnapshot()
        if (player.mediaItemCount > 0) { updateCheckpointing(player); return }
        val songs = if (snapshot.queueSongIds.isNotEmpty() && hasAudioPermission()) {
            runCatching { musicRepository.getSongs() }.getOrDefault(emptyList())
        } else emptyList()
        if (player.mediaItemCount > 0) { updateCheckpointing(player); return }

        isRestoring = true
        try {
            if (!userModifiedModes) {
                player.shuffleModeEnabled = snapshot.shuffle
                player.repeatMode = snapshot.repeatMode.toMedia3()
            }
            val restored = resolveRestoredQueue(snapshot, songs) ?: return
            player.playWhenReady = false
            player.setMediaItems(restored.songs.map(mapper::toMediaItem), restored.startIndex, restored.startPositionMs)
            player.prepare()
        } finally { isRestoring = false }
    }

    private fun enqueueSave(snapshot: PlaybackSnapshot) {
        scope.launch { writeMutex.withLock { settingsRepository.saveSnapshot(snapshot) } }
    }

    private fun updateCheckpointing(player: Player) {
        val shouldCheckpoint = player.isPlaying && !isRestoring
        if (shouldCheckpoint && checkpointJob?.isActive != true) {
            checkpointJob = scope.launch {
                try {
                    while (isActive) {
                        delay(CHECKPOINT_INTERVAL_MS)
                        if (!isRestoring && player.mediaItemCount > 0 && player.isPlaying) {
                            val snapshot = captureSnapshot(player)
                            writeMutex.withLock { settingsRepository.saveSnapshot(snapshot) }
                        }
                    }
                } finally { checkpointJob = null }
            }
        } else if (!shouldCheckpoint) { checkpointJob?.cancel(); checkpointJob = null }
    }

    private fun captureSnapshot(player: Player): PlaybackSnapshot {
        val ids = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId.toLongOrNull() }.filterNotNull()
        return PlaybackSnapshot(
            queueSongIds = ids,
            currentIndex = player.currentMediaItemIndex.coerceAtLeast(0),
            positionMs = player.currentPosition.coerceAtLeast(0L),
            shuffle = player.shuffleModeEnabled,
            repeatMode = RepeatMode.fromMedia3(player.repeatMode),
        )
    }

    private companion object { const val CHECKPOINT_INTERVAL_MS = 5_000L }
}
