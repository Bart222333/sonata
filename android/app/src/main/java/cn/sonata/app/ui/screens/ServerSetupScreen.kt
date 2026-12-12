package cn.sonata.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.SonataApp
import cn.sonata.app.data.ServerInfo
import cn.sonata.app.data.ServerSession
import cn.sonata.app.data.subsonic.SonataSubsonicException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSetupScreen(onConnected: () -> Unit) {
    val scope = rememberCoroutineScope()
    var servers by remember { mutableStateOf<List<ServerInfo>>(emptyList()) }
    var showAdd by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        servers = SonataApp.store.load().servers
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Sonata",
            fontSize = 40.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "连接你的自托管音乐服务器\n支持 Navidrome、Gonic、Airsonic 等 Subsonic 兼容服务",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp, lineHeight = 22.sp
        )
        Spacer(Modifier.height(32.dp))

        servers.forEach { server ->
            OutlinedCard(
                onClick = {
                    if (busy) return@OutlinedCard
                    busy = true; error = null
                    scope.launch {
                        val result = runCatching {
                            val client = cn.sonata.app.data.subsonic.SubsonicClient(server.url, server.username, server.password)
                            client.ping()
                        }
                        result.onSuccess {
                            SonataApp.store.setActive(server.id)
                            onConnected()
                        }.onFailure {
                            error = it.toFriendly()
                        }
                        busy = false
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Dns, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(server.name.ifBlank { server.url }, fontWeight = FontWeight.SemiBold)
                        Text("${server.username} @ ${server.url}", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("添加服务器", fontSize = 16.sp)
        }

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }
    }

    if (showAdd) {
        AddServerSheet(
            onDismiss = { showAdd = false },
            onSaved = {
                showAdd = false
                scope.launch { servers = SonataApp.store.load().servers }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddServerSheet(onDismiss: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text("添加服务器", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = name, onValueChange = { name = it },
                label = { Text("服务器名称（可选）") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = url, onValueChange = { url = it },
                label = { Text("服务器地址，如 https://music.example.com") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = username, onValueChange = { username = it },
                label = { Text("用户名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = password, onValueChange = { password = it },
                label = { Text("密码") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation())
            Spacer(Modifier.height(20.dp))
            Button(
                enabled = !busy && url.isNotBlank() && username.isNotBlank(),
                onClick = {
                    if (busy) return@Button
                    busy = true; error = null
                    scope.launch {
                        val result = runCatching {
                            val client = cn.sonata.app.data.subsonic.SubsonicClient(
                                url.trim(), username.trim(), password
                            )
                            client.ping()
                        }
                        result.onSuccess {
                            val info = ServerInfo(
                                id = java.util.UUID.randomUUID().toString(),
                                name = name.trim(),
                                url = url.trim(),
                                username = username.trim(),
                                password = password
                            )
                            val data = SonataApp.store.load()
                            SonataApp.store.save(data.copy(servers = data.servers + info))
                            SonataApp.store.setActive(info.id)
                            busy = false
                            onSaved()
                        }.onFailure {
                            error = it.toFriendly()
                            busy = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("连接并保存", fontSize = 16.sp)
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        }
    }
}

private fun Throwable.toFriendly(): String = when {
    this is SonataSubsonicException && code == 401 -> "用户名或密码错误"
    this is SonataSubsonicException && code == 500 -> "服务器内部错误"
    this is java.net.UnknownHostException -> "无法解析服务器地址"
    this is java.net.SocketTimeoutException -> "连接超时"
    else -> message ?: "连接失败"
}