package cn.sonata.app.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import cn.sonata.app.ui.MainActivity

/**
 * Media3 playback service. Owns the ExoPlayer & MediaSession so system
 * notification shade and lock-screen media controls work natively.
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

        // 使用 Media3 标准媒体通知提供器（自带 MediaStyle、锁屏显示、封面与切歌按钮）
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).build())

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build().apply {
                // 默认开启列表循环，确保播到最后一首或单曲专辑时，锁屏/通知栏始终保留「下一曲」按钮
                repeatMode = androidx.media3.common.Player.REPEAT_MODE_ALL
            }
        exoPlayer = player

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
        mediaSession = session
        addSession(session)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // 只要处于播放或准备播放状态，强制维持前台服务，防止三星 One UI 回收锁屏媒体卡片
        val keepForeground = startInForegroundRequired || session.player.playWhenReady || session.player.isPlaying
        super.onUpdateNotification(session, keepForeground)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer ?: return
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            this@PlayerService.exoPlayer = null
        }
        mediaSession = null
        instance = null
        super.onDestroy()
    }
}