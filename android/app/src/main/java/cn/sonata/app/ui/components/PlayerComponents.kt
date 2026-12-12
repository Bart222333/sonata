package cn.sonata.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
    rounded: Int = 0,
    blurRadius: Float = 0f,
    placeholderSeedText: String? = contentDescription,
    forcePlaceholder: Boolean = false
) {
    val context = LocalContext.current
    val client = ServerSession.client
    val url = androidx.compose.runtime.remember(coverArtId, client, forcePlaceholder) {
        if (forcePlaceholder) null else coverArtId?.takeIf { it.isNotBlank() }?.let { client?.coverArtUrl(it, 500) }
    }
    // 无艺人名（或无封面）时显示名称绑定的卡通角色；同一艺人的条目保持同一角色。
    val placeholderSeed = androidx.compose.runtime.remember(placeholderSeedText, contentDescription, coverArtId) {
        PlaceholderArt.seedOf(placeholderSeedText, contentDescription, coverArtId)
    }
    Box(
        modifier = modifier
            .then(if (blurRadius > 0f) Modifier.blur(blurRadius.dp) else Modifier)
            .clip(RoundedCornerShape(rounded.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            var loadFailed by androidx.compose.runtime.remember(url) { androidx.compose.runtime.mutableStateOf(false) }
            if (loadFailed) {
                PlaceholderArt.Draw(placeholderSeed)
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
            PlaceholderArt.Draw(placeholderSeed)
        }
    }
}

@Composable
fun MiniPlayer(onExpand: () -> Unit) {
    val state by PlayerCoordinator.state.collectAsState()
    val song = state.queue.getOrNull(state.currentIndex) ?: return

    val progress = if (state.durationMs > 0) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            Row(
                Modifier
                    .clickableExpanded(onExpand)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArt(
                    coverArtId = song.coverArtId,
                    contentDescription = song.title,
                    modifier = Modifier.size(44.dp),
                    rounded = 6,
                    placeholderSeedText = song.artist?.takeIf { it.isNotBlank() }
                        ?: song.albumArtist?.takeIf { it.isNotBlank() }
                        ?: song.album?.takeIf { it.isNotBlank() }
                        ?: song.title,
                    forcePlaceholder = song.artist.isNullOrBlank() && song.albumArtist.isNullOrBlank()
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
}

@Composable
fun AddToPlaylistDialog(
    song: cn.sonata.app.data.subsonic.Song,
    onDismiss: () -> Unit
) {
    val client = ServerSession.client
    val scope = rememberCoroutineScope()
    var playlists by remember { mutableStateOf<List<cn.sonata.app.data.subsonic.Playlist>?>(null) }
    var newName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(client) {
        playlists = runCatching { client?.getPlaylists() }.getOrDefault(emptyList())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加到歌单", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("新建歌单并加入") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        if (newName.isNotBlank() && !busy) {
                            IconButton(onClick = {
                                if (client == null) return@IconButton
                                busy = true
                                scope.launch {
                                    runCatching { client.createPlaylist(newName.trim(), listOf(song.id)) }
                                    busy = false
                                    onDismiss()
                                }
                            }) {
                                Icon(Icons.Filled.Add, "创建")
                            }
                        }
                    }
                )
                Spacer(Modifier.height(12.dp))
                when {
                    playlists == null -> Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp))
                    }
                    playlists!!.isEmpty() -> Text(
                        "暂无已有歌单，可在上方直接新建",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> playlists!!.take(8).forEach { pl ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !busy) {
                                    if (client == null) return@clickable
                                    busy = true
                                    scope.launch {
                                        runCatching { client.addSongToPlaylist(pl.id, song.id) }
                                        busy = false
                                        onDismiss()
                                    }
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pl.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            pl.songCount?.let {
                                Text("$it 首", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

private fun Modifier.clickableExpanded(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)