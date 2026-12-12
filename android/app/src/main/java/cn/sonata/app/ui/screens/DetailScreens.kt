package cn.sonata.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.subsonic.Album
import cn.sonata.app.data.subsonic.Playlist
import cn.sonata.app.data.subsonic.Song
import cn.sonata.app.ui.components.CoverArt
import cn.sonata.app.ui.player.PlayerCoordinator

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
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val totalSeconds = songs.sumOf { it.duration ?: 0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item {
            // Gradient header with cover + meta (Musiver-style)
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    CoverArt(
                        coverArtId = album.coverArtId,
                        contentDescription = album.name,
                        modifier = Modifier.size(160.dp).clip(MaterialTheme.shapes.medium),
                        placeholderSeedText = album.artist?.takeIf { it.isNotBlank() } ?: album.name,
                        forcePlaceholder = album.artist.isNullOrBlank()
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            album.name, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            listOfNotNull(album.artist, album.year).joinToString(" · "),
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        album.songCount?.let {
                            Text("$it 首 · ${formatDuration(totalSeconds)}",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row {
                    Button(onClick = {
                        if (songs.isNotEmpty()) {
                            PlayerCoordinator.playSongs(songs)
                            onOpenPlayer()
                        }
                    }) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text("播放")
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = {
                        if (songs.isNotEmpty()) {
                            PlayerCoordinator.playSongs(songs.shuffled())
                            onOpenPlayer()
                        }
                    }) {
                        Icon(Icons.Filled.Shuffle, null)
                        Spacer(Modifier.width(6.dp))
                        Text("随机播放")
                    }
                }
                }
            }
        }
        itemsIndexed(songs) { index, song ->
            SongRow(song, onClick = {
                PlayerCoordinator.playSongs(songs, index)
                onOpenPlayer()
            }, index = index)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(artistId: String, onBack: () -> Unit, onAlbumClick: (String) -> Unit) {
    // Subsonic has no "artist albums" endpoint; filter the full album list client-side.
    val client = ServerSession.client
    var albums by remember { mutableStateOf<List<Album>?>(null) }
    var artistName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(artistId) {
        val all = runCatching { client?.getAlbumList("alphabeticalByName", 1000) }.getOrNull()
        if (all != null) {
            // Navidrome album ids often encode the artist; match by artist name via indexes.
            val artists = runCatching { client?.getIndexes() }.getOrNull()
            artistName = artists?.find { it.id == artistId }?.name
            albums = all.filter { it.artistId == artistId || (artistName != null && it.artist == artistName) }
        } else {
            albums = emptyList()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(artistName ?: "艺术家") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
        when {
            albums == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            albums!!.isEmpty() -> EmptyState("没有找到该艺术家的专辑")
            else -> LazyVerticalGridCompat(albums!!, onAlbumClick)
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
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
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
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                        }
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        CoverArt(
                            coverArtId = playlist.coverArtId,
                            contentDescription = playlist.name,
                            modifier = Modifier.size(140.dp).clip(MaterialTheme.shapes.medium),
                            placeholderSeedText = playlist.name
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(playlist.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${songs.size} 首 · ${formatDuration(totalSeconds)}",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row {
                        Button(onClick = {
                            if (songs.isNotEmpty()) {
                                PlayerCoordinator.playSongs(songs)
                                onOpenPlayer()
                            }
                        }) {
                            Icon(Icons.Filled.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("播放")
                        }
                        Spacer(Modifier.width(12.dp))
                        OutlinedButton(onClick = {
                            if (songs.isNotEmpty()) {
                                PlayerCoordinator.playSongs(songs.shuffled())
                                onOpenPlayer()
                            }
                        }) {
                            Icon(Icons.Filled.Shuffle, null)
                            Spacer(Modifier.width(6.dp))
                            Text("随机播放")
                        }
                    }
                }
            }
        }
        itemsIndexed(songs) { index, song ->
            SongRow(song, onClick = {
                PlayerCoordinator.playSongs(songs, index)
                onOpenPlayer()
            }, index = index)
        }
    }
}