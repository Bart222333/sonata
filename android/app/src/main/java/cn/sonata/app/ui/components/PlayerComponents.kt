package cn.sonata.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import cn.sonata.app.data.ServerSession
import cn.sonata.app.ui.player.PlayerCoordinator

@Composable
fun CoverArt(
    coverArtId: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    rounded: Int = 0
) {
    val context = LocalContext.current
    val client = ServerSession.client
    val url = androidx.compose.runtime.remember(coverArtId, client) {
        coverArtId?.let { client?.coverArtUrl(it, 500) }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(rounded.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            var loadFailed by androidx.compose.runtime.remember(url) { androidx.compose.runtime.mutableStateOf(false) }
            if (loadFailed) {
                Icon(
                    Icons.Filled.LibraryMusic, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(url)
                        .memoryCacheKey("cover_$coverArtId")
                        .diskCacheKey("cover_$coverArtId")
                        .crossfade(true)
                        .listener(onError = { _, result ->
                            android.util.Log.e("SonataCover", "Load failed ($coverArtId): ${result.throwable}", result.throwable)
                            loadFailed = true
                        })
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Icon(
                Icons.Filled.LibraryMusic, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun MiniPlayer(onExpand: () -> Unit) {
    val state by PlayerCoordinator.state.collectAsState()
    val song = state.queue.getOrNull(state.currentIndex) ?: return

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier
                .clickableExpanded(onExpand)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(
                coverArtId = song.coverArtId,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                rounded = 6
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 14.sp, fontWeight = FontWeight.Medium
                )
                Text(
                    song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { PlayerCoordinator.togglePlayPause() }) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    modifier = Modifier.size(32.dp)
                )
            }
            IconButton(onClick = { PlayerCoordinator.skipToNext() }) {
                Icon(Icons.Filled.SkipNext, "下一曲")
            }
        }
    }
}

private fun Modifier.clickableExpanded(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)