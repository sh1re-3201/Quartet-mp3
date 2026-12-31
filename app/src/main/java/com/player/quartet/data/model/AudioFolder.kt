package com.player.quartet.data.model

import android.net.Uri
import java.util.Base64
import java.util.Locale

private const val ROOT_FOLDER_NAME = "Internal Storage"

private val STORAGE_PREFIXES = listOf(
    "/storage/emulated/0/",
    "/storage/emulated/0",
    "/storage/self/primary/",
    "/storage/self/primary",
    "/sdcard/",
    "/sdcard",
    "/storage/",
)

data class AudioFolderSummary(
    val key: String,
    val name: String,
    val displayPath: String,
    val parentPath: String,
    val songCount: Int,
    val coverAlbumId: Long,
    val coverSongUri: Uri?,
)

data class AudioFolderDetail(
    val key: String,
    val name: String,
    val displayPath: String,
    val songs: List<Song>,
)

fun encodeFolderKey(folderPath: String): String {
    val canonical = folderPath.trim().lowercase(Locale.ROOT)
    return Base64.getUrlEncoder().withoutPadding()
        .encodeToString(canonical.toByteArray(Charsets.UTF_8))
}

fun decodeFolderKey(encodedKey: String): String? =
    runCatching {
        String(Base64.getUrlDecoder().decode(encodedKey), Charsets.UTF_8)
    }.getOrNull()

fun resolveFolderInfo(
    relativePath: String?,
    bucketDisplayName: String?,
    filePath: String?,
): Pair<String, String> {
    val cleanedRelative = relativePath
        ?.replace('\\', '/')
        ?.trim()
        ?.trim('/')
    if (!cleanedRelative.isNullOrEmpty()) {
        return cleanedRelative.substringAfterLast('/') to cleanedRelative
    }

    if (!filePath.isNullOrBlank()) {
        val normalized = filePath.replace('\\', '/').trim()
        val parent = normalized.substringBeforeLast('/', "").trimEnd('/')
        val stripped = stripStoragePrefix(parent).trim('/')
        if (stripped.isNotEmpty()) {
            return stripped.substringAfterLast('/') to stripped
        }
    }

    val bucket = bucketDisplayName?.trim()
    if (!bucket.isNullOrEmpty() && bucket != "0") {
        return bucket to bucket
    }

    return ROOT_FOLDER_NAME to ROOT_FOLDER_NAME
}

fun groupSongsByFolder(songs: List<Song>): List<AudioFolderSummary> =
    songs.groupBy { encodeFolderKey(it.folderPath) }
        .map { (key, group) ->
            val first = group.first()
            val displayPath = first.folderPath
            val parentPath = displayPath.substringBeforeLast('/', "")
            AudioFolderSummary(
                key = key,
                name = first.folderName,
                displayPath = displayPath,
                parentPath = parentPath,
                songCount = group.size,
                coverAlbumId = first.albumId,
                coverSongUri = first.contentUri,
            )
        }
        .sortedWith(
            compareBy(
                { it.name.lowercase(Locale.ROOT) },
                { it.displayPath.lowercase(Locale.ROOT) },
            ),
        )

fun filterFolders(
    folders: List<AudioFolderSummary>,
    songs: List<Song>,
    query: String,
): List<AudioFolderSummary> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return folders
    val songMatchingKeys = songs.asSequence()
        .filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.artist.contains(trimmed, ignoreCase = true)
        }
        .map { encodeFolderKey(it.folderPath) }
        .toSet()
    return folders.filter { folder ->
        folder.name.contains(trimmed, ignoreCase = true) ||
            folder.displayPath.contains(trimmed, ignoreCase = true) ||
            folder.key in songMatchingKeys
    }
}

fun buildFolderDetail(folderKey: String, songs: List<Song>): AudioFolderDetail? {
    val folderSongs = songs.filter { encodeFolderKey(it.folderPath) == folderKey }
    if (folderSongs.isEmpty()) return null
    val first = folderSongs.first()
    return AudioFolderDetail(
        key = folderKey,
        name = first.folderName,
        displayPath = first.folderPath,
        songs = folderSongs,
    )
}

private fun stripStoragePrefix(path: String): String {
    val lower = path.lowercase(Locale.ROOT)
    val match = STORAGE_PREFIXES.firstOrNull { lower.startsWith(it) } ?: return path
    return path.substring(match.length)
}
