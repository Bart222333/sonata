import AVFoundation
import MediaPlayer
import Combine

struct PlayerUiState {
    var queue: [Song] = []
    var currentIndex: Int = -1
    var isPlaying: Bool = false
    var positionMs: Int = 0
    var durationMs: Int = 0
    var shuffle: Bool = false
    var repeatMode: RepeatMode = .off
}

enum RepeatMode { case off, all, one }

/// AVPlayer-based playback with lock-screen / Control Center integration.
final class PlaybackManager: ObservableObject {
    static let shared = PlaybackManager()

    @Published var state = PlayerUiState()

    private var player: AVQueuePlayer?
    private var timeObserver: Any?
    private var lyricsTask: Task<Void, Never>?

    @Published var lyrics: [LrcLine] = []
    @Published var lyricsPlain: String?
    @Published var lyricsLoading = false

    private init() {
        configureAudioSession()
        configureRemoteCommands()
    }

    private func configureAudioSession() {
        try? AVAudioSession.sharedInstance().setCategory(.playback, options: [.mixWithOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
    }

    private func configureRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.playCommand.addTarget { [weak self] _ in
            self?.player?.play(); return .success
        }
        center.pauseCommand.addTarget { [weak self] _ in
            self?.player?.pause(); return .success
        }
        center.nextTrackCommand.addTarget { [weak self] _ in
            self?.skipToNext(); return .success
        }
        center.previousTrackCommand.addTarget { [weak self] _ in
            self?.skipToPrevious(); return .success
        }
        center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let e = event as? MPChangePlaybackPositionCommandEvent else { return .commandFailed }
            self?.seek(toMs: Int(e.positionTime * 1000))
            return .success
        }
    }

    // MARK: - Queue control

    func play(songs: [Song], startIndex: Int = 0) {
        guard !songs.isEmpty, let client = ServerStore.shared.client else { return }
        let isFirstSession = player == nil
        state.queue = songs
        state.currentIndex = max(0, min(startIndex, songs.count - 1))
        if isFirstSession {
            let queue = AVQueuePlayer()
            player = queue
            attachObservers(to: queue)
        }
        loadCurrentItem()
        player?.play()
        updateNowPlaying()
        loadLyrics()
        publish()
    }

