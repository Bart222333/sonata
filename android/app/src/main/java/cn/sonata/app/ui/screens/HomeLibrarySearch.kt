package cn.sonata.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.subsonic.Album
import cn.sonata.app.data.subsonic.Artist
import cn.sonata.app.data.subsonic.Playlist
import cn.sonata.app.data.subsonic.Song
import cn.sonata.app.data.subsonic.toDomain
import cn.sonata.app.ui.components.AddToPlaylistDialog
import cn.sonata.app.ui.components.formatAudioBadge
import cn.sonata.app.ui.player.PlayerCoordinator
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HomeScreen(
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onOpenPlayer: () -> Unit = {},
    onQuickArtists: () -> Unit = {},
    onQuickPlaylists: () -> Unit = {},
    onDisconnect: () -> Unit
) {
    val client = ServerSession.client
    val scope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    var starredSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var discoverSongs by remember { mutableStateOf<List<Song>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun loadAll() {
        if (client == null) return
        val random = runCatching { client.getRandomSongs(30) }.getOrNull()
        if (random == null) {
            if (discoverSongs == null) error = "无法连接服务器"
        } else {
            error = null
            discoverSongs = random
            starredSongs = runCatching { client.getStarredSongs() }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(Unit) { loadAll() }

    val songFeed = discoverSongs
    if (error != null) {
        EmptyState(error!!)
        return
    }
    if (songFeed == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    val serverName = ServerSession.server.value?.name?.takeIf { it.isNotBlank() } ?: "NAVIDROME"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        // Google Material 3 顶栏（无分割线，带主题/设置入口）
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Sonata",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            serverName,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(
                    onClick = { showSettings = true },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        Icons.Filled.Palette,
                        contentDescription = "主题与服务器设置",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Google Material 3 柔和圆角快捷卡片与 Pill 胶囊
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 随机漫游（M3 primaryContainer 饱满着色）
                    Surface(
                        onClick = {
                            if (client == null) return@Surface
                            scope.launch {
                                val songs = runCatching { client.getRandomSongs(50) }.getOrDefault(emptyList())
                                if (songs.isNotEmpty()) {
                                    PlayerCoordinator.playSongs(songs)
                                    onOpenPlayer()
                                }
                            }
                        },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Shuffle, null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "随机漫游",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "原音直出 · 立即播放",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // 红心精选（M3 surfaceContainerHigh 柔和容器）
                    Surface(
                        onClick = {
                            if (starredSongs.isNotEmpty()) {
                                PlayerCoordinator.playSongs(starredSongs)
                                onOpenPlayer()
                            } else {
                                onQuickPlaylists()
                            }
                        },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Favorite, null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "红心精选",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (starredSongs.isNotEmpty()) "${starredSongs.size} 首已收藏" else "浏览我的歌单",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 第二排 M3 Pill 快捷胶囊（歌手 / 歌单）
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactQuickChip(
                        icon = Icons.Filled.Person,
                        label = "歌手索引",
                        onClick = onQuickArtists,
                        modifier = Modifier.weight(1f)
                    )
                    CompactQuickChip(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = "我的歌单",
                        onClick = onQuickPlaylists,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 红心单曲（仅显示歌曲名与歌手）
        if (starredSongs.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "红心单曲",
                    subtitle = "${starredSongs.size} 首",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(starredSongs.take(10).indices.toList(), key = { "star_${starredSongs[it].id}" }) { idx ->
                val song = starredSongs[idx]
                SongRow(
                    song = song,
                    onClick = {
                        PlayerCoordinator.playSongs(starredSongs, idx)
                        onOpenPlayer()
                    },
                    showIndex = false,
                    showAlbum = false
                )
            }
        }

        // 随选无损单曲流（仅显示歌曲名与歌手，右上角支持一键换一批）
        if (songFeed.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 14.dp, top = if (starredSongs.isNotEmpty()) 14.dp else 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "随选单曲",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        onClick = {
                            if (client == null) return@Surface
                            scope.launch {
                                val next = runCatching { client.getRandomSongs(30) }.getOrNull()
                                if (!next.isNullOrEmpty()) discoverSongs = next
                            }
                        },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            "换一批",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            items(songFeed.indices.toList(), key = { "feed_${it}_${songFeed[it].id}" }) { idx ->
                val song = songFeed[idx]
                SongRow(
                    song = song,
                    onClick = {
                        PlayerCoordinator.playSongs(songFeed, idx)
                        onOpenPlayer()
                    },
                    showIndex = false,
                    showAlbum = false
                )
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

@Composable
private fun CompactQuickChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(50),
        modifier = modifier.height(38.dp)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                icon, null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    initialTab: Int = 0,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onFolderClick: (String) -> Unit = {},
    onPlaylistClick: (String) -> Unit = {}
) {
    val client = ServerSession.client
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(initialTab) }
    var artists by remember { mutableStateOf<List<Artist>?>(null) }
    var folders by remember { mutableStateOf<List<Artist>?>(null) }
    var playlists by remember { mutableStateOf<List<Playlist>?>(null) }
    var albums by remember { mutableStateOf<List<Album>?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun reloadPlaylists() {
        if (client == null) return
        scope.launch {
            playlists = runCatching { client.getPlaylists() }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(client) {
        if (client == null) return@LaunchedEffect
        error = null
        // 优先用 getArtists.view（ID3 歌手维度），失败时降级 getIndexes.view
        val id3Artists = runCatching { client.getArtists() }.getOrNull()
        val dirIndexes = runCatching { client.getIndexes() }.getOrDefault(emptyList())
        artists = if (!id3Artists.isNullOrEmpty()) id3Artists else dirIndexes
        folders = dirIndexes
        playlists = runCatching { client.getPlaylists() }.getOrDefault(emptyList())
        runCatching { client.getAlbumList("alphabeticalByName", 500) }
            .onSuccess { albums = it }
            .onFailure {
                error = it.message ?: "加载专辑失败"
                albums = emptyList()
            }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // Google Material 3 胶囊 FilterChip 顶栏：歌手 / 文件夹 / 歌单 / 专辑
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryTabItem("歌手", selected = tab == 0) { tab = 0 }
                LibraryTabItem("文件夹", selected = tab == 1) { tab = 1 }
                LibraryTabItem("歌单", selected = tab == 2) { tab = 2 }
                LibraryTabItem("专辑", selected = tab == 3) { tab = 3 }
            }
            val countText = when (tab) {
                0 -> artists?.size?.let { "$it 位" }
                1 -> folders?.size?.let { "$it 个" }
                2 -> playlists?.size?.let { "$it 个" }
                else -> albums?.size?.let { "$it 张" }
            }
            if (countText != null) {
                Text(
                    countText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when {
            (tab == 0 && artists == null) ||
                (tab == 1 && folders == null) ||
                (tab == 2 && playlists == null) ||
                (tab == 3 && albums == null) ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            tab == 0 -> {
                val list = artists ?: emptyList()
                if (list.isEmpty()) EmptyState("没有歌手")
                else ArtistIndexList(list, onArtistClick)
            }
            tab == 1 -> {
                val list = folders ?: emptyList()
                if (list.isEmpty()) EmptyState("没有音乐文件夹")
                else ArtistIndexList(list, onFolderClick)
            }
            tab == 2 -> {
                val list = playlists ?: emptyList()
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "我的歌单",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            onClick = {
                                newPlaylistName = ""
                                showCreatePlaylist = true
                            },
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Add, null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "新建歌单",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    if (list.isEmpty()) {
                        EmptyState("还没有歌单，点击右上角新建")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                            items(list, key = { it.id }) { pl ->
                                var menuOpen by remember { mutableStateOf(false) }
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlaylistClick(pl.id) }
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                pl.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                listOfNotNull(
                                                    pl.songCount?.let { "$it 首" },
                                                    pl.duration?.takeIf { it > 0 }?.let { formatDuration(it) }
                                                ).joinToString(" · "),
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Box {
                                            IconButton(
                                                onClick = { menuOpen = true },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.MoreVert,
                                                    "更多选项",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = menuOpen,
                                                onDismissRequest = { menuOpen = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("重命名") },
                                                    onClick = {
                                                        menuOpen = false
                                                        newPlaylistName = pl.name
                                                        renameTarget = pl
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("删除歌单", color = MaterialTheme.colorScheme.error) },
                                                    onClick = {
                                                        menuOpen = false
                                                        if (client == null) return@DropdownMenuItem
                                                        scope.launch {
                                                            runCatching { client.deletePlaylist(pl.id) }
                                                            reloadPlaylists()
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (error != null && albums.isNullOrEmpty()) {
                    EmptyState("加载失败：$error")
                } else {
                    val list = albums ?: emptyList()
                    if (list.isEmpty()) EmptyState("没有专辑")
                    else LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                        items(list, key = { it.id }) { album ->
                            HiFiAlbumRow(album = album, onClick = { onAlbumClick(album.id) })
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist || renameTarget != null) {
        val editing = renameTarget
        AlertDialog(
            onDismissRequest = {
                showCreatePlaylist = false
                renameTarget = null
            },
            title = { Text(if (editing != null) "重命名歌单" else "新建歌单") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("歌单名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        if (client == null) return@TextButton
                        val targetName = newPlaylistName.trim()
                        showCreatePlaylist = false
                        renameTarget = null
                        scope.launch {
                            runCatching {
                                if (editing != null) client.renamePlaylist(editing.id, targetName)
                                else client.createPlaylist(targetName)
                            }
                            reloadPlaylists()
                        }
                    }
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreatePlaylist = false
                    renameTarget = null
                }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun LibraryTabItem(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            label,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

@Composable
internal fun LazyVerticalGridCompat(albums: List<Album>, onAlbumClick: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
        items(albums, key = { it.id }) { album ->
            HiFiAlbumRow(album = album, onClick = { onAlbumClick(album.id) })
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
        if (query.isBlank() || client == null) {
            results = null
            return@LaunchedEffect
        }
        searching = true
        results = runCatching { client.search3(query.trim()) }.getOrNull()
        searching = false
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // Google Material 3 满宽圆角胶囊搜索栏
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    "搜索歌曲、专辑、歌手…",
                    fontSize = 14.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            leadingIcon = {
                Icon(
                    Icons.Filled.Search,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, "清空", modifier = Modifier.size(18.dp))
                    }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
        when {
            searching -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
            results == null -> EmptyState("输入关键字开始搜索")
            else -> {
                val r = results!!
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (r.song.isNotEmpty()) {
                        val songs = r.song.map { it.toDomain() }
                        item { SectionHeader("歌曲", "${songs.size} 首") }
                        items(songs, key = { "s_${it.id}" }) { song ->
                            SongRow(
                                song = song,
                                onClick = {
                                    PlayerCoordinator.playSongs(songs, songs.indexOf(song))
                                    onOpenPlayer()
                                },
                                showIndex = false
                            )
                        }
                    }
                    if (r.album.isNotEmpty()) {
                        val albums = r.album.map { it.toDomain() }
                        item { SectionHeader("专辑", "${albums.size} 张", Modifier.padding(top = 10.dp)) }
                        items(albums, key = { "a_${it.id}" }) { album ->
                            HiFiAlbumRow(album = album, onClick = { onAlbumClick(album.id) })
                        }
                    }
                    if (r.artist.isNotEmpty()) {
                        val artists = r.artist.map { it.toDomain() }
                        item { SectionHeader("歌手", "${artists.size} 位", Modifier.padding(top = 10.dp)) }
                        items(artists, key = { "ar_${it.id}" }) { artist ->
                            ArtistRow(artist) { onArtistClick(artist.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    showIndex: Boolean = true,
    index: Int? = null,
    showAlbum: Boolean = false
) {
    val playerState by PlayerCoordinator.state.collectAsState()
    val isCurrent = playerState.queue.getOrNull(playerState.currentIndex)?.id == song.id
    var showAddPlaylist by remember { mutableStateOf(false) }
    val qualityBadge = remember(song.id) { formatAudioBadge(song) }

    Surface(
        onClick = onClick,
        color = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 3.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showIndex && index != null) {
                Text(
                    if (isCurrent) "▶" else "${index + 1}",
                    fontSize = 13.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(26.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 15.5.sp,
                    lineHeight = 20.sp,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                )
                Spacer(Modifier.height(2.dp))
                val sub = if (showAlbum) {
                    listOfNotNull(
                        song.artist?.takeIf { it.isNotBlank() },
                        song.album?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                } else {
                    song.artist?.takeIf { it.isNotBlank() } ?: ""
                }
                if (sub.isNotEmpty()) {
                    Text(
                        sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (qualityBadge != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        qualityBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            song.duration?.let {
                Text(
                    formatDuration(it),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            IconButton(
                onClick = { showAddPlaylist = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.PlaylistAdd,
                    "添加到歌单",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (showAddPlaylist) {
        AddToPlaylistDialog(song = song, onDismiss = { showAddPlaylist = false })
    }
}

internal fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
