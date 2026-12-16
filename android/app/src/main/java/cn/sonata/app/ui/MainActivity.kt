package cn.sonata.app.ui

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import cn.sonata.app.playback.PlayerService
import cn.sonata.app.ui.screens.AppRoot
import cn.sonata.app.ui.theme.SonataTheme
import cn.sonata.app.ui.theme.ThemeStore
import cn.sonata.app.ui.theme.isEffectiveDarkTheme
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 用户授权后，Media3 通知与锁屏媒体控制自动生效 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(transparent),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(transparent)
        )

        // Android 13+ 动态申请通知权限，否则通知栏和锁屏媒体控件会被系统拦截
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Restore the active server session.
        lifecycleScope.launch {
            val data = cn.sonata.app.SonataApp.store.load()
            val active = data.servers.find { it.id == data.activeServerId } ?: data.servers.firstOrNull()
            cn.sonata.app.data.ServerSession.apply(active)
        }

        // 通过 Media3 MediaController 连接 PlayerService，确保激活 MediaNotificationManager 与锁屏卡片
        val sessionToken = SessionToken(this, ComponentName(this, PlayerService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()

        ThemeStore.init(this)

        setContent {
            val themeMode by ThemeStore.mode.collectAsState()
            val isDark = isEffectiveDarkTheme(themeMode)
            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    androidx.activity.SystemBarStyle.dark(transparent)
                } else {
                    androidx.activity.SystemBarStyle.light(transparent, transparent)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            SonataTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onDestroy()
    }
}