import SwiftUI

// MARK: - Home

struct HomeView: View {
    @EnvironmentObject private var store: ServerStore
    @State private var starredSongs: [Song] = []
    @State private var discoverSongs: [Song]?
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
                } else if discoverSongs == nil {
                    ProgressView()
                } else {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 0) {
                            // 紧凑单行顶栏
                            HStack(spacing: 8) {
                                Text("Sonata")
                                    .font(.system(size: 20, weight: .semibold))
                                Circle()
                                    .fill(Color.sonataAccent)
                                    .frame(width: 6, height: 6)
                                if let server = store.activeServer {
                                    Text(server.name.isEmpty ? server.url : server.name)
                                        .font(.system(size: 12.5))
                                        .foregroundStyle(Color.sonataTextSecondary.opacity(0.85))
                                        .lineLimit(1)
                                }
                                Spacer()
                                Button {
                                    store.setActive(nil)
                                } label: {
                                    Image(systemName: "gearshape")
                                        .font(.system(size: 16))
                                        .foregroundStyle(Color.sonataTextSecondary)
                                        .frame(width: 34, height: 34)
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)

                            Divider().overlay(Color.white.opacity(0.08))

                            // 双格快捷入口：随机漫游 + 红心精选
                            HStack(spacing: 8) {
                                Button {
                                    Task { await playRandom() }
                                } label: {
                                    VStack(alignment: .leading, spacing: 3) {
                                        HStack(spacing: 6) {
                                            Image(systemName: "shuffle")
                                                .font(.system(size: 13, weight: .semibold))
                                                .foregroundStyle(Color.sonataAccent)
                                            Text("随机漫游")
                                                .font(.system(size: 13.5, weight: .semibold))
                                                .foregroundStyle(.primary)
                                        }
                                        Text("原音直出 · 立即播放")
                                            .font(.system(size: 11))
                                            .foregroundStyle(Color.sonataAccent.opacity(0.85))
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 10)
                                    .background(Color.sonataAccent.opacity(0.14), in: RoundedRectangle(cornerRadius: 12))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 12)
                                            .stroke(Color.sonataAccent.opacity(0.35), lineWidth: 0.8)
                                    )
                                }
                                .buttonStyle(.plain)

                                Button {
                                    if !starredSongs.isEmpty {
                                        PlaybackManager.shared.play(songs: starredSongs)
                                    }
                                } label: {
                                    VStack(alignment: .leading, spacing: 3) {
                                        HStack(spacing: 6) {
                                            Image(systemName: "heart.fill")
                                                .font(.system(size: 13))
                                                .foregroundStyle(Color.sonataAccent)
                                            Text("红心精选")
                                                .font(.system(size: 13.5, weight: .semibold))
                                                .foregroundStyle(.primary)
                                        }
                                        Text(starredSongs.isEmpty ? "暂无收藏歌曲" : "\(starredSongs.count) 首已收藏")
                                            .font(.system(size: 11))
                                            .foregroundStyle(Color.sonataTextSecondary)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 10)
                                    .background(Color.sonataSurface, in: RoundedRectangle(cornerRadius: 12))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 12)
                                            .stroke(Color.white.opacity(0.08), lineWidth: 0.8)
                                    )
                                }
                                .buttonStyle(.plain)
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)

                            // 红心单曲
                            if !starredSongs.isEmpty {
                                SectionHeaderView(title: "红心单曲", subtitle: "\(starredSongs.count) 首")
                                let topStarred = Array(starredSongs.prefix(10))
                                ForEach(Array(topStarred.enumerated()), id: \.offset) { idx, song in
                                    SongRowView(song: song, showAlbum: false) {
                                        PlaybackManager.shared.play(songs: starredSongs, startIndex: idx)
                                    }
                                }
                            }

                            // 随选单曲（仅显示歌曲名与歌手，支持一键换一批）
                            if let feed = discoverSongs, !feed.isEmpty {
                                HStack {
                                    HStack(spacing: 8) {
                                        RoundedRectangle(cornerRadius: 2)
                                            .fill(Color.sonataAccent)
                                            .frame(width: 3, height: 14)
                                        Text("随选单曲")
                                            .font(.system(size: 15, weight: .semibold))
                                    }
                                    Spacer()
                                    Button("换一批") {
                                        Task { await refreshDiscover() }
                                    }
                                    .font(.system(size: 13, weight: .medium))
                                    .foregroundStyle(Color.sonataAccent)
                                }
                                .padding(.horizontal, 16)
                                .padding(.top, starredSongs.isEmpty ? 6 : 16)
                                .padding(.bottom, 8)

                                ForEach(Array(feed.enumerated()), id: \.offset) { idx, song in
                                    SongRowView(song: song, showAlbum: false) {
                                        PlaybackManager.shared.play(songs: feed, startIndex: idx)
                                    }
                                }
                            }
                        }
                        .padding(.bottom, 24)
                    }
                    .background(Color.sonataBackground)
                }
            }
            .toolbar(.hidden, for: .navigationBar)
            .task { await load() }
            .refreshable { await load() }
            .navigationDestination(for: Album.self) { AlbumDetailView(album: $0) }
            .navigationDestination(for: Artist.self) { ArtistDetailView(artist: $0) }
            .navigationDestination(for: FolderDestination.self) { FolderDetailView(folder: $0) }
            .navigationDestination(for: Playlist.self) { PlaylistDetailView(playlist: $0) }
        }
    }

    private func load() async {
        guard let client = store.client else { return }
        do {
            let random = try await client.getRandomSongs(size: 30)
            discoverSongs = random
            starredSongs = (try? await client.getStarredSongs()) ?? []
            errorText = nil
        } catch {
            if discoverSongs == nil { errorText = error.localizedDescription }
        }
    }

    private func refreshDiscover() async {
        guard let client = store.client else { return }
        if let next = try? await client.getRandomSongs(size: 30), !next.isEmpty {
            discoverSongs = next
        }
    }

    private func playRandom() async {
        guard let client = store.client else { return }
        if let songs = try? await client.getRandomSongs(size: 50), !songs.isEmpty {
            PlaybackManager.shared.play(songs: songs)
        }
    }
}

