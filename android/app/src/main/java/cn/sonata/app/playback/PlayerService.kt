package cn.sonata.app.playback

import android.app.Notification
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture

/**
 * Media3 playback service. Owns the ExoPlayer instance; the UI binds via
 * [controller].
 */
@OptIn(UnstableApi::class)
class PlayerService : MediaSessionService() {

    companion object {
        var instance: PlayerService? = null
            private set
    }

    var exoPlayer: ExoPlayer? = null
        private set

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer = player
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        @Suppress("MissingPermission")
        runCatching { startForeground(1, buildNotification()) }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun ensureChannel() {
        val channel = android.app.NotificationChannel(
            "playback", "Playback", android.app.NotificationManager.IMPORTANCE_LOW
        )
        (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val player = exoPlayer
        val builder = androidx.core.app.NotificationCompat.Builder(this, "playback")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Sonata")
            .setContentText(player?.mediaMetadata?.title?.toString() ?: "")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
        return builder.build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer ?: return
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mediaSession?.run { player.release(); release(); this@PlayerService.exoPlayer = null }
        mediaSession = null
        instance = null
        super.onDestroy()
    }
}