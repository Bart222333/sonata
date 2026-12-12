package cn.sonata.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import cn.sonata.app.ui.components.AddToPlaylistDialog
import cn.sonata.app.ui.components.CoverArt
import cn.sonata.app.ui.player.LyricsState
import cn.sonata.app.ui.player.PlayerCoordinator

/**
 * Full-screen immersive now-playing screen (Musiver-style):
 * blurred cover backdrop, large art, thumb-friendly controls.
 *
 * Rendered as an overlay inside the app's root Box (not a Dialog) so pointer
 * input always lands on the right node.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(onDismiss: () -> Unit) {
    val state by PlayerCoordinator.state.collectAsState()
    val lyrics by PlayerCoordinator.lyrics.collectAsState()
    val song = state.queue.getOrNull(state.currentIndex)

    androidx.activity.compose.BackHandler(enabled = true) { onDismiss() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (song == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
        var showLyrics by remember { mutableStateOf(false) }
        var showQueue by remember { mutableStateOf(false) }
        var showAddPlaylist by remember { mutableStateOf(false) }

        val s = song
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (!showLyrics) Modifier.pointerInput(state.currentIndex) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { _, amount -> totalDrag += amount },
                            onDragEnd = {
                                when {
                                    totalDrag < -110f -> PlayerCoordinator.skipToNext()
                                    totalDrag > 110f -> PlayerCoordinator.skipToPrevious()
                                }
                            }
                        )
                    } else Modifier
                )
        ) {
            // Dimmed cover backdrop (single layer keeps hit-testing sane)
            CoverArt(
                coverArtId = s.coverArtId,
                contentDescription = s.title,
                modifier = Modifier.fillMaxSize().alpha(0.22f),
                blurRadius = 0f,
                placeholderSeedText = s.artist?.takeIf { it.isNotBlank() }
                    ?: s.albumArtist?.takeIf { it.isNotBlank() }
                    ?: s.album?.takeIf { it.isNotBlank() }
                    ?: s.title,
                forcePlaceholder = s.artist.isNullOrBlank() && s.albumArtist.isNullOrBlank()
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
            )

            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar: collapse + context (centered title, Musiver-style)
                Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.KeyboardArrowDown, "收起", modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { showQueue = true }) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistPlay, "播放队列")
                        }
                    }
                    Column(
                        Modifier.align(Alignment.Center).padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (showLyrics) "歌词" else "正在播放",
                            fontSize = 10.sp, letterSpacing = 1.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            song.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 200.dp)
                        )
                    }
                }

                // Art / lyrics area
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clipToBounds()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (showLyrics) {
                        when {
                            lyrics.loading -> CircularProgressIndicator()
                            lyrics.lines.isNotEmpty() || lyrics.plainText != null ->
                                LyricsView(
                                    lyrics, currentMs = state.positionMs,
                                    onSeek = { PlayerCoordinator.seekTo(it.toLong()) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            else -> Text(
                                "暂无歌词", color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        CoverArt(
                            coverArtId = song.coverArtId,
                            contentDescription = song.title,
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .aspectRatio(1f)
                                .clip(MaterialTheme.shapes.extraLarge),
                            placeholderSeedText = song.artist?.takeIf { it.isNotBlank() }
                                ?: song.albumArtist?.takeIf { it.isNotBlank() }
                                ?: song.album?.takeIf { it.isNotBlank() }
                                ?: song.title,
                            forcePlaceholder = song.artist.isNullOrBlank() && song.albumArtist.isNullOrBlank()
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Title row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            song.artist ?: song.albumArtist ?: "", fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        val badge = qualityBadge(song)
                        if (badge != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                badge, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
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
                    IconButton(onClick = { showAddPlaylist = true }) {
                        Icon(
                            Icons.Filled.PlaylistAdd, "添加到歌单",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showLyrics = !showLyrics }) {
                        Icon(
                            if (showLyrics) Icons.Filled.Album else Icons.Filled.Lyrics,
                            if (showLyrics) "查看封面" else "查看歌词",
                            tint = if (showLyrics) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Seek bar + times
                ThinSeekBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeek = { PlayerCoordinator.seekTo(it) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmt(state.positionMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(fmt(state.durationMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(4.dp))

                // Transport controls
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
                    IconButton(onClick = { PlayerCoordinator.skipToPrevious() }, Modifier.size(48.dp)) {
                        Icon(Icons.Filled.SkipPrevious, "上一曲", modifier = Modifier.size(38.dp))
                    }
                    // Circular primary play button
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(76.dp)
                            .clickable { PlayerCoordinator.togglePlayPause() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (state.isPlaying) "暂停" else "播放",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    IconButton(onClick = { PlayerCoordinator.skipToNext() }, Modifier.size(48.dp)) {
                        Icon(Icons.Filled.SkipNext, "下一曲", modifier = Modifier.size(38.dp))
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

                Spacer(Modifier.height(28.dp))
            }
        }

        if (showAddPlaylist) {
            AddToPlaylistDialog(song = song, onDismiss = { showAddPlaylist = false })
        }

        if (showQueue) {
            QueueSheet(
                queue = state.queue,
                currentIndex = state.currentIndex,
                onSelect = { idx ->
                    PlayerCoordinator.playAt(idx)
                    showQueue = false
                },
                onDismiss = { showQueue = false }
            )
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(
    queue: List<cn.sonata.app.data.subsonic.Song>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "播放队列", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${queue.size} 首", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                itemsIndexed(queue) { idx, qSong ->
                    val current = idx == currentIndex
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(idx) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (current) Icons.Filled.Equalizer else Icons.Filled.DragHandle,
                            null,
                            tint = if (current) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                qSong.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (current) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                            Text(
                                qSong.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                            )
                        }
                        qSong.duration?.let {
                            Text(
                                formatDuration(it), fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Slim, draggable seek bar with a small round thumb (Musiver-style). */
