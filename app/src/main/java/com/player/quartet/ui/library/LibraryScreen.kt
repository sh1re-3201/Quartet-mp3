package com.player.quartet.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.player.quartet.data.model.PlaylistSummary
import com.player.quartet.data.model.Song
import com.player.quartet.playback.PlayerState
import com.player.quartet.ui.components.EmptyState
import com.player.quartet.ui.components.ErrorState
import com.player.quartet.ui.components.LoadingState
import com.player.quartet.ui.components.MiniPlayer
import com.player.quartet.ui.components.SongRow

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
            LibraryHeader(
                uiState = uiState,
                onNewPlaylistClick = { showCreateDialog = true },
            )
            SecondaryTabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Tab(uiState.selectedTab == LibraryTab.SONGS, { onSelectTab(LibraryTab.SONGS) }, text = { Text("Songs") })
                Tab(uiState.selectedTab == LibraryTab.PLAYLISTS, { onSelectTab(LibraryTab.PLAYLISTS) }, text = { Text("Playlists") })
            }
            if (uiState.selectedTab == LibraryTab.SONGS) {
                SongsTabBody(uiState, playerState, onRetry, onSongClick, onSearchQueryChange, onClearSearch)
            } else {
                PlaylistsTabContent(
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

@Composable
private fun SongsTabBody(
    uiState: LibraryUiState,
    playerState: PlayerState,
    onRetry: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
) {
    val hasSongs = !uiState.isLoading && uiState.errorMessage == null && uiState.songs.isNotEmpty()
    if (hasSongs) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            placeholder = { Text("Search by title or artist") },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = onClearSearch) { Icon(Icons.Rounded.Close, "Clear search") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent,
            ),
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    when {
        uiState.isLoading -> LoadingState("Scanning your audio library...")
        uiState.errorMessage != null -> ErrorState(uiState.errorMessage, onRetry)
        uiState.songs.isEmpty() -> EmptyState("No songs found", "Add MP3, FLAC, M4A, WAV, or OGG files to your device to see them here.")
        uiState.filteredSongs.isEmpty() -> EmptyState("No matching songs", "Try searching for a different title or artist.", icon = Icons.Rounded.SearchOff)
        else -> LazyColumn(modifier = Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(items = uiState.filteredSongs, key = { it.id }) { song ->
                SongRow(song, { onSongClick(song) }, isCurrentSong = song.id == playerState.currentSong?.id, isPlaying = playerState.isPlaying)
            }
        }
    }
}
