package com.player.quartet.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.player.quartet.data.model.AudioFolderSummary
import com.player.quartet.ui.components.AlbumArt
import com.player.quartet.ui.components.EmptyState
import com.player.quartet.ui.components.ErrorState
import com.player.quartet.ui.components.LoadingState

@Composable
internal fun FoldersTabContent(
    uiState: LibraryUiState,
    onRetry: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasFolders = !uiState.isLoading && uiState.errorMessage == null && uiState.folders.isNotEmpty()
    if (hasFolders) {
        LibrarySearchField(
            query = uiState.folderSearchQuery,
            placeholder = "Search folders or songs",
            onQueryChange = onSearchQueryChange,
            onClear = onClearSearch,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    when {
        uiState.isLoading -> LoadingState("Scanning your audio library...", modifier = modifier)
        uiState.errorMessage != null -> ErrorState(uiState.errorMessage, onRetry, modifier = modifier)
        uiState.folders.isEmpty() -> EmptyState(
            title = "No folders found",
            subtitle = "Add MP3, FLAC, M4A, WAV, or OGG files to your device to see them organized by folder.",
            modifier = modifier,
            icon = Icons.Rounded.Folder,
        )
        uiState.filteredFolders.isEmpty() -> EmptyState(
            title = "No matching folders",
            subtitle = "Try searching for a different folder, song, or artist.",
            modifier = modifier,
            icon = Icons.Rounded.SearchOff,
        )
        else -> LazyColumn(
            modifier = modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(items = uiState.filteredFolders, key = { it.key }) { folder ->
                FolderSummaryRow(
                    folder = folder,
                    onClick = { onOpenFolder(folder.key) },
                )
            }
        }
    }
}

@Composable
private fun FolderSummaryRow(
    folder: AudioFolderSummary,
    onClick: () -> Unit,
) {
    val countLabel = if (folder.songCount == 1) "1 song" else "${folder.songCount} songs"
    val subtitle = if (folder.parentPath.isNotBlank()) {
        "${folder.parentPath} \u2022 $countLabel"
    } else {
        countLabel
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            albumId = folder.coverAlbumId,
            contentDescription = null,
            songUri = folder.coverSongUri,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
