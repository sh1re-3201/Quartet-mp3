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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RestoredQueue(
    val songs: List<Song>,
    val startIndex: Int,
    val startPositionMs: Long,
)

fun resolveRestoredQueue(
    snapshot: PlaybackSnapshot,
    availableSongs: List<Song>,
): RestoredQueue? {
    if (snapshot.queueSongIds.isEmpty() || availableSongs.isEmpty()) return null
    val songsById = availableSongs.associateBy { it.id }
    val resolvedSongs = snapshot.queueSongIds.mapNotNull { songsById[it] }
    if (resolvedSongs.isEmpty()) return null

    val safeSavedIndex = snapshot.currentIndex.coerceIn(0, snapshot.queueSongIds.lastIndex)
    val targetSongId = snapshot.queueSongIds[safeSavedIndex]
    val exactIndex = resolvedSongs.indexOfFirst { it.id == targetSongId }
    if (exactIndex >= 0) {
        return RestoredQueue(
            songs = resolvedSongs,
            startIndex = exactIndex,
            startPositionMs = snapshot.positionMs.coerceAtLeast(0L),
        )
    }

    val nextSurvivingId = snapshot.queueSongIds
        .drop(safeSavedIndex + 1)
        .firstOrNull { it in songsById }
    val fallbackIndex = nextSurvivingId
        ?.let { id -> resolvedSongs.indexOfFirst { it.id == id } }
        ?.takeIf { it >= 0 }
        ?: resolvedSongs.lastIndex
    return RestoredQueue(
        songs = resolvedSongs,
        startIndex = fallbackIndex,
        startPositionMs = 0L,
    )
}

class QueuePersistenceHelper(
    private val settingsRepository: SettingsRepository,
    private val musicRepository: MusicRepository,
    private val mapper: MediaItemMapper,
    private val scope: CoroutineScope,
    private val hasAudioPermission: () -> Boolean,
) {

    private var isRestoring = false
    private var checkpointJob: Job? = null

    fun attachToPlayer(player: Player) {
        player.addListener(
            object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    if (isRestoring) return
                    updateCheckpointing(player)
                    val modesChanged = events.containsAny(
                        Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED,
                    )
                    if (player.mediaItemCount == 0) {
                        if (modesChanged) {
                            val shuffle = player.shuffleModeEnabled
                            val repeat = RepeatMode.fromMedia3(player.repeatMode)
                            scope.launch { settingsRepository.savePlaybackModes(shuffle, repeat) }
                        }
                        return
                    }
                    val shouldSave = modesChanged || events.containsAny(
                        Player.EVENT_TIMELINE_CHANGED,
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_POSITION_DISCONTINUITY,
                    )
                    if (shouldSave) {
                        val snapshot = captureSnapshot(player)
                        scope.launch { settingsRepository.saveSnapshot(snapshot) }
                    }
                }
            },
        )
        scope.launch { restoreIntoPlayerIfEmpty(player) }
    }

    @OptIn(UnstableApi::class)
    suspend fun loadResumptionItems(player: Player): MediaSession.MediaItemsWithStartPosition? {
        val snapshot = settingsRepository.getSnapshot()
        player.shuffleModeEnabled = snapshot.shuffle
        player.repeatMode = snapshot.repeatMode.toMedia3()
        if (!hasAudioPermission()) return null
        val songs = runCatching { musicRepository.getSongs() }.getOrDefault(emptyList())
        val restored = resolveRestoredQueue(snapshot, songs) ?: return null
        return MediaSession.MediaItemsWithStartPosition(
            restored.songs.map(mapper::toMediaItem),
            restored.startIndex,
            restored.startPositionMs,
        )
    }

    fun flushSnapshot(player: Player) {
        checkpointJob?.cancel()
        checkpointJob = null
        if (!isRestoring && player.mediaItemCount > 0) {
            val snapshot = captureSnapshot(player)
            CoroutineScope(Dispatchers.IO).launch { settingsRepository.saveSnapshot(snapshot) }
        }
    }

    private suspend fun restoreIntoPlayerIfEmpty(player: Player) {
        if (player.mediaItemCount > 0) return
        isRestoring = true
        try {
            val snapshot = settingsRepository.getSnapshot()
            if (player.mediaItemCount > 0) return
            player.shuffleModeEnabled = snapshot.shuffle
            player.repeatMode = snapshot.repeatMode.toMedia3()
            if (snapshot.queueSongIds.isEmpty() || !hasAudioPermission()) return
            val songs = runCatching { musicRepository.getSongs() }.getOrDefault(emptyList())
            if (player.mediaItemCount > 0) return
            val restored = resolveRestoredQueue(snapshot, songs) ?: return
            player.playWhenReady = false
            player.setMediaItems(
                restored.songs.map(mapper::toMediaItem),
                restored.startIndex,
                restored.startPositionMs,
            )
            player.prepare()
        } finally {
            isRestoring = false
        }
    }

    private fun updateCheckpointing(player: Player) {
        val shouldCheckpoint = player.isPlaying && !isRestoring
        if (shouldCheckpoint && checkpointJob == null) {
            checkpointJob = scope.launch {
                while (isActive) {
                    delay(CHECKPOINT_INTERVAL_MS)
                    if (!isRestoring && player.mediaItemCount > 0 && player.isPlaying) {
                        val snapshot = captureSnapshot(player)
                        settingsRepository.saveSnapshot(snapshot)
                    }
                }
            }
        } else if (!shouldCheckpoint) {
            checkpointJob?.cancel()
            checkpointJob = null
        }
    }

    private fun captureSnapshot(player: Player): PlaybackSnapshot {
        val ids = List(player.mediaItemCount) { idx ->
            player.getMediaItemAt(idx).mediaId.toLongOrNull()
        }.filterNotNull()
        return PlaybackSnapshot(
            queueSongIds = ids,
            currentIndex = player.currentMediaItemIndex.coerceAtLeast(0),
            positionMs = player.currentPosition.coerceAtLeast(0L),
            shuffle = player.shuffleModeEnabled,
            repeatMode = RepeatMode.fromMedia3(player.repeatMode),
        )
    }

    private companion object {
        const val CHECKPOINT_INTERVAL_MS = 5_000L
    }
}
