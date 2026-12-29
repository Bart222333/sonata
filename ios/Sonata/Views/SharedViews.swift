import SwiftUI

// MARK: - Shared components

struct CoverImage: View {
    let coverArtId: String?
    var size: CGFloat = 140
    var cornerRadius: CGFloat = 10
    var seedText: String = ""
    var forcePlaceholder: Bool = false

    var body: some View {
        Group {
            if !forcePlaceholder, let coverArtId, !coverArtId.isEmpty, let client = ServerStore.shared.client {
                AsyncImage(url: client.coverArtURL(coverId: coverArtId)) { phase in
                    switch phase {
                    case .success(let image): image.resizable().aspectRatio(contentMode: .fill)
                    case .empty, .failure: PlaceholderCover(seedText: seedText, cornerRadius: 0)
                    @unknown default: PlaceholderCover(seedText: seedText, cornerRadius: 0)
                    }
                }
            } else {
                PlaceholderCover(seedText: seedText, cornerRadius: 0)
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }
}

struct AlbumCardView: View {
    let album: Album
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            CoverImage(
                coverArtId: album.coverArtId,
                size: 140,
                cornerRadius: 8,
                seedText: album.artFallbackSeed,
                forcePlaceholder: !album.hasArtistMetadata
            )
            .aspectRatio(1, contentMode: .fit)

            Text(album.name)
                .font(.subheadline.weight(.medium))
                .lineLimit(1)
            Text(album.artist ?? "")
                .font(.caption)
                .foregroundStyle(Color.sonataTextSecondary)
                .lineLimit(1)
        }
    }
}

struct SectionHeaderView: View {
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme
    let title: String
    var subtitle: String? = nil

    var body: some View {
        let p = theme.palette(for: colorScheme)
        HStack {
            Text(title)
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(p.textPrimary)
            Spacer()
            if let subtitle, !subtitle.isEmpty {
                Text(subtitle)
                    .font(.system(size: 12))
                    .foregroundStyle(p.textSecondary)
            }
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 10)
    }
}

struct HiFiAlbumRowView: View {
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme
    let album: Album

    var body: some View {
        let p = theme.palette(for: colorScheme)
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                Text(album.name)
                    .font(.system(size: 15.5, weight: .medium))
                    .foregroundStyle(p.textPrimary)
                    .lineLimit(1)
                let meta = [
                    album.artist?.isEmpty == false ? album.artist : nil,
                    album.year?.isEmpty == false ? album.year : nil,
                    album.songCount.flatMap { $0 > 0 ? "\($0) 首" : nil }
                ].compactMap { $0 }.joined(separator: " · ")
                if !meta.isEmpty {
                    Text(meta)
                        .font(.system(size: 13))
                        .foregroundStyle(p.textSecondary)
                        .lineLimit(1)
                }
            }
            Spacer()
            if let duration = album.duration, duration > 0 {
                Text(SongRowView.formatDuration(duration))
                    .font(.system(size: 12))
                    .foregroundStyle(p.textSecondary)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(p.surfaceLow, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .padding(.horizontal, 14)
        .padding(.vertical, 3)
    }
}

struct ArtistRowView: View {
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme
    let artist: Artist

    var body: some View {
        let p = theme.palette(for: colorScheme)
        HStack(spacing: 10) {
            Text(artist.name)
                .font(.system(size: 15.5, weight: .medium))
                .foregroundStyle(p.textPrimary)
                .lineLimit(1)
            Spacer()
            if let count = artist.albumCount, count > 0 {
                Text("\(count) 张专辑")
                    .font(.system(size: 12.5))
                    .foregroundStyle(p.textSecondary)
            }
            Image(systemName: "chevron.right")
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(p.textSecondary.opacity(0.65))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 13)
        .background(p.surfaceLow, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .padding(.horizontal, 14)
        .padding(.vertical, 3)
    }
}

struct SongRowView: View {
    @EnvironmentObject private var playback: PlaybackManager
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme
    let song: Song
    var index: Int? = nil
    var showAlbum: Bool = false
    var onTap: () -> Void

    private var isCurrent: Bool {
        playback.state.queue[safe: playback.state.currentIndex]?.id == song.id
    }

