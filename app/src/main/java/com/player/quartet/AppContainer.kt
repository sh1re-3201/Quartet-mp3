package com.player.quartet

import android.content.Context
import com.player.quartet.data.db.AppDatabase
import com.player.quartet.data.media.MediaStoreDataSource
import com.player.quartet.data.repo.DefaultMusicRepository
import com.player.quartet.data.repo.DefaultPlaylistRepository
import com.player.quartet.data.repo.DefaultSettingsRepository
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.data.repo.PlaylistRepository
import com.player.quartet.data.repo.SettingsRepository
import com.player.quartet.playback.DefaultPlayerController
import com.player.quartet.playback.MediaItemMapper
import com.player.quartet.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val database: AppDatabase by lazy { AppDatabase.build(appContext) }

    private val mediaStoreDataSource by lazy {
        MediaStoreDataSource(contentResolver = appContext.contentResolver)
    }

    val musicRepository: MusicRepository by lazy {
        DefaultMusicRepository(
            mediaSource = mediaStoreDataSource,
            shareScope = appScope,
        )
    }

    val playlistRepository: PlaylistRepository by lazy {
        DefaultPlaylistRepository(
            playlistDao = database.playlistDao(),
            musicRepository = musicRepository,
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        DefaultSettingsRepository.create(appContext)
    }

    val mediaItemMapper = MediaItemMapper()

    val playerController: PlayerController by lazy {
        DefaultPlayerController(
            context = appContext,
            mapper = mediaItemMapper,
        )
    }
}
