package com.player.quartet.ui.folder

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SearchOff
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
import com.player.quartet.ui.components.SongRow
import com.player.quartet.ui.library.LibrarySearchField

@Composable
fun FolderScreen(
    uiState: FolderUiState,
    playerState: PlayerState,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayFolder: () -> Unit,
    onShufflePlay: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folder = uiState.folder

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
                    text = folder?.name ?: "Folder",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            if (folder != null) {
                FolderActionHeader(
                    folderName = folder.name,
                    displayPath = folder.displayPath,
                    songCount = folder.songs.size,
                    searchQuery = uiState.searchQuery,
                    filteredCount = uiState.filteredSongs.size,
                    onShufflePlay = onShufflePlay,
                    onPlayFolder = onPlayFolder,
                )
                if (folder.songs.isNotEmpty()) {
                    LibrarySearchField(
                        query = uiState.searchQuery,
                        placeholder = "Search in folder",
                        onQueryChange = onSearchQueryChange,
                        onClear = onClearSearch,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                uiState.isLoading -> LoadingState("Loading folder...")
                uiState.errorMessage != null -> ErrorState(uiState.errorMessage, onRetry)
                folder == null -> EmptyState(
                    title = "Folder not found",
                    subtitle = "No audio files remain in this folder.",
                    icon = Icons.Rounded.Folder,
                )
                uiState.filteredSongs.isEmpty() -> EmptyState(
                    title = "No matching songs",
                    subtitle = "Try a different title or artist.",
                    icon = Icons.Rounded.SearchOff,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().imePadding(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(items = uiState.filteredSongs, key = { it.id }) { song ->
                        SongRow(
                            song = song,
                            onClick = { onSongClick(song) },
                            isCurrentSong = song.id == playerState.currentSong?.id,
                            isPlaying = playerState.isPlaying,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderActionHeader(
    folderName: String,
    displayPath: String,
    songCount: Int,
    searchQuery: String,
    filteredCount: Int,
    onShufflePlay: () -> Unit,
    onPlayFolder: () -> Unit,
) {
    val hasSongs = songCount > 0
    val countLabel = when {
        searchQuery.isNotBlank() -> "$filteredCount of $songCount songs"
        songCount == 1 -> "1 song"
        else -> "$songCount songs"
    }
    val subtitle = if (displayPath.isNotBlank() && displayPath != folderName) {
        "$displayPath \u2022 $countLabel"
    } else {
        countLabel
    }
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
            FilledTonalButton(onClick = onPlayFolder, enabled = hasSongs, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
