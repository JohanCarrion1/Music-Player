package com.example.musicplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.musicplayer.MusicService
import com.example.musicplayer.R

data class WidgetState(
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val hasMedia: Boolean,
)

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREVIOUS -> {
                val serviceIntent = Intent(context, MusicService::class.java).apply {
                    this.action = intent.action
                }
                context.startForegroundService(serviceIntent)
                return
            }
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.musicplayer.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.musicplayer.widget.NEXT"
        const val ACTION_PREVIOUS = "com.example.musicplayer.widget.PREVIOUS"

        private val LAST_STATE = java.util.concurrent.atomic.AtomicReference<WidgetState?>(null)

        fun update(context: Context, state: WidgetState) {
            LAST_STATE.set(state)
            if (state.title.isEmpty()) return
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
            ids.forEach { id -> manager.updateAppWidget(id, buildViews(context)) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val state = LAST_STATE.get()
            val title = state?.title ?: "Music Player"
            val artist = state?.artist ?: "Sin reproducción"
            val isPlaying = state?.isPlaying == true
            val hasMedia = state?.hasMedia == true

            val views = RemoteViews(context.packageName, R.layout.music_widget)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)

            val playPauseIcon = if (isPlaying) {
                android.R.drawable.ic_media_pause
            } else {
                android.R.drawable.ic_media_play
            }
            views.setImageViewResource(R.id.widget_play_pause, playPauseIcon)

            fun intentFor(action: String): PendingIntent =
                PendingIntent.getBroadcast(
                    context,
                    0,
                    Intent(context, MusicWidgetProvider::class.java).setAction(action),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

            views.setOnClickPendingIntent(R.id.widget_play_pause, intentFor(ACTION_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_next, intentFor(ACTION_NEXT))
            views.setOnClickPendingIntent(R.id.widget_previous, intentFor(ACTION_PREVIOUS))

            val clickable = if (hasMedia) View.VISIBLE else View.GONE
            views.setViewVisibility(R.id.widget_play_pause, clickable)
            views.setViewVisibility(R.id.widget_next, clickable)
            views.setViewVisibility(R.id.widget_previous, clickable)
            return views
        }
    }
}