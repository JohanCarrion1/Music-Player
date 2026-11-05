package com.example.musicplayer.data

import android.content.Context

class FolderPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("folder_config", Context.MODE_PRIVATE)

    fun excludedFolders(): List<String> =
        prefs.getStringSet("excluded_folders", emptySet()).orEmpty().toList()

    fun setExcludedFolders(folders: List<String>) {
        prefs.edit().putStringSet("excluded_folders", folders.toSet()).apply()
    }

    fun removeExcluded(folder: String) {
        val updated = excludedFolders().filterNot { it == folder }
        setExcludedFolders(updated)
    }
}