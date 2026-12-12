package cn.sonata.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.data.subsonic.Artist
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

/**
 * Artist list with a Musiver-inspired A-Z side rail. Pressing a letter jumps
 * to that section; Chinese names are grouped under # when no Latin initial.
 */
@Composable
fun ArtistIndexList(artists: List<Artist>, onArtistClick: (String) -> Unit) {
    val sorted = remember(artists) {
        val collator = Collator.getInstance(Locale.CHINA)
        artists.sortedWith { a, b -> collator.compare(a.name, b.name) }
    }
    val grouped = remember(sorted) {
        sorted.groupBy { artistInitial(it.name) }
    }
    val keys = remember(grouped) {
        grouped.keys.sortedWith(compareBy { if (it == "#") "ZZZ" else it })
    }
    val rows = remember(sorted) {
        buildList {
            var previous: String? = null
            sorted.forEach { artist ->
                val initial = artistInitial(artist.name)
                if (initial != previous) {
                    add(IndexedArtist.Header(initial))
                    previous = initial
                }
                add(IndexedArtist.Item(artist))
            }
        }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var selectedLetter by remember { mutableStateOf<String?>(null) }

    fun jumpTo(letter: String) {
        val target = rows.indexOfFirst { it is IndexedArtist.Header && it.letter == letter }
        if (target >= 0) {
            selectedLetter = letter
            scope.launch { listState.animateScrollToItem(target) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp, end = 36.dp)
        ) {
            itemsIndexed(rows, key = { index, row ->
                when (row) {
                    is IndexedArtist.Header -> "h_${row.letter}"
                    is IndexedArtist.Item -> row.artist.id
                }
            }) { _, row ->
                when (row) {
                    is IndexedArtist.Header -> Text(
                        row.letter,
                        fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp)
                    )
                    is IndexedArtist.Item -> ArtistRow(row.artist) { onArtistClick(row.artist.id) }
                }
            }
        }

        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f))
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            keys.take(24).forEach { letter ->
                Text(
                    letter,
                    fontSize = 10.sp,
                    fontWeight = if (selectedLetter == letter) FontWeight.Bold else FontWeight.Medium,
                    color = if (selectedLetter == letter) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { jumpTo(letter) }
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

private sealed interface IndexedArtist {
    data class Header(val letter: String) : IndexedArtist
    data class Item(val artist: Artist) : IndexedArtist
}

private fun artistInitial(name: String): String {
    val c = name.trim().firstOrNull() ?: return "#"
    if (c.isLetter() && c.code < 128) return c.uppercaseChar().toString()
    // Android ICU transliterates Han characters to pinyin: 阿杜 -> A, 柳爽 -> L.
    val pinyin = runCatching {
        android.icu.text.Transliterator.getInstance("Han-Latin")
            .transliterate(c.toString())
            .trim()
            .firstOrNull()
    }.getOrNull()
    return pinyin?.takeIf { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
}