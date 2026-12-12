package cn.sonata.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.lifecycleScope
import cn.sonata.app.playback.PlayerService
import cn.sonata.app.ui.screens.AppRoot
import cn.sonata.app.ui.theme.SonataTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            // Same-process: the service holds the shared ExoPlayer instance.
        }
        override fun onServiceDisconnected(name: ComponentName?) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(transparent),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(transparent)
        )
        // Restore the active server session.
        lifecycleScope.launch {
            val data = cn.sonata.app.SonataApp.store.load()
            val active = data.servers.find { it.id == data.activeServerId } ?: data.servers.firstOrNull()
            cn.sonata.app.data.ServerSession.apply(active)
        }
        // Start (bind to) the playback service so it survives navigation.
        val intent = Intent(this, PlayerService::class.java)
        bound = runCatching { bindService(intent, connection, Context.BIND_AUTO_CREATE) }.getOrDefault(false)

        setContent {
            SonataTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }

    override fun onDestroy() {
        if (bound) {
            runCatching { unbindService(connection) }
            bound = false
        }
        super.onDestroy()
    }
}