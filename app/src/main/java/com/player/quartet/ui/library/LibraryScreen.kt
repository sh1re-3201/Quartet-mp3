package com.player.quartet.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.player.quartet.data.model.Song
import com.player.quartet.playback.PlayerState
import com.player.quartet.ui.components.MiniPlayer

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playerState: PlayerState,
    onRetry: () -> Unit,
    onSongClick: (Song) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onClearSearch: () -> Unit = {},
    onFolderSearchQueryChange: (String) -> Unit = {},
    onClearFolderSearch: () -> Unit = {},
    onOpenFolder: (String) -> Unit = {},
    onSelectTab: (LibraryTab) -> Unit = {},
    onOpenPlaylist: (Long) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onRenamePlaylist: (Long, String) -> Unit = { _, _ -> },
    onDeletePlaylist: (Long) -> Unit = {},
    onMiniPlayerClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var renameTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val renameTarget = renameTargetId?.let { id -> uiState.playlists.firstOrNull { it.id == id } }
    val deleteTarget = deleteTargetId?.let { id -> uiState.playlists.firstOrNull { it.id == id } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (playerState.currentSong != null) {
                MiniPlayer(playerState, onTogglePlayPause, onSkipNext, onMiniPlayerClick)
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LibraryHeader(uiState = uiState, onNewPlaylistClick = { showCreateDialog = true })
            SecondaryTabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Tab(uiState.selectedTab == LibraryTab.FOLDERS, { onSelectTab(LibraryTab.FOLDERS) }, text = { Text("Folders") })
                Tab(uiState.selectedTab == LibraryTab.SONGS, { onSelectTab(LibraryTab.SONGS) }, text = { Text("Songs") })
                Tab(uiState.selectedTab == LibraryTab.PLAYLISTS, { onSelectTab(LibraryTab.PLAYLISTS) }, text = { Text("Playlists") })
            }
            when (uiState.selectedTab) {
                LibraryTab.FOLDERS -> FoldersTabContent(
                    uiState = uiState,
                    onRetry = onRetry,
                    onOpenFolder = onOpenFolder,
                    onSearchQueryChange = onFolderSearchQueryChange,
                    onClearSearch = onClearFolderSearch,
                )
                LibraryTab.SONGS -> SongsTabBody(
                    uiState = uiState,
                    playerState = playerState,
                    onRetry = onRetry,
                    onSongClick = onSongClick,
                    onSearchQueryChange = onSearchQueryChange,
                    onClearSearch = onClearSearch,
                )
                LibraryTab.PLAYLISTS -> PlaylistsTabContent(
                    playlists = uiState.playlists,
                    onOpenPlaylist = onOpenPlaylist,
                    onCreateClick = { showCreateDialog = true },
                    onRenamePlaylist = { renameTargetId = it.id },
                    onDeletePlaylist = { deleteTargetId = it.id },
                    isLoading = uiState.isPlaylistsLoading,
                    errorMessage = uiState.playlistsErrorMessage,
                    onRetry = onRetry,
                )
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog("New Playlist", "Create", "", onCreatePlaylist) { showCreateDialog = false }
    }
    renameTarget?.let { target ->
        PlaylistNameDialog("Rename Playlist", "Save", target.name, { onRenamePlaylist(target.id, it) }) {
            renameTargetId = null
        }
    }
    deleteTarget?.let { target ->
        DeletePlaylistDialog(target.name, { onDeletePlaylist(target.id) }) { deleteTargetId = null }
    }
}

@Composable
private fun LibraryHeader(uiState: LibraryUiState, onNewPlaylistClick: () -> Unit) {
    val subtitle = when (uiState.selectedTab) {
        LibraryTab.FOLDERS -> when {
            uiState.isLoading || uiState.errorMessage != null -> null
            uiState.folderSearchQuery.isNotBlank() -> "${uiState.filteredFolders.size} of ${uiState.folders.size} folders"
            uiState.folders.size == 1 -> "1 folder"
            else -> "${uiState.folders.size} folders"
        }
        LibraryTab.SONGS -> when {
            uiState.isLoading || uiState.errorMessage != null -> null
            uiState.searchQuery.isNotBlank() -> "${uiState.filteredSongs.size} of ${uiState.songs.size} songs"
            uiState.songs.size == 1 -> "1 song"
            else -> "${uiState.songs.size} songs"
        }
        LibraryTab.PLAYLISTS -> if (uiState.playlists.size == 1) "1 playlist" else "${uiState.playlists.size} playlists"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text("Your Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (uiState.selectedTab == LibraryTab.PLAYLISTS) {
            IconButton(onClick = onNewPlaylistClick) {
                Icon(Icons.Rounded.Add, contentDescription = "New playlist", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
