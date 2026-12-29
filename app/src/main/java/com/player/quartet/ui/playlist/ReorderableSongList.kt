package com.player.quartet.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.player.quartet.data.model.Song
import com.player.quartet.ui.components.AlbumArt
import com.player.quartet.ui.components.formatDuration

@Composable
internal fun ReorderableSongList(
    songs: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    onRemoveSong: (Long) -> Unit,
    onReorderCommitted: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var displaySongs by remember(songs) { mutableStateOf(songs) }
    var draggedSongId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        items(items = displaySongs, key = { it.id }) { song ->
            val isDragging = draggedSongId == song.id
            val isCurrent = song.id == currentSongId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        shadowElevation = if (isDragging) 8f else 0f
                    }
                    .background(
                        if (isDragging) MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.background,
                    )
                    .clickable { onSongClick(song) }
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(
                    albumId = song.albumId,
                    contentDescription = null,
                    modifier = Modifier.size(46.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onBackground
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${song.artist} \u2022 ${formatDuration(song.durationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { onRemoveSong(song.id) }) {
                    Icon(
                        imageVector = Icons.Rounded.RemoveCircleOutline,
                        contentDescription = "Remove from playlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Key gesture detector strictly on song.id so swaps never cancel active drags.
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .pointerInput(song.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggedSongId = song.id
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    val fromIndex = displaySongs.indexOfFirst { it.id == song.id }
                                    if (fromIndex < 0) return@detectDragGestures
                                    val visible = listState.layoutInfo.visibleItemsInfo
                                    val fromItem = visible.firstOrNull { it.key == song.id }
                                        ?: return@detectDragGestures
                                    val draggedCenter = fromItem.offset + dragOffsetY + fromItem.size / 2f
                                    val target = visible.firstOrNull { candidate ->
                                        candidate.key != song.id &&
                                            candidate.index in displaySongs.indices &&
                                            draggedCenter in candidate.offset.toFloat()..(candidate.offset + candidate.size).toFloat()
                                    } ?: return@detectDragGestures
                                    val mutable = displaySongs.toMutableList()
                                    val moved = mutable.removeAt(fromIndex)
                                    mutable.add(target.index, moved)
                                    displaySongs = mutable
                                    dragOffsetY += (fromItem.offset - target.offset)
                                },
                                onDragEnd = {
                                    val orderedIds = displaySongs.map { it.id }
                                    draggedSongId = null
                                    dragOffsetY = 0f
                                    if (orderedIds != songs.map { it.id }) onReorderCommitted(orderedIds)
                                },
                                onDragCancel = {
                                    draggedSongId = null
                                    dragOffsetY = 0f
                                    displaySongs = songs
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Drag to reorder",
                        tint = if (isDragging) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}
