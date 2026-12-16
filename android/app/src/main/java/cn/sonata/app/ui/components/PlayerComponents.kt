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

    val qualityTag = remember(song.id) { formatAudioBadge(song) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    Modifier
                        .clickableExpanded(onExpand)
                        .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverArt(
                        coverArtId = song.coverArtId,
                        contentDescription = song.title,
                        modifier = Modifier.size(38.dp),
                        rounded = 10,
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
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val artistText = song.artist?.takeIf { it.isNotBlank() } ?: "未知歌手"
                            Text(
                                artistText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp, lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (qualityTag != null) {
                                Text(
                                    "· $qualityTag",
                                    maxLines = 1,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = { PlayerCoordinator.togglePlayPause() },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) "暂停" else "播放",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(2.dp))
                    IconButton(
                        onClick = { PlayerCoordinator.skipToNext() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Filled.SkipNext,
                            "下一曲",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** 格式化单曲极简音质徽章（如 24bit/96kHz、FLAC、320k） */
fun formatAudioBadge(song: cn.sonata.app.data.subsonic.Song): String? {
    val suffix = song.suffix?.uppercase()?.takeIf { it.isNotBlank() }
    val depth = song.bitDepth
    val rate = song.samplingRate
    if (depth != null && depth >= 24 && rate != null && rate > 0) {
        val khz = if (rate % 1000 == 0) "${rate / 1000}kHz" else "%.1fkHz".format(rate / 1000f)
        return "${depth}bit/$khz"
    }
    if (suffix in listOf("FLAC", "ALAC", "WAV", "AIFF", "DSF", "DFF", "APE")) {
        return suffix
    }
    val br = song.bitRate
    if (suffix != null && br != null && br > 0) return "$suffix ${br}k"
    return suffix ?: br?.let { "${it}k" }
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