// MARK: - Library (歌手 / 文件夹 / 歌单 / 专辑)

struct LibraryView: View {
    @EnvironmentObject private var store: ServerStore
    @State private var tab = 0
    @State private var artists: [Artist]?
    @State private var folders: [Artist]?
    @State private var playlists: [Playlist]?
    @State private var albums: [Album]?
    @State private var showCreatePlaylist = false
    @State private var newPlaylistName = ""

    private var countText: String {
        switch tab {
        case 0: return artists.map { "\($0.count) 位" } ?? ""
        case 1: return folders.map { "\($0.count) 个" } ?? ""
        case 2: return playlists.map { "\($0.count) 个" } ?? ""
        default: return albums.map { "\($0.count) 张" } ?? ""
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // 紧凑 4 Tab 顶栏
                HStack {
                    HStack(spacing: 18) {
                        tabButton("歌手", index: 0)
                        tabButton("文件夹", index: 1)
                        tabButton("歌单", index: 2)
                        tabButton("专辑", index: 3)
                    }
                    Spacer()
                    if !countText.isEmpty {
                        Text(countText)
                            .font(.system(size: 12))
                            .foregroundStyle(Color.sonataTextSecondary.opacity(0.8))
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)

                Divider().overlay(Color.white.opacity(0.08))

                Group {
                    if (tab == 0 && artists == nil) ||
                        (tab == 1 && folders == nil) ||
                        (tab == 2 && playlists == nil) ||
                        (tab == 3 && albums == nil) {
                        ProgressView()
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else if tab == 0 {
                        ScrollView {
                            LazyVStack(spacing: 0) {
                                ForEach(artists ?? []) { artist in
                                    NavigationLink(value: artist) {
                                        ArtistRowView(artist: artist)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.bottom, 24)
                        }
                    } else if tab == 1 {
                        ScrollView {
                            LazyVStack(spacing: 0) {
                                ForEach(folders ?? []) { folder in
                                    NavigationLink(value: FolderDestination(id: folder.id, name: folder.name)) {
                                        ArtistRowView(artist: Artist(id: folder.id, name: folder.name, coverArtId: nil, albumCount: nil))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.bottom, 24)
                        }
                    } else if tab == 2 {
                        playlistList
                    } else {
                        ScrollView {
                            LazyVStack(spacing: 0) {
                                ForEach(albums ?? []) { album in
                                    NavigationLink(value: album) {
                                        HiFiAlbumRowView(album: album)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.bottom, 24)
                        }
                    }
                }
                .background(Color.sonataBackground)
            }
            .background(Color.sonataBackground)
            .toolbar(.hidden, for: .navigationBar)
            .task { await load() }
            .refreshable { await load() }
            .navigationDestination(for: Album.self) { AlbumDetailView(album: $0) }
            .navigationDestination(for: Artist.self) { ArtistDetailView(artist: $0) }
            .navigationDestination(for: FolderDestination.self) { FolderDetailView(folder: $0) }
            .navigationDestination(for: Playlist.self) { PlaylistDetailView(playlist: $0) }
            .alert("新建歌单", isPresented: $showCreatePlaylist) {
                TextField("歌单名称", text: $newPlaylistName)
                Button("取消", role: .cancel) {}
                Button("创建") {
                    let name = newPlaylistName.trimmingCharacters(in: .whitespacesAndNewlines)
                    guard !name.isEmpty else { return }
                    Task {
                        if let client = store.client {
                            try? await client.createPlaylist(name: name)
                            playlists = (try? await client.getPlaylists()) ?? []
                        }
                    }
                }
            }
        }
    }

    private func tabButton(_ title: String, index: Int) -> some View {
        Button {
            tab = index
        } label: {
            VStack(spacing: 4) {
                Text(title)
                    .font(.system(size: 15, weight: tab == index ? .semibold : .regular))
                    .foregroundStyle(tab == index ? Color.sonataAccent : Color.sonataTextSecondary)
                RoundedRectangle(cornerRadius: 1)
                    .fill(Color.sonataAccent)
                    .frame(width: tab == index ? 20 : 0, height: 2)
            }
        }
        .buttonStyle(.plain)
    }

    private var playlistList: some View {
        ScrollView {
            LazyVStack(spacing: 0) {
                HStack {
                    Text("我的歌单")
                        .font(.system(size: 14, weight: .semibold))
                    Spacer()
                    Button {
                        newPlaylistName = ""
                        showCreatePlaylist = true
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "plus")
                                .font(.system(size: 12, weight: .semibold))
                            Text("新建歌单")
                                .font(.system(size: 12, weight: .medium))
                        }
                        .foregroundStyle(Color.sonataAccent)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(Color.sonataAccent.opacity(0.14), in: RoundedRectangle(cornerRadius: 8))
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)

                ForEach(playlists ?? []) { pl in
                    NavigationLink(value: pl) {
                        VStack(spacing: 0) {
                            HStack {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(pl.name)
                                        .font(.system(size: 15.5, weight: .medium))
                                        .foregroundStyle(.primary)
                                        .lineLimit(1)
                                    let meta = [
                                        pl.songCount.map { "\($0) 首" },
                                        pl.duration.flatMap { $0 > 0 ? SongRowView.formatDuration($0) : nil }
                                    ].compactMap { $0 }.joined(separator: " · ")
                                    if !meta.isEmpty {
                                        Text(meta)
                                            .font(.system(size: 13))
                                            .foregroundStyle(Color.sonataTextSecondary.opacity(0.85))
                                    }
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.system(size: 12))
                                    .foregroundStyle(Color.sonataTextSecondary.opacity(0.55))
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)
                            Divider().overlay(Color.white.opacity(0.08)).padding(.horizontal, 16)
                        }
                    }
                    .buttonStyle(.plain)
                    .contextMenu {
                        Button(role: .destructive) {
                            Task {
                                if let client = store.client {
                                    try? await client.deletePlaylist(id: pl.id)
                                    playlists = (try? await client.getPlaylists()) ?? []
                                }
                            }
                        } label: {
                            Label("删除歌单", systemImage: "trash")
                        }
                    }
                }
            }
            .padding(.bottom, 24)
        }
    }

    private func load() async {
        guard let client = store.client else { return }
        async let id3 = try? client.getArtists()
        async let dirs = try? client.getIndexes()
        async let pls = try? client.getPlaylists()
        async let albs = try? client.getAlbumList(type: "alphabeticalByName", size: 500)

        let dirList = await dirs ?? []
        let id3List = await id3 ?? []
        artists = id3List.isEmpty ? dirList : id3List
        folders = dirList
        playlists = await pls ?? []
        albums = await albs ?? []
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
                        Text("搜索歌曲、专辑、歌手…")
                            .font(.subheadline)
                            .foregroundStyle(Color.sonataTextSecondary)
                    }
                } else if searching {
                    ProgressView()
                } else {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 0) {
                            let r = result!
                            if !r.songs.isEmpty {
                                SectionHeaderView(title: "歌曲", subtitle: "\(r.songs.count) 首")
                                ForEach(Array(r.songs.enumerated()), id: \.offset) { index, song in
                                    SongRowView(song: song, showAlbum: false) {
                                        PlaybackManager.shared.play(songs: r.songs, startIndex: index)
                                    }
                                }
                            }
                            if !r.albums.isEmpty {
                                SectionHeaderView(title: "专辑", subtitle: "\(r.albums.count) 张")
                                    .padding(.top, 10)
                                ForEach(r.albums) { album in
                                    NavigationLink(value: album) {
                                        HiFiAlbumRowView(album: album)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            if !r.artists.isEmpty {
                                SectionHeaderView(title: "歌手", subtitle: "\(r.artists.count) 位")
                                    .padding(.top, 10)
                                ForEach(r.artists) { artist in
                                    NavigationLink(value: artist) {
                                        ArtistRowView(artist: artist)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                        .padding(.bottom, 24)
                    }
                    .background(Color.sonataBackground)
                }
            }
            .navigationTitle("搜索")
            .navigationBarTitleDisplayMode(.inline)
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

// MARK: - Album Detail (紧凑横排顶栏)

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
                    LazyVStack(alignment: .leading, spacing: 0) {
                        VStack(alignment: .leading, spacing: 14) {
                            HStack(spacing: 14) {
                                CoverImage(
                                    coverArtId: album.coverArtId,
                                    size: 88,
                                    cornerRadius: 10,
                                    seedText: album.artFallbackSeed,
                                    forcePlaceholder: !album.hasArtistMetadata
                                )
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(album.name)
                                        .font(.system(size: 18, weight: .bold))
                                        .lineLimit(2)
                                    let sub = [album.artist, album.year].compactMap { $0 }.joined(separator: " · ")
                                    if !sub.isEmpty {
                                        Text(sub)
                                            .font(.system(size: 13))
                                            .foregroundStyle(Color.sonataTextSecondary)
                                            .lineLimit(1)
                                    }
                                    HStack(spacing: 6) {
                                        Text("\(songs.count) 首 · \(SongRowView.formatDuration(songs.reduce(0) { $0 + ($1.duration ?? 0) }))")
                                            .font(.system(size: 12))
                                            .foregroundStyle(Color.sonataTextSecondary.opacity(0.85))
                                        if let badge = songs.compactMap(\.audioBadge).first {
                                            Text(badge)
                                                .font(.system(size: 10, weight: .semibold))
                                                .foregroundStyle(Color.sonataAccent)
                                                .padding(.horizontal, 5)
                                                .padding(.vertical, 1.5)
                                                .background(Color.sonataAccent.opacity(0.14), in: RoundedRectangle(cornerRadius: 4))
                                        }
                                    }
                                }
                                Spacer()
                            }

                            HStack(spacing: 10) {
                                Button {
                                    if !songs.isEmpty { PlaybackManager.shared.play(songs: songs) }
                                } label: {
                                    Label("播放全部", systemImage: "play.fill")
                                        .font(.system(size: 13.5, weight: .semibold))
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                }
                                .background(Color.sonataAccent, in: RoundedRectangle(cornerRadius: 10))
                                .foregroundStyle(.black)

                                Button {
                                    if !songs.isEmpty { PlaybackManager.shared.play(songs: songs.shuffled()) }
                                } label: {
                                    Label("随机播放", systemImage: "shuffle")
                                        .font(.system(size: 13.5, weight: .medium))
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                }
                                .background(Color.sonataSurfaceHigh, in: RoundedRectangle(cornerRadius: 10))
                            }
                        }
                        .padding(16)

                        Divider().overlay(Color.white.opacity(0.08))

                        ForEach(Array(songs.enumerated()), id: \.offset) { index, song in
                            SongRowView(song: song, index: index, showAlbum: false) {
                                PlaybackManager.shared.play(songs: songs, startIndex: index)
                            }
                        }
                    }
                    .padding(.bottom, 40)
                }
                .background(Color.sonataBackground)
            }
        }
        .navigationTitle("专辑")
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

// MARK: - Artist Detail (默认汇总全部歌曲，支持切换专辑)

struct ArtistDetailView: View {
    @EnvironmentObject private var store: ServerStore
    let artist: Artist
    @State private var albums: [Album] = []
    @State private var allSongs: [Song] = []
    @State private var loaded = false
    @State private var subTab = 0

    var body: some View {
        Group {
            if !loaded {
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 0) {
                        VStack(alignment: .leading, spacing: 12) {
                            Text(artist.name)
                                .font(.system(size: 22, weight: .bold))
                                .lineLimit(2)
                            Text("\(allSongs.count) 首歌曲 · \(albums.count) 张专辑 · \(SongRowView.formatDuration(allSongs.reduce(0) { $0 + ($1.duration ?? 0) }))")
                                .font(.system(size: 13))
                                .foregroundStyle(Color.sonataTextSecondary.opacity(0.85))

                            HStack(spacing: 10) {
                                Button {
                                    if !allSongs.isEmpty { PlaybackManager.shared.play(songs: allSongs) }
                                } label: {
                                    Label("播放全部", systemImage: "play.fill")
                                        .font(.system(size: 13.5, weight: .semibold))
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                }
                                .background(Color.sonataAccent, in: RoundedRectangle(cornerRadius: 10))
                                .foregroundStyle(.black)

                                Button {
                                    if !allSongs.isEmpty { PlaybackManager.shared.play(songs: allSongs.shuffled()) }
                                } label: {
                                    Label("随机播放", systemImage: "shuffle")
                                        .font(.system(size: 13.5, weight: .medium))
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                }
                                .background(Color.sonataSurfaceHigh, in: RoundedRectangle(cornerRadius: 10))
                            }

                            HStack(spacing: 20) {
                                subTabButton("全部歌曲 (\(allSongs.count))", index: 0)
                                subTabButton("专辑 (\(albums.count))", index: 1)
                            }
                            .padding(.top, 4)
                        }
                        .padding(16)

                        Divider().overlay(Color.white.opacity(0.08))

                        if subTab == 0 {
                            ForEach(Array(allSongs.enumerated()), id: \.offset) { index, song in
                                SongRowView(song: song, index: index, showAlbum: false) {
                                    PlaybackManager.shared.play(songs: allSongs, startIndex: index)
                                }
                            }
                        } else {
                            ForEach(albums) { album in
                                NavigationLink(value: album) {
                                    HiFiAlbumRowView(album: album)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    .padding(.bottom, 40)
                }
                .background(Color.sonataBackground)
            }
        }
        .navigationTitle("歌手")
        .navigationBarTitleDisplayMode(.inline)
        .task { await load() }
    }

    private func subTabButton(_ title: String, index: Int) -> some View {
        Button {
            subTab = index
        } label: {
            VStack(spacing: 4) {
                Text(title)
                    .font(.system(size: 14, weight: subTab == index ? .semibold : .regular))
                    .foregroundStyle(subTab == index ? Color.sonataAccent : Color.sonataTextSecondary)
                RoundedRectangle(cornerRadius: 1)
                    .fill(Color.sonataAccent)
                    .frame(width: subTab == index ? 24 : 0, height: 2)
            }
        }
        .buttonStyle(.plain)
    }

    private func load() async {
        guard let client = store.client else { return }
        var resolvedAlbums: [Album] = []
        if let (_, fetched) = try? await client.getArtist(id: artist.id) {
            resolvedAlbums = fetched
        } else {
            let all = (try? await client.getAlbumList(type: "alphabeticalByName", size: 1000)) ?? []
            resolvedAlbums = all.filter { $0.artistId == artist.id || $0.artist == artist.name }
        }
        albums = resolvedAlbums

        var merged: [Song] = []
        for alb in resolvedAlbums {
            if let (_, s) = try? await client.getAlbum(id: alb.id) {
                merged.append(contentsOf: s)
            }
        }
        if merged.isEmpty, let (_, entries) = try? await client.getMusicDirectory(id: artist.id) {
            merged = entries.compactMap(\.song)
        }
        allSongs = merged
        loaded = true
    }
}

// MARK: - Folder Detail (1:1 映射 NAS 文件夹)

struct FolderDetailView: View {
    @EnvironmentObject private var store: ServerStore
    let folder: FolderDestination
    @State private var folderName: String = ""
    @State private var entries: [MusicFolderEntry] = []
    @State private var loaded = false

    private var subDirs: [MusicFolderEntry] { entries.filter(\.isDir) }
    private var songs: [Song] { entries.compactMap(\.song) }

    var body: some View {
        Group {
            if !loaded {
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 0) {
                        VStack(alignment: .leading, spacing: 12) {
                            Text(folderName.isEmpty ? folder.name : folderName)
                                .font(.system(size: 22, weight: .bold))
                                .lineLimit(2)
                            Text("\(songs.count) 首歌曲 · \(SongRowView.formatDuration(songs.reduce(0) { $0 + ($1.duration ?? 0) }))")
                                .font(.system(size: 13))
                                .foregroundStyle(Color.sonataTextSecondary.opacity(0.85))

                            if !songs.isEmpty {
                                HStack(spacing: 10) {
                                    Button {
                                        PlaybackManager.shared.play(songs: songs)
                                    } label: {
                                        Label("播放全部", systemImage: "play.fill")
                                            .font(.system(size: 13.5, weight: .semibold))
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 9)
                                    }
                                    .background(Color.sonataAccent, in: RoundedRectangle(cornerRadius: 10))
                                    .foregroundStyle(.black)

                                    Button {
                                        PlaybackManager.shared.play(songs: songs.shuffled())
                                    } label: {
                                        Label("随机播放", systemImage: "shuffle")
                                            .font(.system(size: 13.5, weight: .medium))
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 9)
                                    }
                                    .background(Color.sonataSurfaceHigh, in: RoundedRectangle(cornerRadius: 10))
                                }
                            }
                        }
                        .padding(16)

                        Divider().overlay(Color.white.opacity(0.08))

                        ForEach(subDirs) { dir in
                            NavigationLink(value: FolderDestination(id: dir.id, name: dir.name)) {
                                VStack(spacing: 0) {
                                    HStack(spacing: 12) {
                                        Image(systemName: "folder.fill")
                                            .foregroundStyle(Color.sonataAccent)
                                        Text(dir.name)
                                            .font(.system(size: 15.5, weight: .medium))
                                            .foregroundStyle(.primary)
                                            .lineLimit(1)
                                        Spacer()
                                        Image(systemName: "chevron.right")
                                            .font(.system(size: 12))
                                            .foregroundStyle(Color.sonataTextSecondary.opacity(0.55))
                                    }
                                    .padding(.horizontal, 16)
                                    .padding(.vertical, 13)
                                    Divider().overlay(Color.white.opacity(0.08)).padding(.horizontal, 16)
                                }
                            }
                            .buttonStyle(.plain)
                        }

                        ForEach(Array(songs.enumerated()), id: \.offset) { index, song in
                            SongRowView(song: song, index: index, showAlbum: false) {
                                PlaybackManager.shared.play(songs: songs, startIndex: index)
                            }
                        }
                    }
                    .padding(.bottom, 40)
                }
                .background(Color.sonataBackground)
            }
        }
        .navigationTitle("文件夹")
        .navigationBarTitleDisplayMode(.inline)
        .task { await load() }
    }

    private func load() async {
        guard let client = store.client else { return }
        if let (name, list) = try? await client.getMusicDirectory(id: folder.id) {
            folderName = name
            entries = list
        }
        loaded = true
    }
}

// MARK: - Playlist Detail

struct PlaylistDetailView: View {
    @EnvironmentObject private var store: ServerStore
    let playlist: Playlist
    @State private var songs: [Song] = []
    @State private var loaded = false

    var body: some View {
        Group {
            if !loaded {
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 0) {
                        VStack(alignment: .leading, spacing: 12) {
                            Text(playlist.name)
                                .font(.system(size: 22, weight: .bold))
                                .lineLimit(2)
                            Text("\(songs.count) 首 · \(SongRowView.formatDuration(songs.reduce(0) { $0 + ($1.duration ?? 0) }))")
                                .font(.system(size: 13))
                                .foregroundStyle(Color.sonataTextSecondary.opacity(0.85))

                            if !songs.isEmpty {
                                HStack(spacing: 10) {
                                    Button {
                                        PlaybackManager.shared.play(songs: songs)
                                    } label: {
                                        Label("播放全部", systemImage: "play.fill")
                                            .font(.system(size: 13.5, weight: .semibold))
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 9)
                                    }
                                    .background(Color.sonataAccent, in: RoundedRectangle(cornerRadius: 10))
                                    .foregroundStyle(.black)

                                    Button {
                                        PlaybackManager.shared.play(songs: songs.shuffled())
                                    } label: {
                                        Label("随机播放", systemImage: "shuffle")
                                            .font(.system(size: 13.5, weight: .medium))
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 9)
                                    }
                                    .background(Color.sonataSurfaceHigh, in: RoundedRectangle(cornerRadius: 10))
                                }
                            }
                        }
                        .padding(16)

                        Divider().overlay(Color.white.opacity(0.08))

                        ForEach(Array(songs.enumerated()), id: \.offset) { index, song in
                            SongRowView(song: song, index: index, showAlbum: false) {
                                PlaybackManager.shared.play(songs: songs, startIndex: index)
                            }
                        }
                    }
                    .padding(.bottom, 40)
                }
                .background(Color.sonataBackground)
            }
        }
        .navigationTitle("歌单")
        .navigationBarTitleDisplayMode(.inline)
        .task { await load() }
    }

    private func load() async {
        guard let client = store.client else { return }
        if let (_, fetched) = try? await client.getPlaylist(id: playlist.id) {
            songs = fetched
        }
        loaded = true
    }
}
