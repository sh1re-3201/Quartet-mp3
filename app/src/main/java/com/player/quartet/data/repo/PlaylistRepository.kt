package com.player.quartet.data.repo

import com.player.quartet.data.db.PlaylistDao
import com.player.quartet.data.db.PlaylistEntity
import com.player.quartet.data.model.PlaylistDetail
import com.player.quartet.data.model.PlaylistSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

interface PlaylistRepository {
    fun observePlaylists(): Flow<List<PlaylistSummary>>
    fun observePlaylistDetail(playlistId: Long): Flow<PlaylistDetail?>
    suspend fun createPlaylist(name: String): Long
    suspend fun renamePlaylist(playlistId: Long, newName: String)
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>)
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)
    suspend fun reorderPlaylistSongs(playlistId: Long, orderedSongIds: List<Long>)
}

class DefaultPlaylistRepository(
    private val playlistDao: PlaylistDao,
    private val musicRepository: MusicRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : PlaylistRepository {

    override fun observePlaylists(): Flow<List<PlaylistSummary>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistSongs(),
        musicRepository.observeSongs(),
    ) { playlists, playlistSongs, songs ->
        val songsById = songs.associateBy { it.id }
        val songIdsByPlaylist = playlistSongs.groupBy(
            keySelector = { it.playlistId },
            valueTransform = { it.songId },
        )
        playlists.map { entity ->
            val resolved = songIdsByPlaylist[entity.id]
                .orEmpty()
                .mapNotNull { songsById[it] }
            PlaylistSummary(
                id = entity.id,
                name = entity.name,
                createdAt = entity.createdAt,
                songCount = resolved.size,
                coverAlbumId = resolved.firstOrNull()?.albumId ?: 0L,
            )
        }
    }

    override fun observePlaylistDetail(playlistId: Long): Flow<PlaylistDetail?> = combine(
        playlistDao.observePlaylistById(playlistId),
        playlistDao.observePlaylistSongs(playlistId),
        musicRepository.observeSongs(),
    ) { entity, rows, songs ->
        if (entity == null) return@combine null
        val songsById = songs.associateBy { it.id }
        val resolvedSongs = rows.mapNotNull { songsById[it.songId] }
        PlaylistDetail(
            id = entity.id,
            name = entity.name,
            createdAt = entity.createdAt,
            songs = resolvedSongs,
        )
    }

    override suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return playlistDao.insertPlaylist(
            PlaylistEntity(name = trimmed, createdAt = clock()),
        )
    }

    override suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        playlistDao.renamePlaylist(playlistId, trimmed)
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    override suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        playlistDao.addSongsToPlaylist(playlistId, songIds.distinct())
    }

    override suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSongFromPlaylist(playlistId, songId)
    }

    override suspend fun reorderPlaylistSongs(playlistId: Long, orderedSongIds: List<Long>) {
        playlistDao.replacePlaylistSongs(playlistId, orderedSongIds.distinct())
    }
}
