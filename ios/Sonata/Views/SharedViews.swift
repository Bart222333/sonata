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
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius))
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

struct ArtistRowView: View {
    let artist: Artist
    var body: some View {
        HStack(spacing: 12) {
            CoverImage(coverArtId: artist.coverArtId, size: 52, cornerRadius: 26, seedText: artist.name)
            VStack(alignment: .leading, spacing: 2) {
                Text(artist.name)
                    .font(.body.weight(.medium))
                    .lineLimit(1)
                if let count = artist.albumCount {
                    Text("\(count) 张专辑")
                        .font(.caption)
                        .foregroundStyle(Color.sonataTextSecondary)
                }
            }
            Spacer()
            Image(systemName: "chevron.right")
                .font(.caption)
                .foregroundStyle(Color.sonataTextSecondary)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 7)
    }
}

struct SongRowView: View {
    let song: Song
    var index: Int? = nil
    var onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 12) {
                if let index {
                    Text("\(index + 1)")
                        .font(.subheadline)
                        .foregroundStyle(Color.sonataTextSecondary)
                        .frame(width: 24, alignment: .leading)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(song.title)
                        .font(.body)
                        .lineLimit(1)
                    Text([song.artist, song.album].compactMap { $0 }.joined(separator: " · "))
                        .font(.caption)
                        .foregroundStyle(Color.sonataTextSecondary)
                        .lineLimit(1)
                }
                Spacer()
                if let duration = song.duration {
                    Text(Self.formatDuration(duration))
                        .font(.caption)
                        .foregroundStyle(Color.sonataTextSecondary)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 9)
        }
        .buttonStyle(.plain)
    }

    static func formatDuration(_ seconds: Int) -> String {
        let h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%d:%02d", m, s)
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
                        .background(Color.sonataSurface, in: RoundedRectangle(cornerRadius: 12))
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
                .background(Color.sonataAccent, in: RoundedRectangle(cornerRadius: 12))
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