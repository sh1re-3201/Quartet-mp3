package com.player.quartet.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.player.quartet.data.media.AlbumArtRequest

@Composable
fun AlbumArt(
    albumId: Long,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    songUri: Uri? = null,
    iconSize: Dp = 24.dp,
    cornerRadius: Dp = 8.dp,
) {
    val request = remember(albumId, songUri) {
        if (albumId > 0L || songUri != null) AlbumArtRequest(albumId, songUri) else null
    }
    var isLoaded by remember(request) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (!isLoaded) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(iconSize),
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = if (isLoaded) contentDescription else null,
                contentScale = ContentScale.Crop,
                onLoading = { isLoaded = false },
                onSuccess = { isLoaded = true },
                onError = { isLoaded = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