    var body: some View {
        let p = theme.palette(for: colorScheme)
        Button(action: onTap) {
            HStack(spacing: 10) {
                if let index {
                    Text(isCurrent ? "▶" : "\(index + 1)")
                        .font(.system(size: 13, weight: isCurrent ? .bold : .medium))
                        .foregroundStyle(isCurrent ? p.primary : p.textSecondary)
                        .frame(width: 24, alignment: .leading)
                }
                VStack(alignment: .leading, spacing: 2.5) {
                    Text(song.title)
                        .font(.system(size: 15.5, weight: isCurrent ? .semibold : .medium))
                        .foregroundStyle(isCurrent ? p.primary : p.textPrimary)
                        .lineLimit(1)
                    let sub: String = {
                        if showAlbum {
                            return [
                                song.displayArtist.isEmpty ? nil : song.displayArtist,
                                song.album?.isEmpty == false ? song.album : nil
                            ].compactMap { $0 }.joined(separator: " · ")
                        } else {
                            return song.displayArtist
                        }
                    }()
                    if !sub.isEmpty {
                        Text(sub)
                            .font(.system(size: 13))
                            .foregroundStyle(p.textSecondary)
                            .lineLimit(1)
                    }
                }
                Spacer()
                if let badge = song.audioBadge {
                    Text(badge)
                        .font(.system(size: 10, weight: .semibold))
                        .foregroundStyle(p.primary)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(p.primary.opacity(0.14), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                }
                if let duration = song.duration {
                    Text(Self.formatDuration(duration))
                        .font(.system(size: 12))
                        .foregroundStyle(p.textSecondary)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 11)
            .background(
                (isCurrent ? p.surfaceHigh : p.surfaceLow),
                in: RoundedRectangle(cornerRadius: 16, style: .continuous)
            )
            .padding(.horizontal, 14)
            .padding(.vertical, 3)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    static func formatDuration(_ seconds: Int) -> String {
        let h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%d:%02d", m, s)
    }
}

// MARK: - 主题与服务器设置 Sheet

struct ThemeSettingsSheet: View {
    @EnvironmentObject private var store: ServerStore
    @EnvironmentObject private var theme: ThemeManager
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    @State private var checkingUpdate = false
    @State private var updateMessage: String?
    @State private var downloadURL: URL?

    private let releasesPageURL = URL(string: "https://github.com/Bart222333/sonata/releases")!
    private var currentVersion: String {
        Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.2.2"
    }

    var body: some View {
        let p = theme.palette(for: colorScheme)
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("外观主题")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(p.textPrimary)

                    ForEach(AppThemeMode.allCases) { mode in
                        let selected = theme.mode == mode
                        Button {
                            theme.mode = mode
                        } label: {
                            HStack(spacing: 12) {
                                ZStack {
                                    Circle()
                                        .fill(mode.previewBg)
                                        .frame(width: 36, height: 36)
                                    Circle()
                                        .fill(mode.previewAccent)
                                        .frame(width: 16, height: 16)
                                }
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(mode.displayName)
                                        .font(.system(size: 15, weight: .semibold))
                                        .foregroundStyle(p.textPrimary)
                                    Text(mode.subtitle)
                                        .font(.system(size: 12))
                                        .foregroundStyle(p.textSecondary)
                                }
                                Spacer()
                                if selected {
                                    Image(systemName: "checkmark.circle.fill")
                                        .font(.system(size: 20))
                                        .foregroundStyle(p.primary)
                                }
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 12)
                            .background(
                                p.surfaceHigh,
                                in: RoundedRectangle(cornerRadius: 20, style: .continuous)
                            )
                            .overlay(
                                RoundedRectangle(cornerRadius: 20, style: .continuous)
                                    .stroke(selected ? p.primary : Color.clear, lineWidth: 1.5)
                            )
                        }
                        .buttonStyle(.plain)
                    }

                    if let server = store.activeServer {
                        Text("当前服务器")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundStyle(p.textPrimary)
                            .padding(.top, 12)

                        VStack(alignment: .leading, spacing: 4) {
                            Text(server.name.isEmpty ? server.url : server.name)
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundStyle(p.textPrimary)
                            Text(server.url)
                                .font(.system(size: 12))
                                .foregroundStyle(p.textSecondary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(14)
                        .background(p.surfaceHigh, in: RoundedRectangle(cornerRadius: 20, style: .continuous))

                        Button {
                            dismiss()
                            store.setActive(nil)
                        } label: {
                            Label("切换或断开服务器", systemImage: "rectangle.portrait.and.arrow.right")
                                .font(.system(size: 14, weight: .medium))
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                        }
                        .background(p.surfaceHigh, in: Capsule())
                        .foregroundStyle(p.textPrimary)
                        .padding(.top, 4)
                    }

                    // 关于与检查更新
                    Text("关于与更新")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(p.textPrimary)
                        .padding(.top, 12)

                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Sonata")
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundStyle(p.textPrimary)
                                Text("当前版本 v\(currentVersion)")
                                    .font(.system(size: 12))
                                    .foregroundStyle(p.textSecondary)
                            }
                            Spacer()
                            if checkingUpdate {
                                ProgressView()
                            } else {
                                Button {
                                    Task { await checkUpdate() }
                                } label: {
                                    Label("检查更新", systemImage: "arrow.triangle.2.circlepath")
                                        .font(.system(size: 12.5, weight: .medium))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 7)
                                }
                                .background(p.primary, in: Capsule())
                                .foregroundStyle(p.primary)
                                .buttonStyle(.plain)
                            }
                        }

                        if let msg = updateMessage {
                            Text(msg)
                                .font(.system(size: 12.5))
                                .foregroundStyle(downloadURL != nil ? p.primary : p.textSecondary)
                        }
                        if let url = downloadURL {
                            Button {
                                openURL(url)
                            } label: {
                                Text(url == releasesPageURL ? "在浏览器打开 GitHub Releases ›" : "前往下载最新版 ›")
                                    .font(.system(size: 13, weight: .medium))
                                    .foregroundStyle(p.primary)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(14)
                    .background(p.surfaceHigh, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                }
                .padding(20)
            }
            .background(p.surfaceLow.ignoresSafeArea())
            .navigationTitle("主题与设置")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("完成") { dismiss() }
                }
            }
        }
    }

