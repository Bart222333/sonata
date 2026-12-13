package cn.sonata.app.ui.player

import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import cn.sonata.app.SonataApp
import cn.sonata.app.data.SavedQueueState
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.subsonic.Song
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
    private var scrobbledSongId: String? = null
    private var lastSaveAtMs: Long = 0L
    private var restoreAttempted: Boolean = false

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
                    if (!restoreAttempted && _state.value.queue.isEmpty()) {
                        restoreAttempted = true
                        restoreQueueIfNeeded(p)
                    }
                    val newIndex = if (p.currentMediaItemIndex >= 0) p.currentMediaItemIndex else _state.value.currentIndex
                    val indexChanged = newIndex != _state.value.currentIndex
                    val pos = p.currentPosition.coerceAtLeast(0)
                    val dur = p.duration.coerceAtLeast(0)
                    _state.value = _state.value.copy(
                        isPlaying = p.isPlaying,
                        positionMs = pos,
                        durationMs = dur,
                        currentIndex = newIndex,
                        shuffle = p.shuffleModeEnabled,
                        repeatMode = p.repeatMode
                    )
                    if (indexChanged) {
                        scrobbledSongId = null
                        loadLyricsForCurrent()
                        reportNowPlaying()
                        saveQueueSnapshot(pos)
                    }
                    maybeSubmitScrobble(pos, dur)
                    val now = System.currentTimeMillis()
                    if (p.isPlaying && now - lastSaveAtMs > 3000) {
                        lastSaveAtMs = now
                        saveQueueSnapshot(pos)
                    }
                    updateActiveLyricLine()
                }
                delay(250)
            }
        }
    }

    private fun buildMediaItems(songs: List<Song>): List<MediaItem> {
        val client = ServerSession.client ?: return emptyList()
        return songs.map { song ->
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
        }
    }

    private suspend fun restoreQueueIfNeeded(p: ExoPlayer) {
        val serverId = ServerSession.server.value?.id ?: return
        val saved = SonataApp.queueStore.load() ?: return
        if (saved.serverId != serverId || saved.queue.isEmpty()) return
        val items = buildMediaItems(saved.queue)
        if (items.isEmpty()) return
        val idx = saved.currentIndex.coerceIn(0, items.lastIndex)
        _state.value = _state.value.copy(queue = saved.queue, currentIndex = idx)
        p.setMediaItems(items, idx, saved.positionMs.coerceAtLeast(0))
        p.playWhenReady = false
        p.prepare()
        loadLyricsForCurrent()
    }

    private fun saveQueueSnapshot(positionMs: Long) {
        val serverId = ServerSession.server.value?.id ?: return
        val st = _state.value
        if (st.queue.isEmpty() || st.currentIndex < 0) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                SonataApp.queueStore.save(
                    SavedQueueState(
                        serverId = serverId,
                        queue = st.queue,
                        currentIndex = st.currentIndex,
                        positionMs = positionMs
                    )
                )
            }
        }
    }

    private fun reportNowPlaying() {
        val song = currentSong() ?: return
        val client = ServerSession.client ?: return
        scope.launch(Dispatchers.IO) {
            runCatching { client.scrobble(song.id, submission = false) }
        }
    }

    private fun maybeSubmitScrobble(posMs: Long, durMs: Long) {
        val song = currentSong() ?: return
        if (scrobbledSongId == song.id) return
        val threshold = if (durMs > 0) minOf(durMs / 2, 240_000L) else 30_000L
        if (posMs >= threshold.coerceAtLeast(10_000L)) {
            scrobbledSongId = song.id
            val client = ServerSession.client ?: return
            scope.launch(Dispatchers.IO) {
                runCatching { client.scrobble(song.id, submission = true) }
            }
        }
    }

    fun toggleStarCurrent() {
        val st = _state.value
        val idx = st.currentIndex
        val song = st.queue.getOrNull(idx) ?: return
        val client = ServerSession.client ?: return
        val nextStarred = !song.isStarred
        val updatedQueue = st.queue.toMutableList().apply {
            this[idx] = song.copy(isStarred = nextStarred)
        }
        _state.value = st.copy(queue = updatedQueue)
        saveQueueSnapshot(st.positionMs)
        scope.launch(Dispatchers.IO) {
            runCatching { client.setStarred(nextStarred, songId = song.id) }
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        val svc = PlayerService.instance
        val p = svc?.exoPlayer ?: return
        if (songs.isEmpty()) return
        val items = buildMediaItems(songs)
        if (items.isEmpty()) return
        runCatching {
            ContextCompat.startForegroundService(svc, Intent(svc, PlayerService::class.java))
        }
        val idx = startIndex.coerceIn(0, items.lastIndex)
        scrobbledSongId = null
        _state.value = _state.value.copy(queue = songs, currentIndex = idx)
        p.setMediaItems(items, idx, 0)
        p.prepare()
        p.playWhenReady = true
        loadLyricsForCurrent()
        reportNowPlaying()
        saveQueueSnapshot(0)
    }

    fun togglePlayPause() {
        val svc = PlayerService.instance
        val p = svc?.exoPlayer ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            runCatching {
                ContextCompat.startForegroundService(svc, Intent(svc, PlayerService::class.java))
            }
            p.play()
        }
    }
    fun skipToNext() { player?.seekToNextMediaItem() }
    fun skipToPrevious() {
        val p = player ?: return
        if (p.currentPosition > 3000) p.seekToPrevious() else p.seekToPreviousMediaItem()
    }
    fun seekTo(ms: Long) { player?.seekTo(ms) }
    fun playAt(index: Int) {
        val p = player ?: return
        if (index in 0 until p.mediaItemCount) {
            p.seekTo(index, 0)
            p.playWhenReady = true
        }
    }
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