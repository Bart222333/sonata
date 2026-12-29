import SwiftUI

// MARK: - Mini player

struct MiniPlayerBar: View {
    @EnvironmentObject private var playback: PlaybackManager
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme
    let onExpand: () -> Void

    private var progress: CGFloat {
        guard playback.state.durationMs > 0 else { return 0 }
        return min(max(CGFloat(playback.state.positionMs) / CGFloat(playback.state.durationMs), 0), 1)
    }

    var body: some View {
        let p = theme.palette(for: colorScheme)
        if let song = playback.state.queue[safe: playback.state.currentIndex] {
            VStack(spacing: 0) {
                Button(action: onExpand) {
                    HStack(spacing: 12) {
                        CoverImage(
                            coverArtId: song.coverArtId,
                            size: 38,
                            cornerRadius: 10,
                            seedText: song.artFallbackSeed,
                            forcePlaceholder: !song.hasArtistMetadata
                        )
                        VStack(alignment: .leading, spacing: 2) {
                            Text(song.title)
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundStyle(p.textPrimary)
                                .lineLimit(1)
                            HStack(spacing: 4) {
                                Text(song.displayArtist.isEmpty ? "未知歌手" : song.displayArtist)
                                    .font(.system(size: 12))
                                    .foregroundStyle(p.textSecondary)
                                    .lineLimit(1)
                                if let badge = song.audioBadge {
                                    Text("· \(badge)")
                                        .font(.system(size: 10.5, weight: .semibold))
                                        .foregroundStyle(p.primary)
                                        .lineLimit(1)
                                }
                            }
                        }
                        Spacer()
                        Button {
                            playback.togglePlayPause()
                        } label: {
                            Image(systemName: playback.state.isPlaying ? "pause.fill" : "play.fill")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundStyle(p.onPrimary)
                                .frame(width: 34, height: 34)
                                .background(p.primary, in: Circle())
                        }
                        .buttonStyle(.plain)
                        Button {
                            playback.skipToNext()
                        } label: {
                            Image(systemName: "forward.fill")
                                .font(.system(size: 15))
                                .foregroundStyle(p.textSecondary)
                                .frame(width: 30, height: 34)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                }
                .buttonStyle(.plain)

                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(p.surface)
                        Capsule().fill(p.primary).frame(width: geo.size.width * progress)
                    }
                }
                .frame(height: 2.5)
                .padding(.horizontal, 16)
                .padding(.bottom, 5)
            }
            .background(p.surfaceHigh, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            .padding(.horizontal, 12)
            .padding(.vertical, 5)
            .background(p.background)
        }
    }
}

// MARK: - Full player

struct FullPlayerView: View {
    @EnvironmentObject private var playback: PlaybackManager
    let onDismiss: () -> Void

    @State private var showLyrics = false

