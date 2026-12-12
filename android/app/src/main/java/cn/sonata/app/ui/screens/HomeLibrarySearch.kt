package cn.sonata.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.subsonic.Album
import cn.sonata.app.data.subsonic.Artist
import cn.sonata.app.data.subsonic.Playlist
import cn.sonata.app.data.subsonic.toDomain
import cn.sonata.app.ui.components.CoverArt
import cn.sonata.app.ui.player.PlayerCoordinator

@Composable
fun HomeScreen(
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onOpenPlayer: () -> Unit = {},
    onDisconnect: () -> Unit
) {
    val client = ServerSession.client
    val scope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    var recentlyAdded by remember { mutableStateOf<List<Album>?>(null) }
    var mostPlayed by remember { mutableStateOf<List<Album>>(emptyList()) }
    var stars by remember { mutableStateOf<List<Album>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (client == null) return@LaunchedEffect
        val recent = runCatching { client.getAlbumList("recent", 20) }.getOrNull()
        if (recent == null) {
            error = "无法连接服务器"
        } else {
            recentlyAdded = recent
            mostPlayed = runCatching { client.getAlbumList("frequent", 20) }.getOrDefault(emptyList())
            stars = runCatching { client.getAlbumList("starred", 20) }.getOrDefault(emptyList())
        }
    }

    val recentList = recentlyAdded
    if (error != null) {
        EmptyState(error!!)
        return
    }
    if (recentList == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 20.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(
                    "你好",
                    fontSize = 28.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Filled.Settings, "服务器设置")
                }
            }
            Text(
                ServerSession.server.value?.let { "已连接 ${it.name.ifBlank { it.url }}" } ?: "",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (client == null) return@Button
                    scope.launch {
                        val songs = runCatching { client.getRandomSongs(50) }.getOrDefault(emptyList())
                        if (songs.isNotEmpty()) {
                            PlayerCoordinator.playSongs(songs)
                            onOpenPlayer()
                        }
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("全部随机播放")
            }
        }
        if (recentList.isNotEmpty()) {
            item { SectionHeader("最近添加", Modifier.padding(top = 12.dp)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(recentList) { album ->
                        AlbumCard(album, onClick = { onAlbumClick(album.id) },
                            modifier = Modifier.width(148.dp).padding(end = 12.dp))
                    }
                }
            }
        }
        if (mostPlayed.isNotEmpty()) {
            item { SectionHeader("常播放", Modifier.padding(top = 12.dp)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(mostPlayed) { album ->
                        AlbumCard(album, onClick = { onAlbumClick(album.id) },
                            modifier = Modifier.width(148.dp).padding(end = 12.dp))
                    }
                }
            }
        }
        if (stars.isNotEmpty()) {
            item { SectionHeader("已收藏", Modifier.padding(top = 12.dp)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(stars) { album ->
                        AlbumCard(album, onClick = { onAlbumClick(album.id) },
                            modifier = Modifier.width(148.dp).padding(end = 12.dp))
                    }
                }
            }
        }
    }

    if (showSettings) {
        ServerSettingsSheet(
            onDismiss = { showSettings = false },
            onDisconnect = {
                showSettings = false
                onDisconnect()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit = {}
) {
    val client = ServerSession.client
    var tab by remember { mutableIntStateOf(0) }
    var albums by remember { mutableStateOf<List<Album>?>(null) }
    var artists by remember { mutableStateOf<List<Artist>?>(null) }
    var playlists by remember { mutableStateOf<List<Playlist>?>(null) }

    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(client) {
        if (client == null) return@LaunchedEffect
        error = null
        runCatching { client.getAlbumList("alphabeticalByName", 500) }
            .onSuccess { albums = it }
            .onFailure {
                error = it.message ?: "加载专辑失败"
                albums = emptyList()
            }
        artists = runCatching { client.getIndexes() }.getOrDefault(emptyList())
        playlists = runCatching { client.getPlaylists() }.getOrDefault(emptyList())
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("专辑") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("艺术家") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("歌单") })
        }
        when {
            albums == null || (tab == 1 && artists == null) || (tab == 2 && playlists == null) ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            tab == 0 && error != null && albums.isNullOrEmpty() ->
                EmptyState("加载失败：${error}")
            tab == 0 -> {
                val list = albums ?: emptyList()
                if (list.isEmpty()) EmptyState("没有专辑")
                else LazyVerticalGridCompat(list, onAlbumClick)
            }
            tab == 1 -> {
                val list = artists ?: emptyList()
                if (list.isEmpty()) EmptyState("没有艺术家")
                else LazyColumn {
                    items(list) { artist -> ArtistRow(artist) { onArtistClick(artist.id) } }
                }
            }
            else -> {
                val list = playlists ?: emptyList()
                if (list.isEmpty()) EmptyState("没有歌单")
                else LazyColumn {
                    items(list) { pl ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPlaylistClick(pl.id) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArt(pl.coverArtId, pl.name, Modifier.size(48.dp), rounded = 8)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(pl.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(
                                        pl.songCount?.let { "$it 首" },
                                        pl.duration?.let { formatDuration(it) }
                                    ).joinToString(" · "),
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LazyVerticalGridCompat(albums: List<Album>, onAlbumClick: (String) -> Unit) {
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(140.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(albums) { album ->
            AlbumCard(album, onClick = { onAlbumClick(album.id) })
        }
    }
}

@Composable
fun SearchScreen(
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onOpenPlayer: () -> Unit = {}
) {
    val client = ServerSession.client
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<cn.sonata.app.data.subsonic.SSSearchResult?>(null) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isBlank() || client == null) { results = null; return@LaunchedEffect }
        searching = true
        results = runCatching { client.search3(query.trim()) }.getOrNull()
        searching = false
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("搜索歌曲、专辑、艺术家…") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )
        when {
            searching -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            results == null -> EmptyState("输入关键字开始搜索")
            else -> {
                val r = results!!
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (r.song.isNotEmpty()) {
                        val songs = r.song.map { it.toDomain() }
                        item { SectionHeader("歌曲") }
                        items(songs) { song ->
                            SongRow(song, onClick = {
                                PlayerCoordinator.playSongs(songs, songs.indexOf(song))
                                onOpenPlayer()
                            })
                        }
                    }
                    if (r.album.isNotEmpty()) {
                        val albums = r.album.map { it.toDomain() }
                        item { SectionHeader("专辑") }
                        item {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                                items(albums) { album ->
                                    AlbumCard(album, onClick = { onAlbumClick(album.id) },
                                        modifier = Modifier.width(148.dp).padding(end = 12.dp))
                                }
                            }
                        }
                    }
                    if (r.artist.isNotEmpty()) {
                        val artists = r.artist.map { it.toDomain() }
                        item { SectionHeader("艺术家") }
                        items(artists) { artist -> ArtistRow(artist) { onArtistClick(artist.id) } }
                    }
                }
            }
        }
    }
}

@Composable
fun SongRow(
    song: cn.sonata.app.data.subsonic.Song,
    onClick: () -> Unit,
    showIndex: Boolean = true,
    index: Int? = null
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIndex && index != null) {
            Text(
                "${index + 1}", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(28.dp)
            )
        }
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
            val sub = listOfNotNull(song.artist, song.album).joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        song.duration?.let {
            Text(
                formatDuration(it), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

internal fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}