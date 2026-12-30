package com.player.quartet.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.player.quartet.data.model.Song
import com.player.quartet.ui.components.AlbumArt
import com.player.quartet.ui.components.formatDuration
import kotlinx.coroutines.delay

@Composable
internal fun ReorderableSongList(
    songs: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    onRemoveSong: (Long) -> Unit,
    onReorderCommitted: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val edgePx = remember(density) { with(density) { 56.dp.toPx() } }
    val scrollStepPx = remember(density) { with(density) { 14.dp.toPx() } }

    var displaySongs by remember { mutableStateOf(songs) }
    val currentSongs by rememberUpdatedState(songs)
    val currentOnCommit by rememberUpdatedState(onReorderCommitted)
    var draggedSongId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragCenterY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(songs, draggedSongId) {
        if (draggedSongId == null) displaySongs = songs
    }

    LaunchedEffect(draggedSongId) {
        while (draggedSongId != null) {
            val info = listState.layoutInfo
            val delta = when {
                dragCenterY < info.viewportStartOffset + edgePx -> -scrollStepPx
                dragCenterY > info.viewportEndOffset - edgePx -> scrollStepPx
                else -> 0f
            }
            if (delta != 0f) listState.scrollBy(delta)
            delay(16L)
        }
    }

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
                    .background(if (isDragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background)
                    .clickable { onSongClick(song) }
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(song.albumId, null, Modifier.size(46.dp), songUri = song.contentUri)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${song.artist} \u2022 ${formatDuration(song.durationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isCurrent) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                        contentDescription = if (isPlaying) "Playing" else "Paused",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(onClick = { onRemoveSong(song.id) }) {
                    Icon(Icons.Rounded.RemoveCircleOutline, "Remove from playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .pointerInput(song.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggedSongId = song.id
                                    dragOffsetY = 0f
                                    val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == song.id }
                                    if (item != null) dragCenterY = item.offset + item.size / 2f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    val fromIndex = displaySongs.indexOfFirst { it.id == song.id }
                                    if (fromIndex < 0) return@detectDragGestures
                                    val visible = listState.layoutInfo.visibleItemsInfo
                                    val fromItem = visible.firstOrNull { it.key == song.id } ?: return@detectDragGestures
                                    dragCenterY = fromItem.offset + dragOffsetY + fromItem.size / 2f
                                    if (fromItem.index != fromIndex) return@detectDragGestures
                                    val target = visible.firstOrNull { c ->
                                        c.key != song.id && c.index in displaySongs.indices &&
                                            dragCenterY in c.offset.toFloat()..(c.offset + c.size).toFloat()
                                    } ?: return@detectDragGestures
                                    val anchorIndex = listState.firstVisibleItemIndex
                                    val anchorOffset = listState.firstVisibleItemScrollOffset
                                    val mutable = displaySongs.toMutableList()
                                    val moved = mutable.removeAt(fromIndex)
                                    mutable.add(target.index, moved)
                                    displaySongs = mutable
                                    if (fromIndex == 0 || target.index == 0) {
                                        listState.requestScrollToItem(anchorIndex, anchorOffset)
                                    }
                                    dragOffsetY += (fromItem.offset - target.offset)
                                },
                                onDragEnd = {
                                    val orderedIds = displaySongs.map { it.id }
                                    draggedSongId = null
                                    dragOffsetY = 0f
                                    if (orderedIds != currentSongs.map { it.id }) currentOnCommit(orderedIds)
                                },
                                onDragCancel = {
                                    draggedSongId = null
                                    dragOffsetY = 0f
                                    displaySongs = currentSongs
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = "Drag to reorder",
                        tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
