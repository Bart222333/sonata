import Foundation

struct Album: Identifiable, Hashable {
    let id: String
    let name: String
    let artist: String?
    let artistId: String?
    let coverArtId: String?
    let songCount: Int?
    let duration: Int?
    let year: String?
}

struct Artist: Identifiable, Hashable {
    let id: String
    let name: String
    let coverArtId: String?
    let albumCount: Int?
}

struct Playlist: Identifiable, Hashable {
    let id: String
    let name: String
    let songCount: Int?
    let duration: Int?
    let coverArtId: String?
}

struct FolderDestination: Identifiable, Hashable {
    let id: String
    let name: String
}

struct MusicFolderEntry: Identifiable, Hashable {
    let id: String
    let name: String
    let isDir: Bool
    let song: Song?
}

struct Song: Identifiable, Hashable {
    let id: String
    let title: String
    let album: String?
    let artist: String?
    let albumArtist: String?
    let track: Int?
    let year: String?
    let duration: Int?
    let coverArtId: String?
    var isStarred: Bool = false
    var suffix: String? = nil
    var bitRate: Int? = nil
    var bitDepth: Int? = nil
    var samplingRate: Int? = nil

    var displayArtist: String {
        if let a = artist, !a.isEmpty { return a }
        if let aa = albumArtist, !aa.isEmpty { return aa }
        return ""
    }

    var audioBadge: String? {
        let ext = suffix?.uppercased().trimmingCharacters(in: .whitespacesAndNewlines)
        if let depth = bitDepth, depth >= 24, let rate = samplingRate, rate > 0 {
            let khz = rate % 1000 == 0 ? "\(rate / 1000)kHz" : String(format: "%.1fkHz", Double(rate) / 1000.0)
            return "\(depth)bit/\(khz)"
        }
        if let ext, ["FLAC", "ALAC", "WAV", "AIFF", "DSF", "DFF", "APE"].contains(ext) {
            return ext
        }
        if let ext, !ext.isEmpty, let br = bitRate, br > 0 {
            return "\(ext) \(br)k"
        }
        if let ext, !ext.isEmpty { return ext }
        if let br = bitRate, br > 0 { return "\(br)k" }
        return nil
    }
}

struct LrcLine: Identifiable, Hashable {
    var id: Int { timeMs }
    let timeMs: Int
    let text: String
}

struct ServerInfo: Codable, Identifiable, Hashable {
    let id: String
    var name: String
    var url: String
    var username: String
    var password: String
}

final class ServerStore: ObservableObject {
    static let shared = ServerStore()

    @Published var servers: [ServerInfo] = []
    @Published var activeServer: ServerInfo?
    @Published var client: SubsonicClient?

    private let key = "sonata.servers.v1"
    private let activeKey = "sonata.active.v1"

    private init() {
        load()
    }

    func load() {
        if let data = UserDefaults.standard.data(forKey: key),
           let decoded = try? JSONDecoder().decode([ServerInfo].self, from: data) {
            servers = decoded
        }
        if let activeId = UserDefaults.standard.string(forKey: activeKey) {
            setActive(activeId)
        }
    }

    private func persist() {
        if let data = try? JSONEncoder().encode(servers) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    func add(_ server: ServerInfo) {
        servers.append(server)
        persist()
        setActive(server.id)
    }

    func remove(_ server: ServerInfo) {
        servers.removeAll { $0.id == server.id }
        persist()
        if activeServer?.id == server.id {
            setActive(servers.first?.id)
        }
    }

    func setActive(_ id: String?) {
        UserDefaults.standard.set(id, forKey: activeKey)
        activeServer = servers.first { $0.id == id }
        if let s = activeServer {
            client = SubsonicClient(serverURL: s.url, username: s.username, password: s.password)
        } else {
            client = nil
        }
    }
}
