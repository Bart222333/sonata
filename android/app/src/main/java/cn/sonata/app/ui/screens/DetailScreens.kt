package cn.sonata.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.subsonic.Album
import cn.sonata.app.data.subsonic.MusicFolderEntry
import cn.sonata.app.data.subsonic.Playlist
import cn.sonata.app.data.subsonic.Song
import cn.sonata.app.ui.components.CoverArt
import cn.sonata.app.ui.components.formatAudioBadge
import cn.sonata.app.ui.player.PlayerCoordinator
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    albumId: String,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    onOpenPlayer: () -> Unit = {}
) {
    val client = ServerSession.client
    var data by remember { mutableStateOf<Pair<Album, List<Song>>?>(null) }

    LaunchedEffect(albumId) {
        data = runCatching { client?.getAlbum(albumId) }.getOrNull()
    }

    val (album, songs) = data ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    val totalSeconds = songs.sumOf { it.duration ?: 0 }
    val sampleBadge = remember(songs) { songs.firstNotNullOfOrNull { formatAudioBadge(it) } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.offset(x = (-10).dp).size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", modifier = Modifier.size(20.dp))
                        }
                        Text(
                            "ALBUM",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverArt(
                            coverArtId = album.coverArtId,
                            contentDescription = album.name,
                            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(10.dp)),
                            rounded = 10,
                            placeholderSeedText = album.artist?.takeIf { it.isNotBlank() } ?: album.name,
                            forcePlaceholder = album.artist.isNullOrBlank()
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                album.name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 22.sp
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                listOfNotNull(album.artist, album.year).joinToString(" · "),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "${songs.size} 首 · ${formatDuration(totalSeconds)}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (sampleBadge != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            sampleBadge,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (songs.isNotEmpty()) {
                                    PlayerCoordinator.playSongs(songs)
                                    onOpenPlayer()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("播放全部", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                if (songs.isNotEmpty()) {
                                    PlayerCoordinator.playSongs(songs.shuffled())
                                    onOpenPlayer()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("随机播放", fontSize = 13.sp)
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )
        }
        itemsIndexed(songs) { index, song ->
            SongRow(
                song = song,
                onClick = {
                    PlayerCoordinator.playSongs(songs, index)
                    onOpenPlayer()
                },
                index = index
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    artistId: String,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onOpenPlayer: () -> Unit = {}
) {
    val client = ServerSession.client
    var artistName by remember { mutableStateOf<String?>(null) }
    var albums by remember { mutableStateOf<List<Album>?>(null) }
    var allSongs by remember { mutableStateOf<List<Song>?>(null) }
    // 默认 0 = 全部歌曲，1 = 专辑
    var subTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(artistId) {
        if (client == null) return@LaunchedEffect
        val artistRes = runCatching { client.getArtist(artistId) }.getOrNull()
        val resolvedAlbums: List<Album> = if (artistRes != null) {
            artistName = artistRes.first.name
            artistRes.second
        } else {
            val all = runCatching { client.getAlbumList("alphabeticalByName", 1000) }.getOrDefault(emptyList())
            val indexes = runCatching { client.getIndexes() }.getOrDefault(emptyList())
            artistName = indexes.find { it.id == artistId }?.name
            all.filter { it.artistId == artistId || (artistName != null && it.artist == artistName) }
        }
        albums = resolvedAlbums
        // 并发拉取该歌手所有专辑的歌曲汇总
        val songs = coroutineScope {
            resolvedAlbums.map { alb ->
                async { runCatching { client.getAlbum(alb.id).second }.getOrDefault(emptyList()) }
            }.awaitAll().flatten()
        }
        // 如果 getArtist 没取到歌曲但 artistId 本身是文件夹 ID，兜底查 getMusicDirectory
        if (songs.isEmpty()) {
            val dir = runCatching { client.getMusicDirectory(artistId) }.getOrNull()
            if (dir != null) {
                if (artistName.isNullOrBlank()) artistName = dir.first
                allSongs = dir.second.mapNotNull { it.song }
            } else {
                allSongs = emptyList()
            }
        } else {
            allSongs = songs
        }
    }

    val songsList = allSongs
    val albumsList = albums
    if (songsList == null || albumsList == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    val totalSeconds = songsList.sumOf { it.duration ?: 0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.offset(x = (-10).dp).size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", modifier = Modifier.size(20.dp))
                        }
                        Text(
                            "ARTIST",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        artistName ?: "歌手",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${songsList.size} 首歌曲 · ${albumsList.size} 张专辑 · ${formatDuration(totalSeconds)}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (songsList.isNotEmpty()) {
                                    PlayerCoordinator.playSongs(songsList)
                                    onOpenPlayer()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("播放全部", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                if (songsList.isNotEmpty()) {
                                    PlayerCoordinator.playSongs(songsList.shuffled())
                                    onOpenPlayer()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("随机播放", fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    // 顶部切换：全部歌曲 | 专辑
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        DetailSubTab("全部歌曲 (${songsList.size})", selected = subTab == 0) { subTab = 0 }
                        DetailSubTab("专辑 (${albumsList.size})", selected = subTab == 1) { subTab = 1 }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )
        }

        if (subTab == 0) {
            if (songsList.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("暂无歌曲", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                itemsIndexed(songsList, key = { idx, s -> "as_${idx}_${s.id}" }) { index, song ->
                    SongRow(
                        song = song,
                        onClick = {
                            PlayerCoordinator.playSongs(songsList, index)
                            onOpenPlayer()
                        },
                        index = index
                    )
                }
            }
        } else {
            if (albumsList.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("暂无专辑", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(albumsList, key = { it.id }) { album ->
                    HiFiAlbumRow(album = album, onClick = { onAlbumClick(album.id) })
                }
            }
        }
    }
}

@Composable
private fun DetailSubTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .width(if (selected) 24.dp else 0.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: String,
    onBack: () -> Unit,
    onSubFolderClick: (String) -> Unit,
    onOpenPlayer: () -> Unit = {}
) {
    val client = ServerSession.client
    var data by remember { mutableStateOf<Pair<String, List<MusicFolderEntry>>?>(null) }

    LaunchedEffect(folderId) {
        data = runCatching { client?.getMusicDirectory(folderId) }.getOrNull()
    }

    val (folderName, entries) = data ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    val subDirs = remember(entries) { entries.filter { it.isDir } }
    val songs = remember(entries) { entries.mapNotNull { it.song } }
    val totalSeconds = remember(songs) { songs.sumOf { it.duration ?: 0 } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.offset(x = (-10).dp).size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", modifier = Modifier.size(20.dp))
                        }
                        Text(
                            "FOLDER",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        folderName,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    val meta = buildList {
                        if (subDirs.isNotEmpty()) add("${subDirs.size} 个子目录")
                        add("${songs.size} 首歌曲")
                        if (totalSeconds > 0) add(formatDuration(totalSeconds))
                    }.joinToString(" · ")
                    Text(
                        meta,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (songs.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    PlayerCoordinator.playSongs(songs)
                                    onOpenPlayer()
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("播放全部", fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    PlayerCoordinator.playSongs(songs.shuffled())
                                    onOpenPlayer()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("随机播放", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )
        }

        if (subDirs.isNotEmpty()) {
            items(subDirs, key = { "dir_${it.id}" }) { dir ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSubFolderClick(dir.id) }
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Folder,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            dir.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Filled.ChevronRight,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                    )
                }
            }
        }

        itemsIndexed(songs, key = { idx, s -> "fs_${idx}_${s.id}" }) { index, song ->
            SongRow(
                song = song,
                onClick = {
                    PlayerCoordinator.playSongs(songs, index)
                    onOpenPlayer()
                },
                index = index
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit = {}
) {
    val client = ServerSession.client
    var data by remember { mutableStateOf<Pair<Playlist, List<Song>>?>(null) }

    LaunchedEffect(playlistId) {
        data = runCatching { client?.getPlaylist(playlistId) }.getOrNull()
    }

    val (playlist, songs) = data ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    val totalSeconds = songs.sumOf { it.duration ?: 0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.offset(x = (-10).dp).size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", modifier = Modifier.size(20.dp))
                        }
                        Text(
                            "PLAYLIST",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        playlist.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${songs.size} 首 · ${formatDuration(totalSeconds)}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (songs.isNotEmpty()) {
                                    PlayerCoordinator.playSongs(songs)
                                    onOpenPlayer()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("播放全部", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                if (songs.isNotEmpty()) {
                                    PlayerCoordinator.playSongs(songs.shuffled())
                                    onOpenPlayer()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("随机播放", fontSize = 13.sp)
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )
        }
        itemsIndexed(songs) { index, song ->
            SongRow(
                song = song,
                onClick = {
                    PlayerCoordinator.playSongs(songs, index)
                    onOpenPlayer()
                },
                index = index
            )
        }
    }
}
