package com.player.quartet.ui.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.player.quartet.data.model.Song
import com.player.quartet.playback.PlayerState
import com.player.quartet.ui.components.AlbumArt
import com.player.quartet.ui.components.EmptyState

@Composable
fun NowPlayingScreen(
    playerState: PlayerState,
    scrubPositionMs: Long?,
    onNavigateBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playerState.currentSong
    Scaffold(modifier = modifier.fillMaxSize(), containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            NowPlayingTopBar(onNavigateBack = onNavigateBack)
            if (song == null) {
                EmptyState("Nothing playing", "Choose a song from your library to start listening.")
            } else {
                NowPlayingBody(
                    song = song,
                    playerState = playerState,
                    positionMs = scrubPositionMs ?: playerState.positionMs,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipPrevious = onSkipPrevious,
                    onSkipNext = onSkipNext,
                    onSeekChange = onSeekChange,
                    onSeekFinished = onSeekFinished,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeatMode = onCycleRepeatMode,
                )
            }
        }
    }
}

@Composable
private fun NowPlayingBody(
    song: Song,
    playerState: PlayerState,
    positionMs: Long,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(
                    albumId = song.albumId,
                    contentDescription = song.album,
                    songUri = song.contentUri,
                    iconSize = 72.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier.fillMaxHeight().aspectRatio(1f),
                )
                Spacer(modifier = Modifier.width(24.dp))
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    TrackInfo(song.title, song.artist, song.album)
                    Spacer(modifier = Modifier.height(10.dp))
                    NowPlayingStatusSection(playerState.isBuffering, playerState.errorMessage, onTogglePlayPause)
                    Spacer(modifier = Modifier.height(10.dp))
                    SeekSection(positionMs, playerState.durationMs, onSeekChange, onSeekFinished)
                    Spacer(modifier = Modifier.height(10.dp))
                    TransportControls(
                        playerState.isPlaying, playerState.shuffle, playerState.repeatMode,
                        onTogglePlayPause, onSkipPrevious, onSkipNext, onToggleShuffle, onCycleRepeatMode,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                AlbumArt(
                    albumId = song.albumId,
                    contentDescription = song.album,
                    songUri = song.contentUri,
                    iconSize = 88.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = 320.dp).aspectRatio(1f),
                )
                Spacer(modifier = Modifier.height(24.dp))
                TrackInfo(song.title, song.artist, song.album)
                Spacer(modifier = Modifier.height(12.dp))
                NowPlayingStatusSection(playerState.isBuffering, playerState.errorMessage, onTogglePlayPause)
                Spacer(modifier = Modifier.height(12.dp))
                SeekSection(positionMs, playerState.durationMs, onSeekChange, onSeekFinished)
                Spacer(modifier = Modifier.height(16.dp))
                TransportControls(
                    playerState.isPlaying, playerState.shuffle, playerState.repeatMode,
                    onTogglePlayPause, onSkipPrevious, onSkipNext, onToggleShuffle, onCycleRepeatMode,
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun NowPlayingTopBar(onNavigateBack: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onNavigateBack) {
            Icon(Icons.Rounded.KeyboardArrowDown, "Back to library", tint = MaterialTheme.colorScheme.onBackground)
        }
        Text(
            text = "Now Playing",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun TrackInfo(title: String, artist: String, album: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.height(4.dp))
        Text(artist, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
