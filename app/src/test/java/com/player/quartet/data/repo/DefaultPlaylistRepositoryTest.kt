package com.player.quartet.data.repo

import android.net.TestUri
import com.player.quartet.data.db.PlaylistDao
import com.player.quartet.data.db.PlaylistEntity
import com.player.quartet.data.db.PlaylistSongEntity
import com.player.quartet.data.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlaylistRepositoryTest {

    @Test
    fun createRenameAndDeletePlaylist_updatesSummaries() = runTest {
        val dao = FakePlaylistDao()
        val musicRepo = InMemoryMusicRepository(emptyList())
        val repo = DefaultPlaylistRepository(dao, musicRepo, clock = { 1_000L })

        val id = repo.createPlaylist("  Road Trip  ")
        assertTrue(id > 0L)
        assertEquals(listOf("Road Trip"), repo.observePlaylists().first().map { it.name })

        repo.renamePlaylist(id, "Late Night")
        assertEquals(listOf("Late Night"), repo.observePlaylists().first().map { it.name })

        assertEquals(-1L, repo.createPlaylist("   "))
        assertEquals(1, repo.observePlaylists().first().size)

        repo.deletePlaylist(id)
        assertTrue(repo.observePlaylists().first().isEmpty())
        assertNull(repo.observePlaylistDetail(id).first())
    }

    @Test
    fun addSongsToPlaylist_preventsDuplicateSongsInPlaylist() = runTest {
        val dao = FakePlaylistDao()
        val s1 = sampleSong(1L, "Alpha")
        val s2 = sampleSong(2L, "Beta")
        val s3 = sampleSong(3L, "Gamma")
        val repo = DefaultPlaylistRepository(dao, InMemoryMusicRepository(listOf(s1, s2, s3)))

        val id = repo.createPlaylist("Favorites")
        repo.addSongsToPlaylist(id, listOf(1L, 2L, 1L))
        repo.addSongsToPlaylist(id, listOf(2L, 3L))

        val detail = repo.observePlaylistDetail(id).first()
        assertEquals(listOf(s1, s2, s3), detail?.songs)
    }

    @Test
    fun missingMediaStoreSongIds_areSkippedGracefullyWithoutCrashing() = runTest {
        val dao = FakePlaylistDao()
        val s1 = sampleSong(1L, "Alpha")
        val s2 = sampleSong(2L, "Beta")
        val musicRepo = InMemoryMusicRepository(listOf(s1, s2))
        val repo = DefaultPlaylistRepository(dao, musicRepo)

        val id = repo.createPlaylist("Mixed")
        repo.addSongsToPlaylist(id, listOf(1L, 999L, 2L))

        val summary = repo.observePlaylists().first().single()
        assertEquals(2, summary.songCount)
        assertEquals(1L, summary.coverAlbumId)
        assertEquals(listOf(s1, s2), repo.observePlaylistDetail(id).first()?.songs)
    }

    @Test
    fun reorderAndRemoveSongs_persistUpdatedOrder() = runTest {
        val dao = FakePlaylistDao()
        val s1 = sampleSong(1L, "One")
        val s2 = sampleSong(2L, "Two")
        val s3 = sampleSong(3L, "Three")
        val repo = DefaultPlaylistRepository(dao, InMemoryMusicRepository(listOf(s1, s2, s3)))

        val id = repo.createPlaylist("Order Test")
        repo.addSongsToPlaylist(id, listOf(1L, 2L, 3L))

        repo.reorderPlaylistSongs(id, listOf(3L, 1L, 2L, 1L))
        assertEquals(listOf(s3, s1, s2), repo.observePlaylistDetail(id).first()?.songs)

        repo.removeSongFromPlaylist(id, 1L)
        assertEquals(listOf(s3, s2), repo.observePlaylistDetail(id).first()?.songs)
    }

    @Test
    fun reorderPlaylistSongs_preservesMissingMediaStoreIds() = runTest {
        val dao = FakePlaylistDao()
        val s1 = sampleSong(1L, "One")
        val s2 = sampleSong(2L, "Two")
        val sMissing = sampleSong(999L, "Unmounted")
        val musicRepo = InMemoryMusicRepository(listOf(s1, s2))
        val repo = DefaultPlaylistRepository(dao, musicRepo)

        val id = repo.createPlaylist("SD Card Mix")
        repo.addSongsToPlaylist(id, listOf(1L, 999L, 2L))
        repo.reorderPlaylistSongs(id, listOf(2L, 1L))

        assertEquals(listOf(2L, 1L, 999L), dao.getSongIdsForPlaylist(id))
        musicRepo.emit(listOf(s1, s2, sMissing))
        assertEquals(listOf(s2, s1, sMissing), repo.observePlaylistDetail(id).first()?.songs)
    }

    @Test
    fun addAndReorderOnDeletedPlaylist_noOpWithoutConstraintCrash() = runTest {
        val dao = FakePlaylistDao()
        val repo = DefaultPlaylistRepository(dao, InMemoryMusicRepository(listOf(sampleSong(1L, "One"))))

        val id = repo.createPlaylist("Temp")
        repo.deletePlaylist(id)

        repo.addSongsToPlaylist(id, listOf(1L))
        repo.reorderPlaylistSongs(id, listOf(1L))
        assertTrue(dao.getSongIdsForPlaylist(id).isEmpty())
    }

    private class InMemoryMusicRepository(songs: List<Song>) : MusicRepository {
        private val flow = MutableStateFlow(songs)
        fun emit(songs: List<Song>) { flow.value = songs }
        override fun observeSongs(): Flow<List<Song>> = flow
        override suspend fun getSongs(): List<Song> = flow.value
    }

    private class FakePlaylistDao : PlaylistDao {
        private var nextId = 1L
        private val playlists = MutableStateFlow<List<PlaylistEntity>>(emptyList())
        private val entries = MutableStateFlow<List<PlaylistSongEntity>>(emptyList())

        override fun observePlaylists(): Flow<List<PlaylistEntity>> =
            playlists.map {
                it.sortedWith(compareByDescending<PlaylistEntity> { entity -> entity.createdAt }.thenByDescending { entity -> entity.id })
            }

        override suspend fun playlistExists(playlistId: Long): Boolean =
            playlists.value.any { it.id == playlistId }

        override fun observePlaylistById(playlistId: Long): Flow<PlaylistEntity?> =
            playlists.map { list -> list.firstOrNull { it.id == playlistId } }

        override fun observeAllPlaylistSongs(): Flow<List<PlaylistSongEntity>> =
            entries.map { list -> list.sortedWith(compareBy({ it.playlistId }, { it.position })) }

        override fun observePlaylistSongs(playlistId: Long): Flow<List<PlaylistSongEntity>> =
            entries.map { list -> list.filter { it.playlistId == playlistId }.sortedBy { it.position } }

        override suspend fun getSongIdsForPlaylist(playlistId: Long): List<Long> =
            entries.value.filter { it.playlistId == playlistId }.sortedBy { it.position }.map { it.songId }

        override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
            val id = nextId++
            playlists.value = playlists.value + playlist.copy(id = id)
            return id
        }

        override suspend fun renamePlaylist(playlistId: Long, name: String) {
            playlists.value = playlists.value.map { if (it.id == playlistId) it.copy(name = name) else it }
        }

        override suspend fun deletePlaylist(playlistId: Long) {
            playlists.value = playlists.value.filterNot { it.id == playlistId }
            entries.value = entries.value.filterNot { it.playlistId == playlistId }
        }

        override suspend fun deleteSongsForPlaylist(playlistId: Long) {
            entries.value = entries.value.filterNot { it.playlistId == playlistId }
        }

        override suspend fun insertPlaylistSongs(items: List<PlaylistSongEntity>) {
            val updated = entries.value.toMutableList()
            for (item in items) {
                check(playlists.value.any { it.id == item.playlistId }) {
                    "FOREIGN KEY constraint failed for playlistId=${item.playlistId}"
                }
                check(updated.none { it.playlistId == item.playlistId && it.position == item.position }) {
                    "PRIMARY KEY constraint failed for (${item.playlistId}, ${item.position})"
                }
                check(updated.none { it.playlistId == item.playlistId && it.songId == item.songId }) {
                    "UNIQUE constraint failed for (${item.playlistId}, ${item.songId})"
                }
                updated.add(item)
            }
            entries.value = updated
        }
    }

    private fun sampleSong(id: Long, title: String) = Song(
        id = id,
        title = title,
        artist = "Artist $id",
        album = "Album $id",
        albumId = id,
        durationMs = 180_000L,
        contentUri = TestUri("content://media/external/audio/media/$id"),
    )
}
