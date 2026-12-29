package com.player.quartet.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    fun observePlaylistById(playlistId: Long): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlist_songs ORDER BY playlistId ASC, position ASC")
    fun observeAllPlaylistSongs(): Flow<List<PlaylistSongEntity>>

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observePlaylistSongs(playlistId: Long): Flow<List<PlaylistSongEntity>>

    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getSongIdsForPlaylist(playlistId: Long): List<Long>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun deleteSongsForPlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlaylistSongs(items: List<PlaylistSongEntity>)

    @Transaction
    suspend fun replacePlaylistSongs(playlistId: Long, orderedSongIds: List<Long>) {
        val distinctIds = orderedSongIds.distinct()
        deleteSongsForPlaylist(playlistId)
        if (distinctIds.isNotEmpty()) {
            insertPlaylistSongs(
                distinctIds.mapIndexed { index, songId ->
                    PlaylistSongEntity(playlistId = playlistId, position = index, songId = songId)
                },
            )
        }
    }

    @Transaction
    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        val merged = (getSongIdsForPlaylist(playlistId) + songIds).distinct()
        replacePlaylistSongs(playlistId, merged)
    }

    @Transaction
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        val remaining = getSongIdsForPlaylist(playlistId).filter { it != songId }
        replacePlaylistSongs(playlistId, remaining)
    }
}
