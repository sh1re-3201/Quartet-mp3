package com.player.quartet

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.player.quartet.data.media.AlbumArtRequest
import com.player.quartet.data.media.LocalAlbumArtFetcher
import com.player.quartet.data.media.LocalAlbumArtKeyer

class App : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(LocalAlbumArtKeyer(), AlbumArtRequest::class)
                add(LocalAlbumArtFetcher.Factory(), AlbumArtRequest::class)
            }
            .build()
}
