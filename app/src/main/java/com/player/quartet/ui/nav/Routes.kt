package com.player.quartet.ui.nav

object Routes {
    const val LIBRARY = "library"
    const val NOW_PLAYING = "now_playing"
    const val ARG_PLAYLIST_ID = "playlistId"
    const val PLAYLIST_DETAIL = "playlist/{$ARG_PLAYLIST_ID}"

    fun playlistDetail(playlistId: Long): String = "playlist/$playlistId"
}
