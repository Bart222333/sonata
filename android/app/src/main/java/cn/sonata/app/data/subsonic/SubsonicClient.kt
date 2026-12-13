package cn.sonata.app.data.subsonic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Minimal Subsonic API client (v1.16.1). Works with Navidrome, Gonic,
 * Airsonic, and Subsonic-compatible servers.
 */
class SubsonicClient(
    val baseUrl: String,
    val username: String,
    val password: String,
    private val client: OkHttpClient = defaultClient()
) {
    companion object {
        const val API_VERSION = "1.16.1"
        const val CLIENT_NAME = "Sonata"

        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        fun tokenSalt(): String = java.util.UUID.randomUUID().toString().replace("-", "").take(12)

        fun md5Hex(input: String): String =
            MessageDigest.getInstance("MD5").digest(input.toByteArray())
                .joinToString("") { "%02x".format(it) }
    }

    private val normalizedBase: String = baseUrl.trim().trimEnd('/')

    private suspend fun request(path: String, params: Map<String, String> = emptyMap()): JsonObject =
        withContext(Dispatchers.IO) {
            val url = buildUrl(path, params)
            val req = Request.Builder()
                .url(url)
                .header("Authorization", Credentials.basic(username, password))
                .header("User-Agent", "$CLIENT_NAME/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw SonataSubsonicException(resp.code, "HTTP ${resp.code}")
                val body = resp.body?.string() ?: throw SonataSubsonicException(-1, "empty body")
                val root = json.parseToJsonElement(body).jsonObject
                val respObj = root["subsonic-response"]?.jsonObject
                    ?: throw SonataSubsonicException(-1, "bad response")
                val status = respObj["status"]?.jsonPrimitive?.content
                if (status != "ok") {
                    val err = respObj["error"]?.jsonObject
                    throw SonataSubsonicException(
                        err?.get("code")?.jsonPrimitive?.content?.toIntOrNull() ?: -1,
                        err?.get("message")?.jsonPrimitive?.content ?: "unknown error"
                    )
                }
                respObj
            }
        }

    private fun buildUrl(path: String, params: Map<String, String>): String {
        val builder = "$normalizedBase/rest/$path".toHttpUrl().newBuilder()
        val salt = tokenSalt()
        val token = md5Hex(password + salt)
        builder.addQueryParameter("u", username)
        builder.addQueryParameter("t", token)
        builder.addQueryParameter("s", salt)
        builder.addQueryParameter("v", API_VERSION)
        builder.addQueryParameter("c", CLIENT_NAME)
        builder.addQueryParameter("f", "json")
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    /** Stream URL with token auth (t/s params) — raw original audio stream. */
    fun streamUrl(songId: String): String =
        buildUrl("stream.view", mapOf("id" to songId))

    /** Authenticated OkHttp client for loading cover art via Coil. */
    fun authedHttpClient(): OkHttpClient = client.newBuilder()
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("Authorization", Credentials.basic(username, password))
                .build()
            chain.proceed(req)
        }
        .build()

    fun coverArtUrl(coverArtId: String, size: Int = 500): String =
        buildUrl("getCoverArt.view", mapOf("id" to coverArtId, "size" to size.toString()))

    // ---- API calls ----

    suspend fun ping(): Boolean { request("ping.view"); return true }

    suspend fun getAlbumList(type: String, size: Int = 20, offset: Int = 0): List<Album> {
        val obj = request("getAlbumList2.view", mapOf(
            "type" to type, "size" to size.toString(), "offset" to offset.toString()
        ))
        return (obj["albumList2"]?.jsonObject?.get("album") as? JsonArray)
            ?.map { json.decodeFromJsonElement(SSAlbum.serializer(), it).toDomain() }
            ?: emptyList()
    }

    suspend fun getIndexes(size: Int = 1000): List<Artist> {
        val obj = request("getIndexes.view", mapOf("size" to size.toString()))
        return (obj["indexes"]?.jsonObject?.get("index") as? JsonArray)
            ?.flatMap { idx ->
                ((idx.jsonObject["artist"] as? JsonArray) ?: JsonArray(emptyList()))
                    .map { json.decodeFromJsonElement(SSArtist.serializer(), it).toDomain() }
            }
            ?: emptyList()
    }

    /** ID3 标签维度的全部歌手列表（Navidrome / OpenSubsonic 标准接口） */
    suspend fun getArtists(): List<Artist> {
        val obj = request("getArtists.view")
        return (obj["artists"]?.jsonObject?.get("index") as? JsonArray)
            ?.flatMap { idx ->
                ((idx.jsonObject["artist"] as? JsonArray) ?: JsonArray(emptyList()))
                    .map { json.decodeFromJsonElement(SSArtist.serializer(), it).toDomain() }
            }
            ?: emptyList()
    }

    /** 获取单个 ID3 歌手信息及其名下所有专辑 */
    suspend fun getArtist(id: String): Pair<Artist, List<Album>> {
        val obj = request("getArtist.view", mapOf("id" to id))
        val artistJson = obj["artist"]?.jsonObject ?: throw SonataSubsonicException(-1, "no artist")
        val artist = json.decodeFromJsonElement(SSArtist.serializer(), artistJson).toDomain()
        val albums = (artistJson["album"] as? JsonArray)
            ?.map { json.decodeFromJsonElement(SSAlbum.serializer(), it).toDomain() }
            ?: emptyList()
        return artist to albums
    }

    /** 获取服务器真实文件夹下的子目录与歌曲（1:1 对应 NAS 磁盘目录） */
    suspend fun getMusicDirectory(id: String): Pair<String, List<MusicFolderEntry>> {
        val obj = request("getMusicDirectory.view", mapOf("id" to id))
        val dirJson = obj["directory"]?.jsonObject ?: throw SonataSubsonicException(-1, "no directory")
        val dirName = dirJson["name"]?.jsonPrimitive?.content ?: "文件夹"
        val children = (dirJson["child"] as? JsonArray)?.mapNotNull { elem ->
            val o = elem.jsonObject
            val childId = o["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val isDir = o["isDir"]?.jsonPrimitive?.content?.equals("true", ignoreCase = true) == true
            val title = (o["title"] ?: o["name"])?.jsonPrimitive?.content ?: childId
            if (isDir) {
                MusicFolderEntry(id = childId, name = title, isDir = true, song = null)
            } else {
                val song = json.decodeFromJsonElement(SSSong.serializer(), o).toDomain()
                MusicFolderEntry(id = childId, name = song.title, isDir = false, song = song)
            }
        } ?: emptyList()
        return dirName to children
    }

    suspend fun getAlbum(id: String): Pair<Album, List<Song>> {
        val obj = request("getAlbum.view", mapOf("id" to id))
        val albumJson = obj["album"]?.jsonObject ?: throw SonataSubsonicException(-1, "no album")
        val album = json.decodeFromJsonElement(SSAlbum.serializer(), albumJson).toDomain()
        val songs = (albumJson["song"] as? JsonArray)
            ?.map { json.decodeFromJsonElement(SSSong.serializer(), it).toDomain() }
            ?: emptyList()
        return album to songs
    }

    suspend fun getRandomSongs(size: Int = 50): List<Song> {
        val obj = request("getRandomSongs.view", mapOf("size" to size.toString()))
        return (obj["randomSongs"]?.jsonObject?.get("song") as? JsonArray)
            ?.map { json.decodeFromJsonElement(SSSong.serializer(), it).toDomain() }
            ?: emptyList()
    }

    suspend fun getStarredSongs(): List<Song> {
        val obj = request("getStarred2.view")
        return (obj["starred2"]?.jsonObject?.get("song") as? JsonArray)
            ?.map { json.decodeFromJsonElement(SSSong.serializer(), it).toDomain() }
            ?: emptyList()
    }

    suspend fun getPlaylists(): List<Playlist> {
        val obj = request("getPlaylists.view")
        return (obj["playlists"]?.jsonObject?.get("playlist") as? JsonArray)
            ?.map { json.decodeFromJsonElement(SSPlaylist.serializer(), it).toDomain() }
            ?: emptyList()
    }

    suspend fun getPlaylist(id: String): Pair<Playlist, List<Song>> {
        val obj = request("getPlaylist.view", mapOf("id" to id))
        val plJson = obj["playlist"]?.jsonObject ?: throw SonataSubsonicException(-1, "no playlist")
        val playlist = json.decodeFromJsonElement(SSPlaylist.serializer(), plJson).toDomain()
        val songs = (plJson["entry"] as? JsonArray)
            ?.map { json.decodeFromJsonElement(SSSong.serializer(), it).toDomain() }
            ?: emptyList()
        return playlist to songs
    }

    suspend fun setStarred(starred: Boolean, songId: String? = null, albumId: String? = null) {
        val params = buildMap {
            songId?.let { put("id", it) }
            albumId?.let { put("albumId", it) }
        }
        if (params.isEmpty()) return
        request(if (starred) "star.view" else "unstar.view", params)
    }

    suspend fun scrobble(songId: String, submission: Boolean = true) {
        request("scrobble.view", mapOf(
            "id" to songId,
            "submission" to submission.toString(),
            "time" to System.currentTimeMillis().toString()
        ))
    }

    suspend fun createPlaylist(name: String, songIds: List<String> = emptyList()) {
        val builder = "$normalizedBase/rest/createPlaylist.view".toHttpUrl().newBuilder()
        val salt = tokenSalt()
        val token = md5Hex(password + salt)
        builder.addQueryParameter("u", username)
        builder.addQueryParameter("t", token)
        builder.addQueryParameter("s", salt)
        builder.addQueryParameter("v", API_VERSION)
        builder.addQueryParameter("c", CLIENT_NAME)
        builder.addQueryParameter("f", "json")
        builder.addQueryParameter("name", name)
        songIds.forEach { builder.addQueryParameter("songId", it) }
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(builder.build().toString())
                .header("Authorization", Credentials.basic(username, password))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw SonataSubsonicException(resp.code, "HTTP ${resp.code}")
            }
        }
    }

    suspend fun addSongToPlaylist(playlistId: String, songId: String) {
        request("updatePlaylist.view", mapOf("playlistId" to playlistId, "songIdToAdd" to songId))
    }

    suspend fun renamePlaylist(playlistId: String, name: String) {
        request("updatePlaylist.view", mapOf("playlistId" to playlistId, "name" to name))
    }

    suspend fun deletePlaylist(playlistId: String) {
        request("deletePlaylist.view", mapOf("id" to playlistId))
    }

    suspend fun search3(query: String): SSSearchResult {
        val obj = request("search3.view", mapOf(
            "query" to query, "artistCount" to "20", "albumCount" to "20", "songCount" to "50"
        ))
        val sr = obj["searchResult3"]?.jsonObject ?: return SSSearchResult()
        return json.decodeFromJsonElement(SSSearchResult.serializer(), sr)
    }

    suspend fun getLyrics(artist: String?, title: String): String? {
        val obj = request("getLyrics.view", buildMap {
            artist?.let { put("artist", it) }
            put("title", title)
        })
        val lyricsObj = obj["lyrics"]?.jsonObject ?: return null
        return (lyricsObj["value"] ?: lyricsObj["lyrics"])?.jsonPrimitive?.content
    }

    /**
     * OpenSubsonic / Navidrome returns structured lyrics via getLyricsBySongId.view
     * under lyricsList.structuredLyrics[].line[]. Falls back to plain getLyrics.view.
     */
    suspend fun getLyricsForSong(songId: String, artist: String?, title: String): String? {
        val structured = runCatching {
            val obj = request("getLyricsBySongId.view", mapOf("id" to songId))
            val listObj = obj["lyricsList"]?.jsonObject
            // OpenSubsonic standard: structuredLyrics[0].line[]
            val structuredArr = listObj?.get("structuredLyrics") as? JsonArray
            val firstStructured = structuredArr?.firstOrNull()?.jsonObject
            val linesArr = (firstStructured?.get("line") as? JsonArray)
                ?: (listObj?.get("lyrics") as? JsonArray)
            linesArr?.mapNotNull { line ->
                val o = line.jsonObject
                val start = o["start"]?.jsonPrimitive?.content?.toIntOrNull()
                val value = o["value"]?.jsonPrimitive?.content ?: return@mapNotNull null
                if (start != null) "$start\t$value" else value
            }?.joinToString("\n")?.takeIf { it.isNotBlank() }
        }.getOrNull()

        return structured ?: runCatching { getLyrics(artist, title) }.getOrNull()
    }
}