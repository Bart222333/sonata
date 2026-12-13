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
    data object Library : Dest("library") {
        const val WITH_TAB = "library/{tab}"
        fun create(tab: Int) = "library/$tab"
    }
    data object Search : Dest("search")
    data object NowPlaying : Dest("nowplaying")
    data object AlbumDetail : Dest("album/{albumId}") {
        fun create(id: String) = "album/$id"
    }
    data object ArtistDetail : Dest("artist/{artistId}") {
        fun create(id: String) = "artist/$id"
    }
    data object PlaylistDetail : Dest("playlist/{playlistId}") {
        fun create(id: String) = "playlist/$id"
    }
    data object FolderDetail : Dest("folder/{folderId}") {
        fun create(id: String) = "folder/${android.net.Uri.encode(id)}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute == Dest.Home.route ||
        currentRoute?.startsWith("library") == true ||
        currentRoute == Dest.Search.route
    val playerState by PlayerCoordinator.state.collectAsState()
    val hasQueue = playerState.currentIndex >= 0

    var connected by remember { mutableStateOf(ServerSession.isActive) }

    if (!connected) {
        ServerSetupScreen(onConnected = { connected = true })
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                if (hasQueue && showBottomBar) {
                    MiniPlayer(onExpand = { navController.navigate(Dest.NowPlaying.route) })
                }
                if (showBottomBar) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(50.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompactNavTab(
                                    label = "首页",
                                    icon = Icons.Filled.Home,
                                    selected = currentRoute == Dest.Home.route,
                                    onClick = {
                                        navController.navigate(Dest.Home.route) {
                                            popUpTo(Dest.Home.route) { inclusive = true }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CompactNavTab(
                                    label = "曲库",
                                    icon = Icons.Filled.LibraryMusic,
                                    selected = currentRoute?.startsWith("library") == true,
                                    onClick = {
                                        navController.navigate(Dest.Library.create(0)) {
                                            popUpTo(Dest.Home.route)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CompactNavTab(
                                    label = "搜索",
                                    icon = Icons.Filled.Search,
                                    selected = currentRoute == Dest.Search.route,
                                    onClick = {
                                        navController.navigate(Dest.Search.route) {
                                            popUpTo(Dest.Home.route)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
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
                    onOpenPlayer = { navController.navigate(Dest.NowPlaying.route) },
                    onQuickArtists = { navController.navigate(Dest.Library.create(0)) },
                    onQuickPlaylists = { navController.navigate(Dest.Library.create(2)) },
                    onDisconnect = {
                        navController.popBackStack(Dest.Home.route, inclusive = false)
                        connected = false
                    }
                )
            }
            composable(Dest.Library.route) {
                LibraryScreen(
                    initialTab = 0,
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onFolderClick = { navController.navigate(Dest.FolderDetail.create(it)) },
                    onPlaylistClick = { navController.navigate(Dest.PlaylistDetail.create(it)) }
                )
            }
            composable(Dest.Library.WITH_TAB) { entry ->
                LibraryScreen(
                    initialTab = entry.arguments?.getString("tab")?.toIntOrNull() ?: 0,
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onFolderClick = { navController.navigate(Dest.FolderDetail.create(it)) },
                    onPlaylistClick = { navController.navigate(Dest.PlaylistDetail.create(it)) }
                )
            }
            composable(Dest.Search.route) {
                SearchScreen(
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onOpenPlayer = { navController.navigate(Dest.NowPlaying.route) }
                )
            }
            composable(Dest.AlbumDetail.route) { entry ->
                val albumId = entry.arguments?.getString("albumId") ?: ""
                AlbumDetailScreen(
                    albumId = albumId,
                    onBack = { navController.popBackStack() },
                    onArtistClick = { navController.navigate(Dest.ArtistDetail.create(it)) },
                    onOpenPlayer = { navController.navigate(Dest.NowPlaying.route) }
                )
            }
            composable(Dest.ArtistDetail.route) { entry ->
                val artistId = entry.arguments?.getString("artistId") ?: ""
                ArtistDetailScreen(
                    artistId = artistId,
                    onBack = { navController.popBackStack() },
                    onAlbumClick = { navController.navigate(Dest.AlbumDetail.create(it)) },
                    onOpenPlayer = { navController.navigate(Dest.NowPlaying.route) }
                )
            }
            composable(Dest.FolderDetail.route) { entry ->
                val folderId = android.net.Uri.decode(entry.arguments?.getString("folderId") ?: "")
                FolderDetailScreen(
                    folderId = folderId,
                    onBack = { navController.popBackStack() },
                    onSubFolderClick = { navController.navigate(Dest.FolderDetail.create(it)) },
                    onOpenPlayer = { navController.navigate(Dest.NowPlaying.route) }
                )
            }
            composable(Dest.PlaylistDetail.route) { entry ->
                val playlistId = entry.arguments?.getString("playlistId") ?: ""
                PlaylistDetailScreen(
                    playlistId = playlistId,
                    onBack = { navController.popBackStack() },
                    onOpenPlayer = { navController.navigate(Dest.NowPlaying.route) }
                )
            }
            composable(Dest.NowPlaying.route) {
                FullPlayerScreen(onDismiss = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun CompactNavTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickableNoRipple(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint
        )
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            title,
            fontSize = 12.sp,
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** 纯文字高密度专辑列表行（Hi-Fi 极简风） */
@Composable
fun HiFiAlbumRow(
    album: Album,
    onClick: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    album.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                val meta = listOfNotNull(
                    album.artist?.takeIf { it.isNotBlank() },
                    album.year?.takeIf { it.isNotBlank() },
                    album.songCount?.takeIf { it > 0 }?.let { "$it 首" }
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (trailingAction != null) {
                trailingAction()
            } else {
                val badge = album.duration?.takeIf { it > 0 }?.let { formatDuration(it) }
                if (badge != null) {
                    Text(
                        badge,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp)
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

@Composable
fun AlbumCard(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clickableNoRipple(onClick)) {
        CoverArt(
            coverArtId = album.coverArtId,
            contentDescription = album.name,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)),
            placeholderSeedText = album.artist?.takeIf { it.isNotBlank() } ?: album.name,
            forcePlaceholder = album.artist.isNullOrBlank()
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
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                artist.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            artist.albumCount?.let {
                Text(
                    "$it 张专辑",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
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