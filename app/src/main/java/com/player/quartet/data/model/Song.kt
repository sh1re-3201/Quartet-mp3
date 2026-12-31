package com.player.quartet.data.model

import android.net.Uri

const val DEFAULT_FOLDER_NAME = "Music"

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val folderName: String = DEFAULT_FOLDER_NAME,
    val folderPath: String = DEFAULT_FOLDER_NAME,
)
