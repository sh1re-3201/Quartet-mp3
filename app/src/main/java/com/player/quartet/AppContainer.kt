package com.player.quartet

import android.content.Context
import com.player.quartet.data.media.MediaStoreDataSource
import com.player.quartet.data.repo.DefaultMusicRepository
import com.player.quartet.data.repo.MusicRepository
import com.player.quartet.playback.DefaultPlayerController
import com.player.quartet.playback.MediaItemMapper
import com.player.quartet.playback.PlayerController

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val mediaStoreDataSource = MediaStoreDataSource(
        contentResolver = appContext.contentResolver,
    )

    val musicRepository: MusicRepository = DefaultMusicRepository(
        mediaSource = mediaStoreDataSource,
    )

    val mediaItemMapper = MediaItemMapper()

    val playerController: PlayerController = DefaultPlayerController(
        context = appContext,
        mapper = mediaItemMapper,
    )
}
