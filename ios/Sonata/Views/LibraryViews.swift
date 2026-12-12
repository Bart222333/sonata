import SwiftUI

// MARK: - Home

struct HomeView: View {
    @EnvironmentObject private var store: ServerStore
    @State private var recentlyAdded: [Album]?
    @State private var mostPlayed: [Album] = []
    @State private var errorText: String?

    var body: some View {
        NavigationStack {
            Group {
                if let errorText {
                    VStack(spacing: 12) {
                        Image(systemName: "wifi.exclamationmark")
                            .font(.largeTitle)
                            .foregroundStyle(Color.sonataTextSecondary)
                        Text("无法连接服务器")
                        Text(errorText).font(.caption).foregroundStyle(Color.sonataTextSecondary)
                        Button("重试") { Task { await load() } }
                            .buttonStyle(.bordered)
                    }
                } else if recentlyAdded == nil {
                    ProgressView()
                } else {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 20) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("你好")
                                    .font(.system(size: 28, weight: .bold))
                                if let server = store.activeServer {
                                    Text("已连接 \(server.name.isEmpty ? server.url : server.name)")
                                        .font(.caption)
                                        .foregroundStyle(Color.sonataTextSecondary)
                                }
                            }
                            .padding(.horizontal, 16)
                            .padding(.top, 12)

                            if !recentlyAdded!.isEmpty {
                                sectionHeader("最近添加")
                                albumRow(recentlyAdded!)
                            }
                            if !mostPlayed.isEmpty {
                                sectionHeader("常播放")
                                albumRow(mostPlayed)
                            }
                        }
                        .padding(.bottom, 24)
                    }
                }
            }
            .task { await load() }
            .refreshable { await load() }
            .navigationDestination(for: Album.self) { AlbumDetailView(album: $0) }
            .navigationDestination(for: Artist.self) { ArtistDetailView(artist: $0) }
        }
    }

    private func sectionHeader(_ title: String) -> some View {
        Text(title)
            .font(.title3.weight(.bold))
            .padding(.horizontal, 16)
    }

    private func albumRow(_ albums: [Album]) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(spacing: 12) {
                ForEach(albums) { album in
                    NavigationLink(value: album) {
                        AlbumCardView(album: album)
                            .frame(width: 140)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
        }
    }

    private func load() async {
        guard let client = store.client else { return }
        do {
            let recent = try await client.getAlbumList(type: "recent", size: 20)
            recentlyAdded = recent
            mostPlayed = (try? await client.getAlbumList(type: "frequent", size: 20)) ?? []
            errorText = nil
        } catch {
            if recentlyAdded == nil { errorText = error.localizedDescription }
        }
    }
}

// MARK: - Library

struct LibraryView: View {
    @EnvironmentObject private var store: ServerStore
    @State private var tab = 0
    @State private var albums: [Album]?
    @State private var artists: [Artist]?

    var body: some View {
        NavigationStack {
            Group {
                if albums == nil || (tab == 1 && artists == nil) {
                    ProgressView()
                } else if tab == 0 {
                    albumGrid
                } else {
                    artistList
                }
            }
            .navigationTitle("曲库")
            .task { await load() }
            .refreshable { await load() }
            .navigationDestination(for: Album.self) { AlbumDetailView(album: $0) }
            .navigationDestination(for: Artist.self) { ArtistDetailView(artist: $0) }
        }
    }

