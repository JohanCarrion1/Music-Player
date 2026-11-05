package com.example.musicplayer.data

import android.content.Context

class ThemePrefs(context: Context) {

    private val prefs = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    var darkTheme: Boolean?
        get() = if (prefs.getBoolean("dark_set", false)) prefs.getBoolean("dark", true) else null
        set(value) {
            if (value == null) {
                prefs.edit().remove("dark_set").apply()
            } else {
                prefs.edit().putBoolean("dark_set", true).putBoolean("dark", value).apply()
            }
        }

    var accentIndex: Int
        get() = prefs.getInt("accent_index", 0)
        set(value) {
            prefs.edit().putInt("accent_index", value.coerceIn(0, 5)).apply()
        }
}