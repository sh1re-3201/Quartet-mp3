package com.player.quartet

import android.content.Context
import com.player.quartet.data.media.MediaStoreDataSource
import com.player.quartet.data.repo.DefaultMusicRepository
import com.player.quartet.data.repo.MusicRepository

class AppContainer(context: Context) {
    private val mediaStoreDataSource = MediaStoreDataSource(
        contentResolver = context.applicationContext.contentResolver,
    )

    val musicRepository: MusicRepository = DefaultMusicRepository(
        mediaSource = mediaStoreDataSource,
    )
}
