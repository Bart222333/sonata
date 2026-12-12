package cn.sonata.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.sonata.app.data.subsonic.SubsonicClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

val Context.dataStore by preferencesDataStore("sonata")

@Serializable
data class ServerInfo(
    val id: String,
    val name: String,
    val url: String,
    val username: String,
    val password: String
)

@Serializable
data class ServerConfigData(
    val servers: List<ServerInfo> = emptyList(),
    val activeServerId: String? = null
)

/** Holds the active server session; recreated when config changes. */
object ServerSession {
    private val _server = MutableStateFlow<ServerInfo?>(null)
    val server = _server

    @Volatile var client: SubsonicClient? = null
        private set

    val isActive: Boolean get() = client != null

    fun apply(info: ServerInfo?) {
        _server.value = info
        client = info?.let { SubsonicClient(it.url, it.username, it.password) }
    }
}

class ServerStore(private val context: Context) {
    private val key = stringPreferencesKey("servers")

    suspend fun load(): ServerConfigData {
        val raw = context.dataStore.data.first()[key] ?: return ServerConfigData()
        return try { Json.decodeFromString<ServerConfigData>(raw) } catch (e: Exception) { ServerConfigData() }
    }

    suspend fun save(data: ServerConfigData) {
        context.dataStore.edit { it[key] = Json.encodeToString(data) }
    }

    suspend fun setActive(id: String?) {
        val data = load()
        save(data.copy(activeServerId = id))
        val info = data.servers.find { it.id == id }
        ServerSession.apply(info)
    }
}

@Serializable
data class SavedQueueState(
    val serverId: String,
    val queue: List<cn.sonata.app.data.subsonic.Song> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0
)

class QueueStore(private val context: Context) {
    private val key = stringPreferencesKey("saved_queue")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(): SavedQueueState? {
        val raw = context.dataStore.data.first()[key] ?: return null
        return try { json.decodeFromString<SavedQueueState>(raw) } catch (_: Exception) { null }
    }

    suspend fun save(state: SavedQueueState) {
        context.dataStore.edit { it[key] = json.encodeToString(state) }
    }
}