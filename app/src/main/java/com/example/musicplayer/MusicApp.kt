package com.example.musicplayer

import android.app.Application
import com.example.musicplayer.audiofx.AudioFxManager

class MusicApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AudioFxManager.init(this)
    }
}