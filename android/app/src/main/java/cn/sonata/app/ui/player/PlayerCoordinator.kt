package cn.sonata.app.ui.player

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import cn.sonata.app.data.subsonic.Song
import cn.sonata.app.data.subsonic.SubsonicClient
import cn.sonata.app.playback.PlayerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PlayerUiState(
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF
)

data class LyricsState(
    val loading: Boolean = false,
    val lines: List<LrcLine> = emptyList(),
    val activeIndex: Int = -1,
    val plainText: String? = null
)

data class LrcLine(val timeMs: Int, val text: String)

/**
 * Owns the playback queue and exposes UI state. Talks to the shared ExoPlayer
 * hosted by [PlayerService].
 */
object PlayerCoordinator {

    private val scope = CoroutineScope(Dispatchers.Main)
    private var pollJob: Job? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state

    private val _lyrics = MutableStateFlow(LyricsState())
    val lyrics: StateFlow<LyricsState> = _lyrics

    private var lyricsJob: Job? = null

    private val player: ExoPlayer? get() = PlayerService.instance?.exoPlayer

    init {
        scope.launch { startPolling() }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (true) {
                val p = player
                if (p != null) {
                    val newIndex = if (p.currentMediaItemIndex >= 0) p.currentMediaItemIndex else _state.value.currentIndex
                    val indexChanged = newIndex != _state.value.currentIndex
                    _state.value = _state.value.copy(
                        isPlaying = p.isPlaying,
                        positionMs = p.currentPosition.coerceAtLeast(0),
                        durationMs = p.duration.coerceAtLeast(0),
                        currentIndex = newIndex,
                        shuffle = p.shuffleModeEnabled,
                        repeatMode = p.repeatMode
                    )
                    if (indexChanged) loadLyricsForCurrent()
                    updateActiveLyricLine()
                }
                delay(250)
            }
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        val p = player ?: return
        if (songs.isEmpty()) return
        _state.value = _state.value.copy(queue = songs)
        val items = songs.map { song ->
            val client = cn.sonata.app.data.ServerSession.client ?: return@map null
            MediaItem.Builder()
                .setUri(client.streamUrl(song.id))
                .setMediaId(song.id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist ?: song.albumArtist ?: "")
                        .setAlbumTitle(song.album ?: "")
                        .apply {
                            song.coverArtId?.let { setArtworkUri(Uri.parse(client.coverArtUrl(it, 500))) }
                        }
                        .build()
                )
                .build()
        }.filterNotNull()
        p.setMediaItems(items, startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)), 0)
        p.prepare()
        p.playWhenReady = true
        _state.value = _state.value.copy(currentIndex = startIndex)
        loadLyricsForCurrent()
    }

    fun togglePlayPause() { player?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun skipToNext() { player?.seekToNextMediaItem() }
    fun skipToPrevious() {
        val p = player ?: return
        if (p.currentPosition > 3000) p.seekToPrevious() else p.seekToPreviousMediaItem()
    }
    fun seekTo(ms: Long) { player?.seekTo(ms) }
    fun toggleShuffle() { player?.shuffleModeEnabled = !_state.value.shuffle }

    fun cycleRepeat() {
        val p = player ?: return
        p.repeatMode = when (p.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // ---- lyrics ----

    private fun currentSong(): Song? = _state.value.queue.getOrNull(_state.value.currentIndex)

    private fun loadLyricsForCurrent() {
        lyricsJob?.cancel()
        val song = currentSong() ?: run {
            _lyrics.value = LyricsState()
            return
        }
        lyricsJob = scope.launch {
            _lyrics.value = LyricsState(loading = true)
            val client = cn.sonata.app.data.ServerSession.client
            val text = runCatching { client?.getLyricsForSong(song.id, song.artist, song.title) }.getOrNull()
            _lyrics.value = if (text.isNullOrBlank()) {
                LyricsState(plainText = null)
            } else {
                val lines = parseLrc(text)
                LyricsState(lines = lines, plainText = if (lines.isEmpty()) text else null)
            }
        }
    }

    private fun parseLrc(text: String): List<LrcLine> {
        val out = mutableListOf<LrcLine>()
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            // Format A: "<ms>\t<value>" (Navidrome structured)
            val tab = line.indexOf('\t')
            if (tab > 0 && line.take(tab).all { it.isDigit() }) {
                out.add(LrcLine(line.take(tab).toInt(), line.substring(tab + 1)))
                return@forEach
            }
            // Format B: standard LRC [mm:ss.xx]
            val regex = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?\\]")
            val matches = regex.findAll(line).map { m ->
                val mm = m.groupValues[1].toInt()
                val ss = m.groupValues[2].toInt()
                val fracRaw = m.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    1 -> fracRaw.toInt() * 100
                    2 -> fracRaw.toInt() * 10
                    3 -> fracRaw.toInt()
                    else -> 0
                }
                (mm * 60 + ss) * 1000 + fracMs
            }.toList()
            val content = regex.replace(line, "").trim()
            matches.forEach { out.add(LrcLine(it, content)) }
        }
        return out.sortedBy { it.timeMs }
    }

    private fun updateActiveLyricLine() {
        val st = _lyrics.value
        if (st.lines.isEmpty()) return
        val pos = _state.value.positionMs
        val idx = st.lines.indexOfLast { it.timeMs <= pos + 200 }
        if (idx != st.activeIndex) {
            _lyrics.value = st.copy(activeIndex = idx)
        }
    }
}