    private func checkUpdate() async {
        checkingUpdate = true
        updateMessage = nil
        downloadURL = nil
        defer { checkingUpdate = false }

        guard let apiURL = URL(string: "https://api.github.com/repos/Bart222333/sonata/releases/latest") else { return }
        var req = URLRequest(url: apiURL)
        req.timeoutInterval = 10
        req.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        req.setValue("Sonata-iOS/\(currentVersion)", forHTTPHeaderField: "User-Agent")

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            if let http = resp as? HTTPURLResponse, [401, 403, 404].contains(http.statusCode) {
                updateMessage = "当前仓库为私有库，无法匿名检查，可直接前往 Releases 页面查看最新版。"
                downloadURL = releasesPageURL
                return
            }
            guard let obj = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
                  let tag = obj["tag_name"] as? String else {
                updateMessage = "未获取到版本信息，可直接前往 Releases 页面查看。"
                downloadURL = releasesPageURL
                return
            }
            let html = (obj["html_url"] as? String).flatMap(URL.init(string:)) ?? releasesPageURL
            let assets = (obj["assets"] as? [[String: Any]]) ?? []
            let ipaURL = assets.first {
                (($0["name"] as? String)?.lowercased().hasSuffix(".ipa")) == true
            }.flatMap { ($0["browser_download_url"] as? String).flatMap(URL.init(string:)) } ?? html

            if isNewer(tag, than: currentVersion) {
                updateMessage = "发现新版本 \(tag)"
                downloadURL = ipaURL
            } else {
                updateMessage = "✓ 当前已是最新版本 (\(tag))"
            }
        } catch {
            updateMessage = "网络不可用或超时，可稍后重试或前往 Releases 页面。"
            downloadURL = releasesPageURL
        }
    }

