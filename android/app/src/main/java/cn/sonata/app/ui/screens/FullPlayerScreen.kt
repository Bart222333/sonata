package cn.sonata.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.ui.components.AddToPlaylistDialog
import cn.sonata.app.ui.components.CoverArt
import cn.sonata.app.ui.player.PlayerCoordinator
import cn.sonata.app.ui.player.LyricsState
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(onDismiss: () -> Unit) {
    val state by PlayerCoordinator.state.collectAsState()
    val lyrics by PlayerCoordinator.lyrics.collectAsState()
    val song = state.queue.getOrNull(state.currentIndex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        if (song == null) {
            Box(Modifier.fillMaxWidth().height(400.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@ModalBottomSheet
        }

        var showLyrics by remember { mutableStateOf(false) }
        var showQueue by remember { mutableStateOf(false) }
        var showAddPlaylist by remember { mutableStateOf(false) }

        Box(Modifier.fillMaxWidth()) {
        // 沉浸式模糊封面背景 + 暗色渐变遮罩（Android 12+ 生效模糊，低版本退化为淡封面）
        CoverArt(
            coverArtId = song.coverArtId,
            contentDescription = null,
            modifier = Modifier
                .matchParentSize()
                .blur(56.dp)
                .alpha(0.55f)
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                    )
                )
            )
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp, top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Drag handle area
            Box(Modifier.width(36.dp).height(4.dp).clip(MaterialTheme.shapes.extraSmall)
                .background(MaterialTheme.colorScheme.outline))

            Spacer(Modifier.height(20.dp))

            // Cover or lyrics
            Box(Modifier.fillMaxWidth().weight(1f, fill = false), contentAlignment = Alignment.Center) {
                if (showLyrics) {
                    when {
                        lyrics.loading -> Box(
                            Modifier.fillMaxWidth().aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator() }
                        lyrics.lines.isNotEmpty() || lyrics.plainText != null ->
                            LyricsView(
                                lyrics, currentMs = state.positionMs,
                                onSeek = { PlayerCoordinator.seekTo(it.toLong()) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        else -> Box(
                            Modifier.fillMaxWidth().aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("暂无歌词", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    CoverArt(
                        coverArtId = song.coverArtId,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(1f)
                            .clip(MaterialTheme.shapes.large)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Title / artist
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(song.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(song.artist ?: song.albumArtist ?: "", fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    val badge = qualityBadge(song)
                    if (badge != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            badge, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(onClick = { PlayerCoordinator.toggleStarCurrent() }) {
                    Icon(
                        if (song.isStarred) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        if (song.isStarred) "取消收藏" else "收藏",
                        tint = if (song.isStarred) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(
                        if (showLyrics) Icons.Filled.Album else Icons.Filled.Description,
                        if (showLyrics) "查看封面" else "查看歌词"
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Seek bar
            Slider(
                value = state.positionMs.coerceIn(0, state.durationMs.coerceAtLeast(1)).toFloat(),
                onValueChange = { PlayerCoordinator.seekTo(it.toLong()) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmt(state.positionMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fmt(state.durationMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))

            // Controls
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { PlayerCoordinator.toggleShuffle() }) {
                    Icon(
                        Icons.Filled.Shuffle, "随机播放",
                        tint = if (state.shuffle) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { PlayerCoordinator.skipToPrevious() }) {
                    Icon(Icons.Filled.SkipPrevious, "上一曲", modifier = Modifier.size(36.dp))
                }
                FilledIconButton(
                    onClick = { PlayerCoordinator.togglePlayPause() },
                    modifier = Modifier.size(72.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (state.isPlaying) "暂停" else "播放",
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = { PlayerCoordinator.skipToNext() }) {
                    Icon(Icons.Filled.SkipNext, "下一曲", modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { PlayerCoordinator.cycleRepeat() }) {
                    val tint = if (state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF)
                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Icon(
                        when (state.repeatMode) {
                            androidx.media3.common.Player.REPEAT_MODE_ONE -> Icons.Filled.RepeatOne
                            else -> Icons.Filled.Repeat
                        },
                        "循环模式", tint = tint
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showAddPlaylist = true }) {
                    Icon(Icons.Filled.PlaylistAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("添加到歌单", fontSize = 13.sp)
                }
                TextButton(onClick = { showQueue = true }) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistPlay, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("播放队列 (${state.queue.size})", fontSize = 13.sp)
                }
            }
        }

        if (showAddPlaylist) {
            AddToPlaylistDialog(song = song, onDismiss = { showAddPlaylist = false })
        }

        if (showQueue) {
            AlertDialog(
                onDismissRequest = { showQueue = false },
                title = { Text("当前播放队列 (${state.queue.size})") },
                text = {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        itemsIndexed(state.queue) { idx, qSong ->
                            val current = idx == state.currentIndex
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        PlayerCoordinator.playAt(idx)
                                        showQueue = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (current) "▶" else "${idx + 1}",
                                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(28.dp),
                                    fontSize = 13.sp
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        qSong.title,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        qSong.artist ?: "",
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showQueue = false }) { Text("关闭") }
                }
            )
        }
        }
    }
}

@Composable
private fun qualityBadge(song: cn.sonata.app.data.subsonic.Song): String? {
    val parts = mutableListOf<String>()
    song.suffix?.takeIf { it.isNotBlank() }?.let { parts += it.uppercase() }
    if (song.bitDepth != null && song.bitDepth > 0 && song.samplingRate != null && song.samplingRate > 0) {
        parts += "${song.bitDepth}bit/${song.samplingRate / 1000.0}kHz"
    } else if (song.bitRate != null && song.bitRate > 0) {
        parts += "${song.bitRate}kbps"
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun LyricsView(
    lyrics: LyricsState,
    currentMs: Long,
    onSeek: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (lyrics.loading) {
        CircularProgressIndicator()
        return
    }
    val lines = lyrics.lines
    if (lines.isEmpty()) {
        Text(
            lyrics.plainText ?: "暂无歌词",
            modifier = modifier.padding(16.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(lyrics.activeIndex) {
        if (lyrics.activeIndex >= 0) {
            listState.animateScrollToItem((lyrics.activeIndex - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.height(320.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 100.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val active = index == lyrics.activeIndex
            val alpha by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                label = "lyricColor"
            )
            Text(
                line.text.ifBlank { "…" },
                fontSize = if (active) 20.sp else 16.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = alpha,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { if (line.timeMs > 0 || lines.size > 1) onSeek(line.timeMs) }
                    .padding(vertical = 8.dp).padding(horizontal = 8.dp)
            )
        }
    }
}

private fun fmt(ms: Long): String {
    val total = ms / 1000
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}