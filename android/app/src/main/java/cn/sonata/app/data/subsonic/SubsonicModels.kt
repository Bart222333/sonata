package cn.sonata.app.data.subsonic

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Subsonic servers frequently return numbers where the spec says strings and vice versa.
 * These lenient serializers accept either.
 */
object LenientString : KSerializer<String?> {
    override val descriptor = PrimitiveSerialDescriptor("LenientString", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder): String? {
        val json = decoder as? kotlinx.serialization.json.JsonDecoder ?: return null
        return when (val element = json.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.content
            else -> null
        }
    }
    override fun serialize(encoder: Encoder, value: String?) {
        encoder.encodeString(value ?: "")
    }
}

object LenientInt : KSerializer<Int?> {
    override val descriptor = PrimitiveSerialDescriptor("LenientInt", PrimitiveKind.INT)
    override fun deserialize(decoder: Decoder): Int? {
        val json = decoder as? kotlinx.serialization.json.JsonDecoder ?: return null
        return when (val element = json.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.content.trim().toIntOrNull()
            else -> null
        }
    }
    override fun serialize(encoder: Encoder, value: Int?) {
        encoder.encodeInt(value ?: 0)
    }
}

typealias SS = String

@Serializable
data class SSResponse<T>(val subsonicResponse: SSBody<T>? = null)

@Serializable
data class SSBody<T>(
    val status: String = "ok",
    val error: SSError? = null,
    val albumList2: SSAlbumList? = null,
    val indexes: SSIndexes? = null,
    val album: SSAlbum? = null,
    val song: SSSong? = null,
    val searchResult3: SSSearchResult? = null,
    val lyrics: SSLyrics? = null,
    val lyricsList: SSAlbumList? = null
)

@Serializable
data class SSError(val code: Int = 0, val message: String? = null)

@Serializable
data class SSAlbumList(val album: List<SSAlbum> = emptyList())

@Serializable
data class SSAlbum(
    val id: SS = "",
    val name: SS = "",
    val artist: SS? = null,
    val artistId: SS? = null,
    @SerialName("coverArt") val coverArt: SS? = null,
    @Serializable(with = LenientInt::class) val songCount: Int? = null,
    @Serializable(with = LenientInt::class) val duration: Int? = null,
    @Serializable(with = LenientString::class) val year: String? = null,
    val genre: SS? = null,
    @Serializable(with = LenientInt::class) val playCount: Int? = null,
    val created: SS? = null,
    @Serializable(with = LenientString::class) val starred: String? = null,
    val song: List<SSSong> = emptyList()
)

@Serializable
data class SSPlaylist(
    val id: SS = "",
    val name: SS = "",
    @Serializable(with = LenientInt::class) val songCount: Int? = null,
    @Serializable(with = LenientInt::class) val duration: Int? = null,
    @SerialName("coverArt") val coverArt: SS? = null,
    val entry: List<SSSong> = emptyList()
)

@Serializable
data class SSArtist(
    val id: SS = "",
    val name: SS = "",
    @SerialName("coverArt") val coverArt: SS? = null,
    @Serializable(with = LenientInt::class) val albumCount: Int? = null
)

@Serializable
data class SSIndexes(val index: List<SSIndex> = emptyList())

@Serializable
data class SSIndex(
    val name: SS = "",
    val artist: List<SSArtist> = emptyList()
)

@Serializable
data class SSSearchResult(
    val artist: List<SSArtist> = emptyList(),
    val album: List<SSAlbum> = emptyList(),
    val song: List<SSSong> = emptyList()
)

@Serializable
data class SSSong(
    val id: SS = "",
    val parent: SS? = null,
    @Serializable(with = LenientString::class) val isDir: String? = null,
    val title: SS = "",
    val album: SS? = null,
    val artist: SS? = null,
    val albumArtist: SS? = null,
    @Serializable(with = LenientInt::class) val track: Int? = null,
    @Serializable(with = LenientString::class) val year: String? = null,
    val genre: SS? = null,
    @Serializable(with = LenientInt::class) val duration: Int? = null,
    @SerialName("coverArt") val coverArt: SS? = null,
    @Serializable(with = LenientInt::class) val playCount: Int? = null,
    @Serializable(with = LenientString::class) val starred: String? = null,
    val suffix: SS? = null,
    @Serializable(with = LenientInt::class) val bitRate: Int? = null,
    @Serializable(with = LenientInt::class) val bitDepth: Int? = null,
    @Serializable(with = LenientInt::class) val samplingRate: Int? = null
)

@Serializable
data class SSLyrics(val lyrics: String? = null)

class SonataSubsonicException(val code: Int, message: String) : Exception(message)

/** Domain models */
data class Album(
    val id: String, val name: String, val artist: String?, val coverArtId: String?,
    val songCount: Int?, val duration: Int?, val year: String?, val artistId: String? = null,
    val isStarred: Boolean = false
)

data class Artist(val id: String, val name: String, val coverArtId: String?, val albumCount: Int?)

data class MusicFolderEntry(
    val id: String,
    val name: String,
    val isDir: Boolean,
    val song: Song? = null
)

data class Playlist(
    val id: String, val name: String, val songCount: Int?, val duration: Int?, val coverArtId: String?
)

@Serializable
data class Song(
    val id: String, val title: String, val album: String?, val artist: String?,
    val albumArtist: String?, val track: Int?, val year: String?, val duration: Int?,
    val coverArtId: String?, val isStarred: Boolean = false,
    val suffix: String? = null, val bitRate: Int? = null,
    val bitDepth: Int? = null, val samplingRate: Int? = null
)

fun SSAlbum.toDomain() = Album(id, name, artist, coverArt, songCount, duration, year, artistId, !starred.isNullOrBlank())
fun SSArtist.toDomain() = Artist(id, name, coverArt, albumCount)
fun SSPlaylist.toDomain() = Playlist(id, name, songCount, duration, coverArt)
fun SSSong.toDomain() = Song(
    id, title, album, artist, albumArtist, track, year, duration, coverArt,
    !starred.isNullOrBlank(), suffix, bitRate, bitDepth, samplingRate
)