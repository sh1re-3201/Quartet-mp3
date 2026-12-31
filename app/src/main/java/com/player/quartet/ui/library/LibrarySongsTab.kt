package com.player.quartet.ui.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.player.quartet.data.model.Song
import com.player.quartet.playback.PlayerState
import com.player.quartet.ui.components.EmptyState
import com.player.quartet.ui.components.ErrorState
import com.player.quartet.ui.components.LoadingState
import com.player.quartet.ui.components.SongRow

@Composable
internal fun LibrarySearchField(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, "Clear search") }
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

@Composable
internal fun SongsTabBody(
    uiState: LibraryUiState,
    playerState: PlayerState,
    onRetry: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
) {
    val hasSongs = !uiState.isLoading && uiState.errorMessage == null && uiState.songs.isNotEmpty()
    if (hasSongs) {
        LibrarySearchField(
            query = uiState.searchQuery,
            placeholder = "Search by title or artist",
            onQueryChange = onSearchQueryChange,
            onClear = onClearSearch,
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
