package cn.sonata.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.SonataApp
import cn.sonata.app.data.ServerInfo
import cn.sonata.app.data.ServerSession
import kotlinx.coroutines.launch

/**
 * Server management sheet: switch active server, remove servers, disconnect.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSettingsSheet(
    onDismiss: () -> Unit,
    onDisconnect: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var servers by remember { mutableStateOf<List<ServerInfo>>(emptyList()) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val data = SonataApp.store.load()
        servers = data.servers
        activeId = data.activeServerId
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("服务器管理", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            servers.forEach { server ->
                val isActive = server.id == activeId
                Card(
                    onClick = {
                        if (busyId != null || isActive) return@Card
                        busyId = server.id
                        scope.launch {
                            runCatching {
                                val client = cn.sonata.app.data.subsonic.SubsonicClient(
                                    server.url, server.username, server.password
                                )
                                client.ping()
                            }.onSuccess {
                                SonataApp.store.setActive(server.id)
                                activeId = server.id
                            }
                            busyId = null
                        }
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive)
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                server.name.ifBlank { server.url },
                                fontWeight = FontWeight.SemiBold, maxLines = 1
                            )
                            Text(
                                server.url, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                            )
                        }
                        if (busyId == server.id) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else if (isActive) {
                            Icon(
                                Icons.Filled.CheckCircle, "当前服务器",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            TextButton(onClick = { /* handled by Card onClick */ }) { }
                            Icon(Icons.Filled.ChevronRight, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val data = SonataApp.store.load()
                                val remaining = data.servers.filter { it.id != server.id }
                                SonataApp.store.save(data.copy(
                                    servers = remaining,
                                    activeServerId = if (data.activeServerId == server.id)
                                        remaining.firstOrNull()?.id else data.activeServerId
                                ))
                                servers = remaining
                                if (data.activeServerId == server.id) {
                                    if (remaining.isEmpty()) {
                                        ServerSession.apply(null)
                                        onDismiss()
                                        onDisconnect()
                                    } else {
                                        SonataApp.store.setActive(remaining.first().id)
                                        activeId = remaining.first().id
                                    }
                                }
                            }
                        }) {
                            Icon(
                                Icons.Filled.DeleteOutline, "移除服务器",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onDisconnect()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Logout, null)
                Spacer(Modifier.width(8.dp))
                Text("断开当前连接")
            }
        }
    }
}