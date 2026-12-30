package com.player.quartet.data.repo

import com.player.quartet.data.model.PlaylistDetail
import com.player.quartet.data.model.PlaylistSummary
import com.player.quartet.data.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FakePlaylistRepository(
    private val librarySongs: MutableStateFlow<List<Song>> = MutableStateFlow(emptyList()),
    private val musicRepository: MusicRepository? = null,
) : PlaylistRepository {

    private data class StoredPlaylist(val id: Long, val name: String, val createdAt: Long, val songIds: List<Long>)

    private var nextId = 1L
    private val stored = MutableStateFlow<List<StoredPlaylist>>(emptyList())
    private fun songsFlow(): Flow<List<Song>> = musicRepository?.observeSongs() ?: librarySongs

    fun setLibrarySongs(songs: List<Song>) {
        librarySongs.value = songs
    }

    override fun observePlaylists(): Flow<List<PlaylistSummary>> = combine(stored, songsFlow()) { playlists, songs ->
        val byId = songs.associateBy { it.id }
        playlists.map { pl ->
            val resolved = pl.songIds.mapNotNull { byId[it] }
            PlaylistSummary(pl.id, pl.name, pl.createdAt, resolved.size, resolved.firstOrNull()?.albumId ?: 0L)
        }
    }

    override fun observePlaylistDetail(playlistId: Long): Flow<PlaylistDetail?> = combine(stored, songsFlow()) { playlists, songs ->
        val pl = playlists.firstOrNull { it.id == playlistId } ?: return@combine null
        val byId = songs.associateBy { it.id }
        PlaylistDetail(pl.id, pl.name, pl.createdAt, pl.songIds.mapNotNull { byId[it] })
    }

    override suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        val id = nextId++
        stored.value = listOf(StoredPlaylist(id, trimmed, id, emptyList())) + stored.value
        return id
    }

    override suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        stored.value = stored.value.map { if (it.id == playlistId) it.copy(name = trimmed) else it }
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        stored.value = stored.value.filterNot { it.id == playlistId }
    }

    override suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        stored.value = stored.value.map {
            if (it.id == playlistId) it.copy(songIds = (it.songIds + songIds).distinct()) else it
        }
    }

    override suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        stored.value = stored.value.map {
            if (it.id == playlistId) it.copy(songIds = it.songIds.filterNot { id -> id == songId }) else it
        }
    }

    override suspend fun reorderPlaylistSongs(playlistId: Long, orderedSongIds: List<Long>) {
        stored.value = stored.value.map { pl ->
            if (pl.id != playlistId) pl
            else {
                val existingSet = pl.songIds.toSet()
                val validRequested = orderedSongIds.distinct().filter { it in existingSet }
                val requestedSet = validRequested.toSet()
                val preserved = pl.songIds.filter { it !in requestedSet }
                pl.copy(songIds = validRequested + preserved)
            }
        }
    }

    fun getRawSongIds(playlistId: Long): Flow<List<Long>> =
        stored.map { list -> list.firstOrNull { it.id == playlistId }?.songIds.orEmpty() }
}
