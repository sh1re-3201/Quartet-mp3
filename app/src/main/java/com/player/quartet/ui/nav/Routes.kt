package com.player.quartet.ui.nav

object Routes {
    const val LIBRARY = "library"
    const val NOW_PLAYING = "now_playing"
    const val ARG_PLAYLIST_ID = "playlistId"
    const val PLAYLIST_DETAIL = "playlist/{$ARG_PLAYLIST_ID}"
    const val ARG_FOLDER_KEY = "folderKey"
    const val FOLDER_DETAIL = "folder/{$ARG_FOLDER_KEY}"

    fun playlistDetail(playlistId: Long): String = "playlist/$playlistId"
    fun folderDetail(folderKey: String): String = "folder/$folderKey"
}
