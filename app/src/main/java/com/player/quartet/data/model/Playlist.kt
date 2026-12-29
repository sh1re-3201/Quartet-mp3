package com.player.quartet.data.model

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songCount: Int,
    val coverAlbumId: Long = 0L,
)

data class PlaylistDetail(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songs: List<Song>,
)
