package com.player.quartet.data.model

import android.net.TestUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFolderTest {

    @Test
    fun resolveFolderInfo_api29RelativePath_normalizesSlashesAndTopLevel() {
        assertEquals(
            "Attack on Titan" to "Music/OST/Attack on Titan",
            resolveFolderInfo("Music/OST/Attack on Titan/", "Attack on Titan", null),
        )
        assertEquals(
            "Download" to "Download",
            resolveFolderInfo("Download\\", null, null),
        )
        assertEquals(
            "Podcasts" to "Podcasts",
            resolveFolderInfo("  ", "Podcasts", null),
        )
        assertEquals(
            "Internal Storage" to "Internal Storage",
            resolveFolderInfo("", "0", null),
        )
    }

    @Test
    fun resolveFolderInfo_legacyDataPath_stripsStoragePrefixAndHandlesSdCard() {
        assertEquals(
            "Queen" to "Music/Rock/Queen",
            resolveFolderInfo(null, null, "/storage/emulated/0/Music/Rock/Queen/track.mp3"),
        )
        assertEquals(
            "Jazz" to "1234-5678/Music/Jazz",
            resolveFolderInfo(null, null, "/storage/1234-5678/Music/Jazz/a.flac"),
        )
        assertEquals(
            "Internal Storage" to "Internal Storage",
            resolveFolderInfo(null, null, "/storage/emulated/0/song.mp3"),
        )
    }

    @Test
    fun encodeAndDecodeFolderKey_handlesSpacesSlashesUnicodeAndCaseInsensitivity() {
        val keyA = encodeFolderKey("Music/日本語 Folder/Disc 1")
        val keyB = encodeFolderKey("  music/日本語 folder/disc 1  ")
        assertEquals(keyA, keyB)
        assertEquals("music/日本語 folder/disc 1", decodeFolderKey(keyA))
        assertTrue(!keyA.contains('/'))
        assertTrue(!keyA.contains('='))
        assertNull(decodeFolderKey("%%%not-valid-base64%%%"))
    }

    @Test
    fun groupSongsByFolder_distinguishesSameLeafNameUnderDifferentParents() {
        val s1 = sampleSong(1L, "Track 1", "Artist A", "Disc 1", "Album A/Disc 1")
        val s2 = sampleSong(2L, "Track 2", "Artist A", "Disc 1", "album a/disc 1")
        val s3 = sampleSong(3L, "Track 3", "Artist B", "Disc 1", "Album B/Disc 1")
        val s4 = sampleSong(4L, "Intro", "Artist C", "Download", "Download")

        val folders = groupSongsByFolder(listOf(s4, s3, s1, s2))

        assertEquals(3, folders.size)
        assertEquals(listOf("Disc 1", "Disc 1", "Download"), folders.map { it.name })
        assertEquals("Album A", folders[0].parentPath)
        assertEquals("Album A/Disc 1", folders[0].displayPath)
        assertEquals(2, folders[0].songCount)
        assertEquals(1L, folders[0].coverAlbumId)
        assertEquals(s1.contentUri, folders[0].coverSongUri)
        assertEquals("Album B", folders[1].parentPath)
        assertEquals("Album B/Disc 1", folders[1].displayPath)
        assertEquals(1, folders[1].songCount)
        assertNotEquals(folders[0].key, folders[1].key)
        assertEquals("", folders[2].parentPath)
    }

    @Test
    fun filterFolders_matchesNamePathOrContainedSongTitleOrArtist() {
        val ostSong = sampleSong(1L, "Vogel im Kafig", "Sawano", "OST", "Music/OST")
        val rockSong = sampleSong(2L, "Bohemian", "Queen", "Rock", "Music/Rock")
        val songs = listOf(ostSong, rockSong)
        val folders = groupSongsByFolder(songs)

        assertEquals(folders, filterFolders(folders, songs, "   "))
        assertEquals(listOf("OST"), filterFolders(folders, songs, "ost").map { it.name })
        assertEquals(listOf("Rock"), filterFolders(folders, songs, "music/rock").map { it.name })
        assertEquals(listOf("OST"), filterFolders(folders, songs, "vogel").map { it.name })
        assertEquals(listOf("Rock"), filterFolders(folders, songs, "queen").map { it.name })
        assertTrue(filterFolders(folders, songs, "nonexistent").isEmpty())
    }

    private fun sampleSong(
        id: Long,
        title: String,
        artist: String,
        folderName: String,
        folderPath: String,
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = "Album $id",
        albumId = id,
        durationMs = 180_000L,
        contentUri = TestUri("content://media/external/audio/media/$id"),
        folderName = folderName,
        folderPath = folderPath,
    )
}
