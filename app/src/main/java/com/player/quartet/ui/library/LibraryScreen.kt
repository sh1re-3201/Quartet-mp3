package com.player.quartet.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    onMiniPlayerClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (playerState.currentSong != null) {
                MiniPlayer(
                    playerState = playerState,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onClick = onMiniPlayerClick,
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LibraryHeader(
                songCount = uiState.songs.size,
                showCount = !uiState.isLoading && uiState.errorMessage == null,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                uiState.isLoading -> LoadingState(message = "Scanning your audio library...")
                uiState.errorMessage != null -> ErrorState(
                    message = uiState.errorMessage,
                    onRetry = onRetry,
                )
                uiState.songs.isEmpty() -> EmptyState(
                    title = "No songs found",
                    subtitle = "Add MP3, FLAC, M4A, WAV, or OGG files to your device to see them here.",
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(
                        items = uiState.songs,
                        key = { song -> song.id },
                    ) { song ->
                        SongRow(
                            song = song,
                            isCurrentSong = song.id == playerState.currentSong?.id,
                            isPlaying = playerState.isPlaying,
                            onClick = { onSongClick(song) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    songCount: Int,
    showCount: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Text(
            text = "Your Library",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (showCount) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (songCount == 1) "1 song" else "$songCount songs",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
