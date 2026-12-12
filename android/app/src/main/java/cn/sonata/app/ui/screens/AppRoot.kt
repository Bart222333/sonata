package cn.sonata.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.subsonic.Album
import cn.sonata.app.data.subsonic.Artist
import cn.sonata.app.ui.components.CoverArt
import cn.sonata.app.ui.components.MiniPlayer
import cn.sonata.app.ui.player.PlayerCoordinator
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

sealed class Dest(val route: String) {
    data object Home : Dest("home")
    data object Library : Dest("library")
    data object Search : Dest("search")
    data object AlbumDetail : Dest("album/{albumId}") {
        fun create(id: String) = "album/$id"
    }
    data object ArtistDetail : Dest("artist/{artistId}") {
        fun create(id: String) = "artist/$id"
    }
    data object PlaylistDetail : Dest("playlist/{playlistId}") {
        fun create(id: String) = "playlist/$id"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute == Dest.Home.route ||
        currentRoute == Dest.Library.route ||
        currentRoute == Dest.Search.route
    val playerState by PlayerCoordinator.state.collectAsState()
    val hasQueue = playerState.currentIndex >= 0

    var showPlayer by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(ServerSession.isActive) }

    if (!connected) {
        ServerSetupScreen(onConnected = { connected = true })
        return
    }

    Scaffold(
        bottomBar = {
            Column {
                if (hasQueue) {
                    MiniPlayer(onExpand = { showPlayer = true })
                }
                if (showBottomBar) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentRoute == Dest.Home.route,
                            onClick = { navController.navigate(Dest.Home.route) { popUpTo(Dest.Home.route) { inclusive = true } } },
                            icon = { Icon(Icons.Filled.Home, null) },
                            label = { Text("首页") }
                        )
                        NavigationBarItem(
                            selected = currentRoute == Dest.Library.route,
                            onClick = { navController.navigate(Dest.Library.route) { popUpTo(Dest.Home.route) } },
                            icon = { Icon(Icons.Filled.LibraryMusic, null) },
                            label = { Text("曲库") }
                        )
                        NavigationBarItem(
                            selected = currentRoute == Dest.Search.route,
                            onClick = { navController.navigate(Dest.Search.route) { popUpTo(Dest.Home.route) } },
                            icon = { Icon(Icons.Filled.Search, null) },
                            label = { Text("搜索") }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Dest.Home.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(Dest.Home.route) {
                HomeScreen(
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onOpenPlayer = { showPlayer = true },
                    onDisconnect = {
                        navController.popBackStack(Dest.Home.route, inclusive = false)
                        connected = false
                    }
                )
            }
            composable(Dest.Library.route) {
                LibraryScreen(
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onPlaylistClick = { navController.navigate(Dest.PlaylistDetail.create(it)) }
                )
            }
            composable(Dest.Search.route) {
                SearchScreen(
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onOpenPlayer = { showPlayer = true }
                )
            }
            composable(Dest.AlbumDetail.route) { entry ->
                val albumId = entry.arguments?.getString("albumId") ?: ""
                AlbumDetailScreen(
                    albumId = albumId,
                    onBack = { navController.popBackStack() },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onOpenPlayer = { showPlayer = true }
                )
            }
            composable(Dest.ArtistDetail.route) { entry ->
                val artistId = entry.arguments?.getString("artistId") ?: ""
                ArtistDetailScreen(
                    artistId = artistId,
                    onBack = { navController.popBackStack() },
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) }
                )
            }
            composable(Dest.PlaylistDetail.route) { entry ->
                val playlistId = entry.arguments?.getString("playlistId") ?: ""
                PlaylistDetailScreen(
                    playlistId = playlistId,
                    onBack = { navController.popBackStack() },
                    onOpenPlayer = { showPlayer = true }
                )
            }
        }
    }

    if (showPlayer) {
        FullPlayerScreen(onDismiss = { showPlayer = false })
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        fontSize = 20.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
fun AlbumCard(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clickableNoRipple(onClick)) {
        CoverArt(
            coverArtId = album.coverArtId,
            contentDescription = album.name,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.height(6.dp))
        Text(
            album.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp, fontWeight = FontWeight.Medium
        )
        Text(
            album.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ArtistRow(artist: Artist, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickableNoRipple(onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(
            coverArtId = artist.coverArtId,
            contentDescription = artist.name,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(28.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(artist.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            artist.albumCount?.let {
                Text("$it 张专辑", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Modifier helper without ripple. */
@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
        indication = null,
        onClick = onClick
    )