    private func loadCurrentItem() {
        guard let client = ServerStore.shared.client,
              let song = state.queue[safe: state.currentIndex] else { return }
        let item = AVPlayerItem(url: client.streamURL(songId: song.id))
        NotificationCenter.default.removeObserver(self)
        currentEndObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime, object: item, queue: .main
        ) { [weak self] _ in
            self?.handleItemEnded()
        }
        player?.replaceCurrentItem(with: item)
    }

    private var currentEndObserver: Any? = nil

    func togglePlayPause() {
        guard let player else { return }
        if player.timeControlStatus == .playing { player.pause() } else { player.play() }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { self.publish() }
    }

    func skipToNext() {
        guard state.currentIndex + 1 < state.queue.count else {
            if state.repeatMode == .all { playFromTop() }
            return
        }
        advanceIndex(by: 1)
    }

    func skipToPrevious() {
        if state.positionMs > 3000 { seek(toMs: 0); return }
        guard state.currentIndex - 1 >= 0 else { return }
        advanceIndex(by: -1)
    }

    func seek(toMs ms: Int) {
        player?.seek(to: CMTime(value: CMTimeValue(ms), timescale: 1000))
        publish()
    }

    func cycleRepeat() {
        state.repeatMode = switch state.repeatMode {
            case .off: .all
            case .all: .one
            case .one: .off
        }
        publish()
    }

    private func playFromTop() {
        guard !state.queue.isEmpty else { return }
        let current = state.queue
        play(songs: current, startIndex: 0)
    }

    private func advanceIndex(by delta: Int) {
        let newIndex = state.currentIndex + delta
        guard newIndex >= 0, newIndex < state.queue.count else { return }
        state.currentIndex = newIndex
        restartCurrentItem()
    }

    private func restartCurrentItem() {
        loadCurrentItem()
        player?.play()
        updateNowPlaying()
        loadLyrics()
    }

    // MARK: - Observation

    private func attachObservers(to queue: AVQueuePlayer) {
        timeObserver = queue.addPeriodicTimeObserver(
            forInterval: CMTime(value: 1, timescale: 4), queue: .main
        ) { [weak self] _ in
            self?.publish()
        }
    }

    private func handleItemEnded() {
        if state.repeatMode == .one {
            restartCurrentItem()
            return
        }
        if state.currentIndex + 1 < state.queue.count {
            advanceIndex(by: 1)
        } else if state.repeatMode == .all {
            playFromTop()
        } else {
            state.isPlaying = false
            publish()
        }
    }

    private func publish() {
        guard let player else { return }
        let position = CMTimeGetSeconds(player.currentItem?.currentTime() ?? .zero)
        let duration = CMTimeGetSeconds(player.currentItem?.duration ?? .zero)
        state.positionMs = max(0, Int(position * 1000))
        state.durationMs = max(0, Int(duration.isFinite ? duration * 1000 : 0))
        state.isPlaying = player.timeControlStatus == .playing
        updateActiveLyricLine()
    }

    private func updateNowPlaying() {
        guard let song = state.queue[safe: state.currentIndex] else { return }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: song.title,
            MPMediaItemPropertyArtist: song.displayArtist,
            MPMediaItemPropertyAlbumTitle: song.album ?? "",
            MPNowPlayingInfoPropertyPlaybackRate: state.isPlaying ? 1.0 : 0.0,
        ]
        if let duration = song.duration { info[MPMediaItemPropertyPlaybackDuration] = duration }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }

    // MARK: - Lyrics

    private func loadLyrics() {
        lyricsTask?.cancel()
        guard let song = state.queue[safe: state.currentIndex],
              let client = ServerStore.shared.client else {
            lyrics = []; lyricsPlain = nil; return
        }
        lyricsLoading = true
        lyricsTask = Task { [weak self] in
            let text = try? await client.getLyricsForSong(songId: song.id, artist: song.artist, title: song.title)
            await MainActor.run {
                guard let self else { return }
                self.lyricsLoading = false
                guard let text, !text.isEmpty else {
                    self.lyrics = []; self.lyricsPlain = nil; return
                }
                let parsed = Self.parseLrc(text)
                self.lyrics = parsed
                self.lyricsPlain = parsed.isEmpty ? text : nil
            }
        }
    }

    static func parseLrc(_ text: String) -> [LrcLine] {
        var out: [LrcLine] = []
        let regex = try? NSRegularExpression(pattern: "\\[(\\d+):(\\d+)(?:[.:](\\d+))?\\]")
        for raw in text.split(separator: "\n", omittingEmptySubsequences: false) {
            let line = raw.trimmingCharacters(in: .whitespaces)
            if line.isEmpty { continue }
            // Navidrome structured format: "<ms>\t<value>"
            if let tab = line.firstIndex(of: "\t") {
                let prefix = line[line.startIndex..<tab]
                if !prefix.isEmpty, prefix.allSatisfy({ $0.isNumber }),
                   let ms = Int(prefix) {
                    out.append(LrcLine(timeMs: ms, text: String(line[line.index(after: tab)...])))
                    continue
                }
            }
            let nsLine = line as NSString
            let matches = regex?.matches(in: line, range: NSRange(location: 0, length: nsLine.length)) ?? []
            let content = regex?.stringByReplacingMatches(in: line, range: NSRange(location: 0, length: nsLine.length), withTemplate: "")
                .trimmingCharacters(in: .whitespaces) ?? line
            for m in matches {
                let mm = Int(nsLine.substring(with: m.range(at: 1))) ?? 0
                let ss = Int(nsLine.substring(with: m.range(at: 2))) ?? 0
                var fracMs = 0
                if m.numberOfRanges > 3, m.range(at: 3).location != NSNotFound {
                    let f = nsLine.substring(with: m.range(at: 3))
                    switch f.count {
                    case 1: fracMs = (Int(f) ?? 0) * 100
                    case 2: fracMs = (Int(f) ?? 0) * 10
                    case 3: fracMs = Int(f) ?? 0
                    default: break
                    }
                }
                out.append(LrcLine(timeMs: (mm * 60 + ss) * 1000 + fracMs, text: content))
            }
        }
        return out.sorted { $0.timeMs < $1.timeMs }
    }

    private func updateActiveLyricLine() {
        // Active-line highlighting is computed in the view from state.positionMs.
    }
}

extension Array {
    subscript(safe index: Int) -> Element? {
        indices.contains(index) ? self[index] : nil
    }
}