    private func isNewer(_ latest: String, than current: String) -> Bool {
        let a = latest.trimmingCharacters(in: CharacterSet(charactersIn: "vV")).split(separator: ".").compactMap { Int($0) }
        let b = current.trimmingCharacters(in: CharacterSet(charactersIn: "vV")).split(separator: ".").compactMap { Int($0) }
        let count = max(a.count, b.count)
        for i in 0..<count {
            let av = i < a.count ? a[i] : 0
            let bv = i < b.count ? b[i] : 0
            if av != bv { return av > bv }
        }
        return false
    }
}

func formatMs(_ ms: Int) -> String {
    let total = ms / 1000
    return String(format: "%d:%02d", total / 60, total % 60)
}

// MARK: - Server setup

struct ServerSetupView: View {
    @EnvironmentObject private var store: ServerStore
    @State private var showAdd = false
    @State private var connectingId: String?
    @State private var errorText: String?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("Sonata")
                    .font(.system(size: 40, weight: .bold))
                    .foregroundStyle(Color.sonataAccent)
                Text("连接你的自托管音乐服务器\n支持 Navidrome、Gonic、Airsonic 等 Subsonic 兼容服务")
                    .font(.subheadline)
                    .foregroundStyle(Color.sonataTextSecondary)
                    .lineSpacing(5)
                    .padding(.top, 8)

                ForEach(store.servers) { server in
                    Button {
                        connect(server)
                    } label: {
                        HStack(spacing: 12) {
                            Image(systemName: "network")
                                .foregroundStyle(Color.sonataAccent)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(server.name.isEmpty ? server.url : server.name)
                                    .font(.body.weight(.semibold))
                                    .foregroundStyle(.primary)
                                Text("\(server.username) @ \(server.url)")
                                    .font(.caption)
                                    .foregroundStyle(Color.sonataTextSecondary)
                            }
                            Spacer()
                            if connectingId == server.id {
                                ProgressView()
                            }
                        }
                        .padding(16)
                        .background(Color.sonataSurface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .padding(.vertical, 4)
                }

                Button {
                    showAdd = true
                } label: {
                    Label("添加服务器", systemImage: "plus")
                        .font(.body.weight(.semibold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 15)
                }
                .background(Color.sonataAccent, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                .foregroundStyle(.black)
                .padding(.top, 16)

                if let errorText {
                    Text(errorText)
                        .font(.caption)
                        .foregroundStyle(.red)
                        .padding(.top, 10)
                }
            }
            .padding(24)
            .frame(minHeight: UIScreen.main.bounds.height * 0.7, alignment: .center)
        }
        .sheet(isPresented: $showAdd) {
            AddServerSheet()
        }
    }

    private func connect(_ server: ServerInfo) {
        connectingId = server.id
        errorText = nil
        Task {
            do {
                let client = SubsonicClient(serverURL: server.url, username: server.username, password: server.password)
                _ = try await client.ping()
                store.setActive(server.id)
            } catch {
                errorText = error.localizedDescription
            }
            connectingId = nil
        }
    }
}

struct AddServerSheet: View {
    @EnvironmentObject private var store: ServerStore
    @Environment(\.dismiss) private var dismiss

    @State private var name = ""
    @State private var url = ""
    @State private var username = ""
    @State private var password = ""
    @State private var busy = false
    @State private var errorText: String?

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("服务器名称（可选）", text: $name)
                    TextField("服务器地址，如 https://music.example.com", text: $url)
                        .keyboardType(.URL)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    TextField("用户名", text: $username)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    SecureField("密码", text: $password)
                }
                if let errorText {
                    Text(errorText).font(.caption).foregroundStyle(.red)
                }
            }
            .navigationTitle("添加服务器")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        connectAndSave()
                    } label: {
                        if busy { ProgressView() } else { Text("连接并保存") }
                    }
                    .disabled(busy || url.isEmpty || username.isEmpty)
                }
            }
        }
    }

    private func connectAndSave() {
        busy = true
        errorText = nil
        Task {
            do {
                let client = SubsonicClient(serverURL: url, username: username, password: password)
                _ = try await client.ping()
                let info = ServerInfo(
                    id: UUID().uuidString,
                    name: name.trimmingCharacters(in: .whitespaces),
                    url: url.trimmingCharacters(in: .whitespaces),
                    username: username.trimmingCharacters(in: .whitespaces),
                    password: password
                )
                store.add(info)
                dismiss()
            } catch {
                errorText = error.localizedDescription
            }
            busy = false
        }
    }
}