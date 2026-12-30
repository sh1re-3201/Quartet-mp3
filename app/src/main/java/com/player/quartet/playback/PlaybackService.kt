package com.player.quartet.playback

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.player.quartet.App
import com.player.quartet.MainActivity
import com.player.quartet.ui.permission.requiredAudioPermission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var persistenceHelper: QueuePersistenceHelper? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val container = (application as App).container
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // ExoPlayer lives strictly inside PlaybackService.
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        persistenceHelper = QueuePersistenceHelper(
            settingsRepository = container.settingsRepository,
            musicRepository = container.musicRepository,
            mapper = container.mediaItemMapper,
            scope = serviceScope,
            hasAudioPermission = {
                ContextCompat.checkSelfPermission(
                    this,
                    requiredAudioPermission(),
                ) == PackageManager.PERMISSION_GRANTED
            },
            ioScope = container.ioScope,
        ).also { helper -> helper.attachToPlayer(player) }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(SessionCallback(container.mediaItemMapper))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED ||
            player.playbackState == Player.STATE_IDLE
        ) {
            player?.let { persistenceHelper?.flushSnapshot(it) }
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            persistenceHelper?.flushSnapshot(player)
            player.release()
            release()
        }
        serviceScope.cancel()
        persistenceHelper = null
        mediaSession = null
        super.onDestroy()
    }

    private inner class SessionCallback(
        private val mediaItemMapper: MediaItemMapper,
    ) : MediaSession.Callback {

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
            val resolved = mediaItems.map(mediaItemMapper::resolveForPlayback)
            return if (resolved.any { it.localConfiguration?.uri == null }) {
                Futures.immediateFailedFuture(UnsupportedOperationException("Unresolvable mediaId"))
            } else {
                Futures.immediateFuture(resolved)
            }
        }

        @OptIn(UnstableApi::class)
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val resolved = mediaItems.map(mediaItemMapper::resolveForPlayback)
            return if (resolved.any { it.localConfiguration?.uri == null }) {
                Futures.immediateFailedFuture(UnsupportedOperationException("Unresolvable mediaId"))
            } else {
                Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs),
                )
            }
        }

        @OptIn(UnstableApi::class)
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            val helper = persistenceHelper
            if (helper == null) {
                future.setException(UnsupportedOperationException("Playback persistence unavailable"))
                return future
            }
            serviceScope.launch {
                try {
                    val restored = helper.loadResumptionItems(mediaSession.player, isForPlayback)
                    if (restored != null) {
                        future.set(restored)
                    } else {
                        future.setException(IllegalStateException("No saved queue to resume"))
                    }
                } catch (e: CancellationException) {
                    future.cancel(false)
                    throw e
                } catch (t: Throwable) {
                    future.setException(t)
                }
            }
            return future
        }
    }
}