    var body: some View {
        VStack(spacing: 0) {
            Capsule()
                .fill(Color.white.opacity(0.25))
                .frame(width: 36, height: 5)
                .padding(.top, 12)

            if let song = playback.state.queue[safe: playback.state.currentIndex] {
                Spacer()

                ZStack {
                    if showLyrics && (!playback.lyrics.isEmpty || playback.lyricsPlain != nil) {
                        LyricsListView(lines: playback.lyrics, plainText: playback.lyricsPlain,
                                       positionMs: playback.state.positionMs)
                    } else {
                        CoverImage(
                            coverArtId: song.coverArtId,
                            size: min(UIScreen.main.bounds.width * 0.82, 360),
                            cornerRadius: 16,
                            seedText: song.artFallbackSeed,
                            forcePlaceholder: !song.hasArtistMetadata
                        )
                        .shadow(color: .black.opacity(0.5), radius: 24, y: 12)
                    }
                }
                .frame(maxHeight: .infinity)

                HStack {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(song.title)
                            .font(.title3.weight(.bold))
                            .lineLimit(1)
                        Text(song.displayArtist)
                            .font(.subheadline)
                            .foregroundStyle(Color.sonataTextSecondary)
                            .lineLimit(1)
                    }
                    Spacer()
                    Button {
                        withAnimation { showLyrics.toggle() }
                    } label: {
                        Image(systemName: showLyrics ? "music.note" : "text.quote")
                            .font(.body)
                            .frame(width: 40, height: 40)
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 24)

                Slider(
                    value: Binding(
                        get: { Double(playback.state.positionMs) },
                        set: { playback.seek(toMs: Int($0)) }
                    ),
                    in: 0...Double(max(playback.state.durationMs, 1))
                )
                .padding(.horizontal, 20)

                HStack {
                    Text(formatMs(playback.state.positionMs))
                    Spacer()
                    Text(formatMs(playback.state.durationMs))
                }
                .font(.caption2)
                .foregroundStyle(Color.sonataTextSecondary)
                .padding(.horizontal, 26)

                HStack(spacing: 4) {
                    Button { playback.skipToPrevious() } label: {
                        Image(systemName: "backward.fill")
                            .font(.title2)
                            .frame(width: 52, height: 52)
                    }
                    Button { playback.togglePlayPause() } label: {
                        Image(systemName: playback.state.isPlaying ? "pause.circle.fill" : "play.circle.fill")
                            .font(.system(size: 72))
                    }
                    Button { playback.skipToNext() } label: {
                        Image(systemName: "forward.fill")
                            .font(.title2)
                            .frame(width: 52, height: 52)
                    }
                    Button { playback.cycleRepeat() } label: {
                        Image(systemName: playback.state.repeatMode == .one ? "repeat.1" : "repeat")
                            .frame(width: 52, height: 52)
                            .foregroundStyle(playback.state.repeatMode == .off ? Color.sonataTextSecondary : Color.sonataAccent)
                    }
                }
                .padding(.top, 10)

                Spacer().frame(height: 40)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(
            LinearGradient(
                colors: [Color.sonataSurfaceHigh, Color.sonataBackground],
                startPoint: .top, endPoint: .bottom
            )
            .ignoresSafeArea()
        )
    }
}

// MARK: - Lyrics

struct LyricsListView: View {
    let lines: [LrcLine]
    let plainText: String?
    let positionMs: Int

    private var activeIndex: Int {
        guard !lines.isEmpty else { return -1 }
        var idx = -1
        for (i, line) in lines.enumerated() where line.timeMs <= positionMs + 200 {
            idx = i
        }
        return idx
    }

    var body: some View {
        Group {
            if let plainText {
                ScrollView {
                    Text(plainText)
                        .font(.body)
                        .foregroundStyle(Color.sonataTextSecondary)
                        .multilineTextAlignment(.center)
                        .padding(24)
                }
            } else if lines.isEmpty {
                VStack(spacing: 10) {
                    ProgressView()
                    Text("歌词加载中…")
                        .font(.caption)
                        .foregroundStyle(Color.sonataTextSecondary)
                }
            } else {
                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(spacing: 14) {
                            ForEach(Array(lines.enumerated()), id: \.offset) { index, line in
                                Text(line.text.isEmpty ? "…" : line.text)
                                    .font(index == activeIndex ? .title3.weight(.semibold) : .body)
                                    .foregroundStyle(index == activeIndex ? Color.primary : Color.sonataTextSecondary.opacity(0.45))
                                    .multilineTextAlignment(.center)
                                    .id(index)
                                    .padding(.horizontal, 20)
                            }
                        }
                        .padding(.vertical, 120)
                        .onChange(of: activeIndex) { newIndex in
                            if newIndex >= 0 {
                                withAnimation { proxy.scrollTo(newIndex, anchor: .center) }
                            }
                        }
                    }
                    .onAppear {
                        if activeIndex >= 0 { proxy.scrollTo(activeIndex, anchor: .center) }
                    }
                }
            }
        }
    }
}