    private var albumGrid: some View {
        ScrollView {
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 130), spacing: 12)], spacing: 16) {
                ForEach(albums ?? []) { album in
                    NavigationLink(value: album) {
                        AlbumCardView(album: album)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(16)
        }
    }

    private var artistList: some View {
        List {
            ForEach(artists ?? []) { artist in
                NavigationLink(value: artist) {
                    ArtistRowView(artist: artist)
                }
                .listRowInsets(EdgeInsets())
                .listRowBackground(Color.clear)
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
    }

    private func load() async {
        guard let client = store.client else { return }
        async let a = try? client.getAlbumList(type: "alphabeticalByName", size: 500)
        async let b = try? client.getIndexes()
        albums = await a ?? []
        artists = await b ?? []
    }
}

// MARK: - Search

struct SearchView: View {
    @EnvironmentObject private var store: ServerStore
    @State private var query = ""
    @State private var result: SubsonicClient.SearchResult?
    @State private var searching = false

    var body: some View {
        NavigationStack {
            Group {
                if result == nil && !searching {
                    VStack(spacing: 8) {
                        Image(systemName: "magnifyingglass")
                            .font(.largeTitle)
                            .foregroundStyle(Color.sonataTextSecondary)
                        Text("搜索歌曲、专辑、艺术家…")
                            .font(.subheadline)
                            .foregroundStyle(Color.sonataTextSecondary)
                    }
                } else if searching {
                    ProgressView()
                } else {
                    List {
                        let r = result!
                        if !r.songs.isEmpty {
                            Section("歌曲") {
                                ForEach(Array(r.songs.enumerated()), id: \.element.id) { index, song in
                                    SongRowView(song: song, index: index) {
                                        PlaybackManager.shared.play(songs: r.songs, startIndex: index)
                                    }
                                }
                            }
                        }
                        if !r.albums.isEmpty {
                            Section("专辑") {
                                ScrollView(.horizontal, showsIndicators: false) {
                                    LazyHStack(spacing: 12) {
                                        ForEach(r.albums) { album in
                                            NavigationLink(value: album) {
                                                AlbumCardView(album: album).frame(width: 130)
                                            }
                                            .buttonStyle(.plain)
                                        }
                                    }
                                    .listRowInsets(EdgeInsets())
                                }
                                .frame(height: 190)
                                .listRowInsets(EdgeInsets())
                                .listRowBackground(Color.clear)
                            }
                        }
                        if !r.artists.isEmpty {
                            Section("艺术家") {
                                ForEach(r.artists) { artist in
                                    NavigationLink(value: artist) {
                                        ArtistRowView(artist: artist)
                                    }
                                    .listRowInsets(EdgeInsets())
                                    .listRowBackground(Color.clear)
                                }
                            }
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                }
            }
            .navigationTitle("搜索")
            .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always))
            .navigationDestination(for: Album.self) { AlbumDetailView(album: $0) }
            .navigationDestination(for: Artist.self) { ArtistDetailView(artist: $0) }
            .onChange(of: query) { newValue in
                Task { await runSearch(newValue) }
            }
        }
    }

    private func runSearch(_ q: String) async {
        let trimmed = q.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty, let client = store.client else {
            result = nil
            return
        }
        searching = true
        result = try? await client.search3(query: trimmed)
        searching = false
    }
}

// MARK: - Album detail

struct AlbumDetailView: View {
    @EnvironmentObject private var store: ServerStore
    let album: Album
    @State private var songs: [Song] = []
    @State private var loaded = false

    var body: some View {
        Group {
            if !loaded {
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    VStack(alignment: .leading, spacing: 0) {
                        HStack(alignment: .bottom, spacing: 16) {
                            CoverImage(
                                coverArtId: album.coverArtId,
                                size: 150,
                                cornerRadius: 12,
                                seedText: album.artFallbackSeed,
                                forcePlaceholder: !album.hasArtistMetadata
                            )
                            VStack(alignment: .leading, spacing: 6) {
                                Text(album.name)
                                    .font(.title2.weight(.bold))
                                    .lineLimit(2)
                                Text([album.artist, album.year].compactMap { $0 }.joined(separator: " · "))
                                    .font(.subheadline)
                                    .foregroundStyle(Color.sonataTextSecondary)
                                if let count = album.songCount {
                                    Text("\(count) 首 · \(SongRowView.formatDuration(songs.reduce(0) { $0 + ($1.duration ?? 0) }))")
                                        .font(.caption)
                                        .foregroundStyle(Color.sonataTextSecondary)
                                }
                                HStack(spacing: 10) {
                                    Button {
                                        if !songs.isEmpty { PlaybackManager.shared.play(songs: songs) }
                                    } label: {
                                        Label("播放", systemImage: "play.fill")
                                            .font(.subheadline.weight(.semibold))
                                            .padding(.horizontal, 18)
                                            .padding(.vertical, 9)
                                    }
                                    .background(Color.sonataAccent, in: Capsule())
                                    .foregroundStyle(.black)

                                    Button {
                                        if !songs.isEmpty {
                                            PlaybackManager.shared.play(songs: songs.shuffled())
                                        }
                                    } label: {
                                        Label("随机", systemImage: "shuffle")
                                            .font(.subheadline.weight(.semibold))
                                            .padding(.horizontal, 18)
                                            .padding(.vertical, 9)
                                    }
                                    .background(Color.sonataSurfaceHigh, in: Capsule())
                                }
                                .padding(.top, 4)
                            }
                            Spacer()
                        }
                        .padding(20)

                        ForEach(Array(songs.enumerated()), id: \.element.id) { index, song in
                            SongRowView(song: song, index: index) {
                                PlaybackManager.shared.play(songs: songs, startIndex: index)
                            }
                        }
                    }
                }
                .background(
                    LinearGradient(
                        colors: [Color.sonataAccent.opacity(0.18), Color.sonataBackground],
                        startPoint: .top, endPoint: .center
                    )
                    .ignoresSafeArea()
                )
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .task { await load() }
    }

    private func load() async {
        guard let client = store.client else { return }
        if let (_, fetched) = try? await client.getAlbum(id: album.id) {
            self.songs = fetched
        }
        loaded = true
    }
}

// MARK: - Artist detail

struct ArtistDetailView: View {
    @EnvironmentObject private var store: ServerStore
    let artist: Artist
    @State private var albums: [Album]?

    var body: some View {
        Group {
            if let albums {
                ScrollView {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 130), spacing: 12)], spacing: 16) {
                        ForEach(albums) { album in
                            NavigationLink(value: album) {
                                AlbumCardView(album: album)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(16)
                }
            } else {
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .navigationTitle(artist.name)
        .navigationBarTitleDisplayMode(.inline)
        .task { await load() }
    }

    private func load() async {
        guard let client = store.client else { return }
        let all = (try? await client.getAlbumList(type: "alphabeticalByName", size: 1000)) ?? []
        albums = all.filter { $0.artistId == artist.id || $0.artist == artist.name }
    }
}