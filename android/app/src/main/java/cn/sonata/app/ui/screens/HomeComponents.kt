package cn.sonata.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.data.subsonic.Album
import cn.sonata.app.ui.components.CoverArt

/** Large, edge-to-edge editorial cards for the home screen's newest releases. */
@Composable
fun FeaturedAlbumCarousel(albums: List<Album>, onAlbumClick: (String) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { albums.size })
    Column {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().height(218.dp)
        ) { page ->
            val album = albums[page]
            FeaturedAlbumCard(album = album, onClick = { onAlbumClick(album.id) })
        }
        if (albums.size > 1) {
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(minOf(albums.size, 8)) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (selected) 18.dp else 6.dp, 5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedAlbumCard(album: Album, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxSize().shadow(6.dp, shape).clickable(onClick = onClick)
    ) {
        Box {
            CoverArt(
                coverArtId = album.coverArtId,
                contentDescription = album.name,
                modifier = Modifier.fillMaxSize(),
                rounded = 18,
                placeholderSeedText = album.artist?.takeIf { it.isNotBlank() } ?: album.name,
                forcePlaceholder = album.artist.isNullOrBlank()
            )
            // A dark fade keeps metadata readable no matter the cover image.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.25f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.90f)
                    )
                )
            )
            Column(
                Modifier.align(Alignment.BottomStart).padding(18.dp)
            ) {
                Text(
                    "最新收录", fontSize = 11.sp, letterSpacing = 0.7.sp,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    album.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 21.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    listOfNotNull(album.artist, album.year).joinToString(" · "),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f)
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp).size(42.dp)
            ) {
                androidx.compose.material3.Icon(
                    Icons.Filled.PlayArrow, "播放",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

/** Compact cover shelf used for history and favorites. */
@Composable
fun AlbumShelf(albums: List<Album>, onAlbumClick: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(albums) { album ->
            AlbumCard(album, onClick = { onAlbumClick(album.id) }, modifier = Modifier.width(140.dp))
        }
    }
}