@Composable
private fun ThinSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val baseFraction = if (durationMs > 0)
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val fraction = dragFraction ?: baseFraction

    Row(
        modifier = modifier.height(28.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoxWithConstraints(Modifier.weight(1f).height(28.dp)) {
            val widthPx = constraints.maxWidth.toFloat()
            val thumbPx = 14.dp
            val density = androidx.compose.ui.platform.LocalDensity.current
            val thumbOffset = with(density) {
                ((widthPx * fraction) - thumbPx.toPx() / 2f).coerceAtLeast(0f).toDp()
            }
            // Track background
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
            )
            // Played portion
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0f))
                    .height(4.dp)
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            // Thumb
            Box(
                Modifier
                    .offset(x = thumbOffset)
                    .size(thumbPx)
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            // Touch layer
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(widthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                dragFraction?.let { f ->
                                    onSeek((f * durationMs).toLong())
                                }
                                dragFraction = null
                            },
                            onDragCancel = { dragFraction = null },
                            onHorizontalDrag = { change, _ ->
                                dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                            }
                        )
                    }
                    .pointerInput(widthPx, durationMs) {
                        detectTapGestures { offset ->
                            val f = (offset.x / widthPx).coerceIn(0f, 1f)
                            onSeek((f * durationMs).toLong())
                        }
                    }
            )
        }
    }
}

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
            listState.animateScrollToItem((lyrics.activeIndex - 3).coerceAtLeast(0))
        }
    }

    Box(modifier.clipToBounds()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 88.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val active = index == lyrics.activeIndex
            val color by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                label = "lyricColor"
            )
            Text(
                line.text.ifBlank { "…" },
                fontSize = if (active) 21.sp else 16.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                lineHeight = if (active) 30.sp else 24.sp,
                color = color,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { if (line.timeMs > 0 || lines.size > 1) onSeek(line.timeMs) }
                    .padding(vertical = 9.dp)
            )
        }
    }
    // Fade masks so lyrics slip away instead of clipping hard
    Box(
        Modifier.fillMaxWidth().height(64.dp).align(Alignment.TopCenter)
            .background(
                Brush.verticalGradient(
                    0f to MaterialTheme.colorScheme.background,
                    0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                    1f to Color.Transparent
                )
            )
    )
    Box(
        Modifier.fillMaxWidth().height(64.dp).align(Alignment.BottomCenter)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                    1f to MaterialTheme.colorScheme.background
                )
            )
    )
    }
}

private fun fmt(ms: Long): String {
    val total = ms / 1000
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}