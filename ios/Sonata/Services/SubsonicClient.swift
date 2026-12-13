import Foundation
import CryptoKit

/// Subsonic API client (v1.16.1) using JSONSerialization for tolerant parsing —
/// Subsonic servers are inconsistent about number-vs-string types.
actor SubsonicClient {
    static let apiVersion = "1.16.1"
    static let clientName = "Sonata"

    let baseURL: URL
    let username: String
    let password: String

    init(serverURL: String, username: String, password: String) {
        var trimmed = serverURL.trimmingCharacters(in: .whitespacesAndNewlines)
        while trimmed.hasSuffix("/") { trimmed.removeLast() }
        self.baseURL = URL(string: trimmed) ?? URL(string: "http://localhost")!
        self.username = username
        self.password = password
    }

    // MARK: - Low level

    nonisolated private func buildURL(path: String, params: [String: String]) -> URL {
        var comps = URLComponents()
        comps.scheme = baseURL.scheme
        comps.host = baseURL.host
        comps.port = baseURL.port
        comps.path = baseURL.path + "/rest/" + path
        let salt = String(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(12))
        let token = md5Hex(password + salt)
        var query = [
            URLQueryItem(name: "u", value: username),
            URLQueryItem(name: "t", value: token),
            URLQueryItem(name: "s", value: salt),
            URLQueryItem(name: "v", value: Self.apiVersion),
            URLQueryItem(name: "c", value: Self.clientName),
            URLQueryItem(name: "f", value: "json"),
        ]
        for (k, v) in params { query.append(URLQueryItem(name: k, value: v)) }
        comps.queryItems = query
        return comps.url ?? baseURL
    }

    private struct APIError: Error, LocalizedError {
        let code: Int
        let message: String
        var errorDescription: String? { message }
    }

    private func request(_ path: String, params: [String: String] = [:]) async throws -> [String: Any] {
        var req = URLRequest(url: buildURL(path: path, params: params))
        req.timeoutInterval = 20
        let credential = username + ":" + password
        if let data = credential.data(using: .utf8) {
            req.setValue("Basic " + data.base64EncodedString(), forHTTPHeaderField: "Authorization")
        }
        let (data, response) = try await URLSession.shared.data(for: req)
        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) {
            throw APIError(code: http.statusCode, message: "HTTP \(http.statusCode)")
        }
        guard let root = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let body = root["subsonic-response"] as? [String: Any] else {
            throw APIError(code: -1, message: "服务器响应格式错误")
        }
        let status = body["status"] as? String
        if status != "ok" {
            let err = body["error"] as? [String: Any]
            let code = (err?["code"] as? NSNumber)?.intValue ?? -1
            let message = err?["message"] as? String ?? "未知错误"
            throw APIError(code: code, message: message)
        }
        return body
    }

    // MARK: - Tolerant extraction helpers

    static func str(_ dict: [String: Any]?, _ key: String) -> String? {
        guard let v = dict?[key] else { return nil }
        if let s = v as? String { return s }
        if let n = v as? NSNumber { return n.stringValue }
        return nil
    }

    static func int(_ dict: [String: Any]?, _ key: String) -> Int? {
        guard let v = dict?[key] else { return nil }
        if let n = v as? NSNumber { return n.intValue }
        if let s = v as? String { return Int(s) }
        return nil
    }

    static func arr(_ dict: [String: Any]?, _ key: String) -> [[String: Any]] {
        (dict?[key] as? [[String: Any]]) ?? []
    }

    // MARK: - Token auth URLs (usable directly by AsyncImage / AVPlayer)

    nonisolated func md5Hex(_ input: String) -> String {
        let digest = Insecure.MD5.hash(data: Data(input.utf8))
        return digest.map { String(format: "%02x", $0) }.joined()
    }

    nonisolated func streamURL(songId: String) -> URL {
        buildURL(path: "stream.view", params: ["id": songId])
    }

    nonisolated func coverArtURL(coverId: String, size: Int = 500) -> URL {
        buildURL(path: "getCoverArt.view", params: ["id": coverId, "size": String(size)])
    }

    // MARK: - API

    func ping() async throws -> Bool {
        _ = try await request("ping.view")
        return true
    }

    func getAlbumList(type: String, size: Int = 20, offset: Int = 0) async throws -> [Album] {
        let body = try await request("getAlbumList2.view", params: [
            "type": type, "size": String(size), "offset": String(offset),
        ])
        let list = body["albumList2"] as? [String: Any]
        return Self.arr(list, "album").map { Self.parseAlbum($0) }
    }

    func getIndexes(size: Int = 1000) async throws -> [Artist] {
        let body = try await request("getIndexes.view", params: ["size": String(size)])
        let indexes = body["indexes"] as? [String: Any]
        var out: [Artist] = []
        for index in Self.arr(indexes, "index") {
            for a in Self.arr(index, "artist") { out.append(Self.parseArtist(a)) }
        }
        return out
    }

    func getArtists() async throws -> [Artist] {
        let body = try await request("getArtists.view")
        let artists = body["artists"] as? [String: Any]
        var out: [Artist] = []
        for index in Self.arr(artists, "index") {
            for a in Self.arr(index, "artist") { out.append(Self.parseArtist(a)) }
        }
        return out
    }

    func getArtist(id: String) async throws -> (Artist, [Album]) {
        let body = try await request("getArtist.view", params: ["id": id])
        guard let artistJson = body["artist"] as? [String: Any] else {
            throw APIError(code: -1, message: "歌手不存在")
        }
        let artist = Self.parseArtist(artistJson)
        let albums = Self.arr(artistJson, "album").map { Self.parseAlbum($0) }
        return (artist, albums)
    }

    func getMusicDirectory(id: String) async throws -> (String, [MusicFolderEntry]) {
        let body = try await request("getMusicDirectory.view", params: ["id": id])
        guard let dirJson = body["directory"] as? [String: Any] else {
            throw APIError(code: -1, message: "目录不存在")
        }
        let dirName = Self.str(dirJson, "name") ?? "文件夹"
        let entries: [MusicFolderEntry] = Self.arr(dirJson, "child").compactMap { o in
            guard let childId = Self.str(o, "id") else { return nil }
            let isDirVal = Self.str(o, "isDir")?.lowercased() == "true" || (o["isDir"] as? Bool) == true
            let title = Self.str(o, "title") ?? Self.str(o, "name") ?? childId
            if isDirVal {
                return MusicFolderEntry(id: childId, name: title, isDir: true, song: nil)
            } else {
                let song = Self.parseSong(o)
                return MusicFolderEntry(id: childId, name: song.title, isDir: false, song: song)
            }
        }
        return (dirName, entries)
    }

    func getRandomSongs(size: Int = 30) async throws -> [Song] {
        let body = try await request("getRandomSongs.view", params: ["size": String(size)])
        let list = body["randomSongs"] as? [String: Any]
        return Self.arr(list, "song").map { Self.parseSong($0) }
    }

    func getStarredSongs() async throws -> [Song] {
        let body = try await request("getStarred2.view")
        let list = body["starred2"] as? [String: Any]
        return Self.arr(list, "song").map { Self.parseSong($0) }
    }

    func getPlaylists() async throws -> [Playlist] {
        let body = try await request("getPlaylists.view")
        let list = body["playlists"] as? [String: Any]
        return Self.arr(list, "playlist").map { Self.parsePlaylist($0) }
    }

    func getPlaylist(id: String) async throws -> (Playlist, [Song]) {
        let body = try await request("getPlaylist.view", params: ["id": id])
        guard let plJson = body["playlist"] as? [String: Any] else {
            throw APIError(code: -1, message: "歌单不存在")
        }
        let pl = Self.parsePlaylist(plJson)
        let songs = Self.arr(plJson, "entry").map { Self.parseSong($0) }
        return (pl, songs)
    }

    func createPlaylist(name: String) async throws {
        _ = try await request("createPlaylist.view", params: ["name": name])
    }

    func renamePlaylist(id: String, name: String) async throws {
        _ = try await request("updatePlaylist.view", params: ["playlistId": id, "name": name])
    }

    func deletePlaylist(id: String) async throws {
        _ = try await request("deletePlaylist.view", params: ["id": id])
    }

    func setStarred(_ starred: Bool, songId: String) async throws {
        _ = try await request(starred ? "star.view" : "unstar.view", params: ["id": songId])
    }

    func getAlbum(id: String) async throws -> (Album, [Song]) {
        let body = try await request("getAlbum.view", params: ["id": id])
        guard let albumJson = body["album"] as? [String: Any] else {
            throw APIError(code: -1, message: "专辑不存在")
        }
        let album = Self.parseAlbum(albumJson)
        let songs = Self.arr(albumJson, "song").map { Self.parseSong($0) }
        return (album, songs)
    }

    struct SearchResult {
        var songs: [Song] = []
        var albums: [Album] = []
        var artists: [Artist] = []
    }

    func search3(query: String) async throws -> SearchResult {
        let body = try await request("search3.view", params: [
            "query": query, "artistCount": "20", "albumCount": "20", "songCount": "50",
        ])
        guard let sr = body["searchResult3"] as? [String: Any] else { return SearchResult() }
        var result = SearchResult()
        result.songs = Self.arr(sr, "song").map { Self.parseSong($0) }
        result.albums = Self.arr(sr, "album").map { Self.parseAlbum($0) }
        result.artists = Self.arr(sr, "artist").map { Self.parseArtist($0) }
        return result
    }

    /// Returns lyrics text; lines may be prefixed "<ms>\t" for timing (Navidrome/OpenSubsonic).
    func getLyricsForSong(songId: String, artist: String?, title: String) async throws -> String? {
        do {
            let body = try await request("getLyricsBySongId.view", params: ["id": songId])
            if let list = body["lyricsList"] as? [String: Any] {
                let structured = (list["structuredLyrics"] as? [[String: Any]])?.first
                let lines = (structured?["line"] as? [[String: Any]])
                    ?? (list["lyrics"] as? [[String: Any]])
                if let lines {
                    let text = lines.compactMap { line -> String? in
                        guard let value = Self.str(line, "value") else { return nil }
                        if let start = Self.int(line, "start") { return "\(start)\t\(value)" }
                        return value
                    }.joined(separator: "\n")
                    if !text.isEmpty { return text }
                }
            }
        } catch {
            // fall through to plain lyrics
        }
        let body = try await request("getLyrics.view", params: [
            "artist": artist ?? "", "title": title,
        ])
        if let lyrics = body["lyrics"] as? [String: Any] {
            return Self.str(lyrics, "value") ?? Self.str(lyrics, "lyrics")
        }
        return nil
    }

    // MARK: - Parsing

    static func parseAlbum(_ j: [String: Any]) -> Album {
        Album(
            id: str(j, "id") ?? "",
            name: str(j, "name") ?? "",
            artist: str(j, "artist"),
            artistId: str(j, "artistId"),
            coverArtId: str(j, "coverArt"),
            songCount: int(j, "songCount"),
            duration: int(j, "duration"),
            year: str(j, "year")
        )
    }

    static func parseArtist(_ j: [String: Any]) -> Artist {
        Artist(
            id: str(j, "id") ?? "",
            name: str(j, "name") ?? "",
            coverArtId: str(j, "coverArt"),
            albumCount: int(j, "albumCount")
        )
    }

    static func parsePlaylist(_ j: [String: Any]) -> Playlist {
        Playlist(
            id: str(j, "id") ?? "",
            name: str(j, "name") ?? "",
            songCount: int(j, "songCount"),
            duration: int(j, "duration"),
            coverArtId: str(j, "coverArt")
        )
    }

    static func parseSong(_ j: [String: Any]) -> Song {
        Song(
            id: str(j, "id") ?? "",
            title: str(j, "title") ?? "",
            album: str(j, "album"),
            artist: str(j, "artist"),
            albumArtist: str(j, "albumArtist"),
            track: int(j, "track"),
            year: str(j, "year"),
            duration: int(j, "duration"),
            coverArtId: str(j, "coverArt"),
            isStarred: !(str(j, "starred") ?? "").isEmpty,
            suffix: str(j, "suffix"),
            bitRate: int(j, "bitRate"),
            bitDepth: int(j, "bitDepth"),
            samplingRate: int(j, "samplingRate")
        )
    }
}
