package cn.sonata.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sonata.app.SonataApp
import cn.sonata.app.data.ServerInfo
import cn.sonata.app.data.ServerSession
import cn.sonata.app.ui.theme.AppThemeMode
import cn.sonata.app.ui.theme.ThemeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 外观主题 + 服务器管理面板（Material 3 底部 Sheet）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSettingsSheet(
    onDismiss: () -> Unit,
    onDisconnect: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentTheme by ThemeStore.mode.collectAsState()
    var servers by remember { mutableStateOf<List<ServerInfo>>(emptyList()) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val data = SonataApp.store.load()
        servers = data.servers
        activeId = data.activeServerId
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // 1. 外观主题切换区
            Text("外观主题", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    val selected = mode == currentTheme
                    Surface(
                        onClick = { ThemeStore.setMode(context, mode) },
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(18.dp),
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 双色圆点色卡预览（背景 + 主色调）
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(mode.previewBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(mode.previewAccent)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    mode.displayName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    mode.subtitle,
                                    fontSize = 12.sp,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "已选中",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // 2. 服务器管理区
            Text("服务器管理", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))

            servers.forEach { server ->
                val isActive = server.id == activeId
                Surface(
                    onClick = {
                        if (busyId != null || isActive) return@Surface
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
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(18.dp),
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
                            Icon(
                                Icons.Filled.ChevronRight, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val data = SonataApp.store.load()
                                val remaining = data.servers.filter { it.id != server.id }
                                SonataApp.store.save(
                                    data.copy(
                                        servers = remaining,
                                        activeServerId = if (data.activeServerId == server.id)
                                            remaining.firstOrNull()?.id else data.activeServerId
                                    )
                                )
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

            Spacer(Modifier.height(12.dp))
            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onDisconnect()
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("断开当前连接")
            }

            Spacer(Modifier.height(22.dp))

            // 3. 关于与检查更新
            Text("关于与更新", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            AppUpdateCard()
        }
    }
}

private const val RELEASES_PAGE_URL = "https://github.com/Bart222333/sonata/releases"
private const val RELEASES_API_URL = "https://api.github.com/repos/Bart222333/sonata/releases/latest"

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val version: String) : UpdateState
    data class Available(val latestTag: String, val downloadUrl: String) : UpdateState
    data class PrivateOrError(val message: String) : UpdateState
}

@Composable
private fun AppUpdateCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.2.2"
    }
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Sonata", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "当前版本 v$currentVersion",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (state) {
                    UpdateState.Checking -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    else -> FilledTonalButton(
                        onClick = {
                            state = UpdateState.Checking
                            scope.launch {
                                state = checkLatestReleaseAndroid(currentVersion)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Filled.SystemUpdate, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("检查更新", fontSize = 12.5.sp)
                    }
                }
            }

            when (val s = state) {
                UpdateState.Idle, UpdateState.Checking -> Unit
                is UpdateState.UpToDate -> {
                    Text(
                        "✓ 当前已是最新版本 (${s.version})",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                is UpdateState.Available -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "发现新版本 ${s.latestTag}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(
                            onClick = { openUrl(s.downloadUrl) },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("前往下载", fontSize = 12.sp)
                        }
                    }
                }
                is UpdateState.PrivateOrError -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            s.message,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { openUrl(RELEASES_PAGE_URL) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("在浏览器打开 GitHub Releases ›", fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

private suspend fun checkLatestReleaseAndroid(currentVersion: String): UpdateState = withContext(Dispatchers.IO) {
    runCatching {
        val http = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
        val req = Request.Builder()
            .url(RELEASES_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Sonata-Android/$currentVersion")
            .build()
        http.newCall(req).execute().use { resp ->
            if (resp.code == 404 || resp.code == 401 || resp.code == 403) {
                return@withContext UpdateState.PrivateOrError("当前仓库为私有库，无法匿名检查，可直接前往 Releases 页面查看最新版。")
            }
            if (!resp.isSuccessful) {
                return@withContext UpdateState.PrivateOrError("检查失败 (HTTP ${resp.code})，可前往 Releases 页面查看。")
            }
            val body = resp.body?.string() ?: return@withContext UpdateState.PrivateOrError("响应为空")
            val obj = Json { ignoreUnknownKeys = true }.parseToJsonElement(body).jsonObject
            val tag = obj["tag_name"]?.jsonPrimitive?.content ?: return@withContext UpdateState.PrivateOrError("未找到版本信息")
            val htmlUrl = obj["html_url"]?.jsonPrimitive?.content ?: RELEASES_PAGE_URL
            val apkUrl = obj["assets"]?.jsonArray?.firstOrNull {
                it.jsonObject["name"]?.jsonPrimitive?.content?.endsWith(".apk", ignoreCase = true) == true
            }?.jsonObject?.get("browser_download_url")?.jsonPrimitive?.content ?: htmlUrl

            if (isNewerSemver(tag, currentVersion)) {
                UpdateState.Available(tag, apkUrl)
            } else {
                UpdateState.UpToDate(tag)
            }
        }
    }.getOrElse {
        UpdateState.PrivateOrError("网络不可用或超时，可稍后重试或直接打开 Releases 页面。")
    }
}

private fun isNewerSemver(latestTag: String, current: String): Boolean {
    val a = latestTag.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
    val b = current.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
    val len = maxOf(a.size, b.size)
    for (i in 0 until len) {
        val av = a.getOrElse(i) { 0 }
        val bv = b.getOrElse(i) { 0 }
        if (av != bv) return av > bv
    }
    return false
}
