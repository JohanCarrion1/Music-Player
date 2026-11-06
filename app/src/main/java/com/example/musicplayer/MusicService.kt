package com.example.musicplayer

import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.musicplayer.audiofx.AudioFxManager
import com.example.musicplayer.widget.MusicWidgetProvider
import com.example.musicplayer.widget.WidgetState

class MusicService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId("mi_musica_playback")
                .setChannelName(R.string.app_name)
                .build()
                .apply { setSmallIcon(R.drawable.ic_stat_music) },
        )

        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                attachFxIfReady()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) attachFxIfReady()
                syncWidget()
            }
        })

        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            when (intent.action) {
                MusicWidgetProvider.ACTION_PLAY_PAUSE -> mediaSession?.player?.let {
                    it.playWhenReady = !it.playWhenReady
                }
                MusicWidgetProvider.ACTION_NEXT -> mediaSession?.player?.seekToNext()
                MusicWidgetProvider.ACTION_PREVIOUS -> mediaSession?.player?.seekToPrevious()
            }
            syncWidget()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun syncWidget() {
        val player = mediaSession?.player ?: return
        val metadata = player.currentMediaItem?.mediaMetadata
        MusicWidgetProvider.update(
            this,
            WidgetState(
                title = metadata?.title?.toString() ?: "Mi Música",
                artist = metadata?.artist?.toString() ?: "Sin reproducción",
                isPlaying = player.isPlaying,
                hasMedia = player.mediaItemCount > 0,
            ),
        )
    }

    private fun attachFxIfReady() {
        val sid = (mediaSession?.player as? ExoPlayer)?.audioSessionId ?: return
        if (sid == C.AUDIO_SESSION_ID_UNSET) return
        AudioFxManager.attach(sid)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        AudioFxManager.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}