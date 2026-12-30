package com.player.quartet.ui.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.player.quartet.data.model.Song
import com.player.quartet.playback.PlayerState
import com.player.quartet.ui.components.EmptyState
import com.player.quartet.ui.components.ErrorState
import com.player.quartet.ui.components.LoadingState
import com.player.quartet.ui.components.MiniPlayer
import com.player.quartet.ui.library.DeletePlaylistDialog
import com.player.quartet.ui.library.PlaylistNameDialog

@Composable
fun PlaylistScreen(
    uiState: PlaylistUiState,
    playerState: PlayerState,
    onNavigateBack: () -> Unit,
    onPlayPlaylist: () -> Unit,
    onShufflePlay: () -> Unit,
    onSongClick: (Song) -> Unit,
    onAddSongs: (List<Long>) -> Unit,
    onRemoveSong: (Long) -> Unit,
    onReorderSongs: (List<Long>) -> Unit,
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = onNavigateBack,
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val playlist = uiState.playlist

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
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = playlist?.name ?: "Playlist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (playlist != null) {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add songs", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist")
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist")
                    }
                }
            }

            if (playlist != null) {
                PlaylistActionHeader(
                    songCount = playlist.songs.size,
                    onShufflePlay = onShufflePlay,
                    onPlayPlaylist = onPlayPlaylist,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                uiState.isLoading -> LoadingState("Loading playlist...")
                uiState.errorMessage != null -> ErrorState(uiState.errorMessage, onRetry)
                playlist == null -> EmptyState("Playlist not found", "This playlist may have been deleted.")
                playlist.songs.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No songs in this playlist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Add songs from your library to build this playlist.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(onClick = { showAddDialog = true }) { Text("Add Songs", fontWeight = FontWeight.SemiBold) }
                }
                else -> ReorderableSongList(
                    songs = playlist.songs,
                    currentSongId = playerState.currentSong?.id,
                    onSongClick = onSongClick,
                    onRemoveSong = onRemoveSong,
                    onReorderCommitted = onReorderSongs,
                    isPlaying = playerState.isPlaying,
                )
            }
        }
    }

    if (showAddDialog && playlist != null) {
        AddSongsDialog(
            allSongs = uiState.allLibrarySongs,
            existingSongIds = playlist.songs.map { it.id }.toSet(),
            onAddSongs = onAddSongs,
            onDismiss = { showAddDialog = false },
        )
    }
    if (showRenameDialog && playlist != null) {
        PlaylistNameDialog("Rename Playlist", "Save", playlist.name, onRenamePlaylist) {
            showRenameDialog = false
        }
    }
    if (showDeleteDialog && playlist != null) {
        DeletePlaylistDialog(playlist.name, onDeletePlaylist) { showDeleteDialog = false }
    }
}

@Composable
private fun PlaylistActionHeader(
    songCount: Int,
    onShufflePlay: () -> Unit,
    onPlayPlaylist: () -> Unit,
) {
    val hasSongs = songCount > 0
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        Text(
            text = if (songCount == 1) "1 song" else "$songCount songs",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onShufflePlay,
                enabled = hasSongs,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Shuffle Play", fontWeight = FontWeight.SemiBold)
            }
            FilledTonalButton(onClick = onPlayPlaylist, enabled = hasSongs, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
