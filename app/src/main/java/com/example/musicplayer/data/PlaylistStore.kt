package com.example.musicplayer.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PlaylistStore(context: Context) {

    private val prefs = context.getSharedPreferences("playlists_v1", Context.MODE_PRIVATE)

    fun load(): List<Playlist> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.getJSONObject(index)
                val idsArray = JSONArray(item.getString("ids"))
                Playlist(
                    id = item.getLong("id"),
                    name = item.getString("name"),
                    createdAt = item.getLong("created"),
                    songIds = (0 until idsArray.length()).map { idsArray.getLong(it) },
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun create(name: String, songId: Long? = null): Playlist {
        val items = load().toMutableList()
        val playlist = Playlist(
            id = System.currentTimeMillis(),
            name = name,
            songIds = if (songId != null) listOf(songId) else emptyList(),
        )
        items.add(playlist)
        save(items)
        return playlist
    }

    fun add(playlistId: Long, songId: Long) {
        val items = load().toMutableList()
        val index = items.indexOfFirst { it.id == playlistId }
        if (index == -1) return
        val current = items[index].songIds
        if (current.contains(songId)) return
        items[index] = items[index].copy(songIds = current + songId)
        save(items)
    }

    fun remove(playlistId: Long, songId: Long) {
        val items = load().toMutableList()
        val index = items.indexOfFirst { it.id == playlistId }
        if (index == -1) return
        items[index] = items[index].copy(songIds = items[index].songIds - songId)
        save(items)
    }

    fun rename(playlistId: Long, name: String) {
        val items = load().toMutableList()
        val index = items.indexOfFirst { it.id == playlistId }
        if (index == -1 || name.isBlank()) return
        items[index] = items[index].copy(name = name)
        save(items)
    }

    fun delete(playlistId: Long) {
        save(load().filterNot { it.id == playlistId })
    }

    fun setOrder(playlistId: Long, ids: List<Long>) {
        val items = load().toMutableList()
        val index = items.indexOfFirst { it.id == playlistId }
        if (index == -1) return
        items[index] = items[index].copy(songIds = ids)
        save(items)
    }

    fun reorderPlaylists(orderedIds: List<Long>) {
        val byId = load().associateBy { it.id }
        save(orderedIds.mapNotNull { byId[it] })
    }

    fun importSongs(name: String, ids: List<Long>): Playlist? {
        if (name.isBlank() || ids.isEmpty()) return null
        val playlist = Playlist(
            id = System.currentTimeMillis(),
            name = name.trim(),
            songIds = ids,
        )
        save(load() + playlist)
        return playlist
    }

    private fun save(items: List<Playlist>) {
        val array = JSONArray()
        items.forEach { playlist ->
            val ids = JSONArray()
            playlist.songIds.forEach { ids.put(it) }
            val item = JSONObject()
                .put("id", playlist.id)
                .put("name", playlist.name)
                .put("created", playlist.createdAt)
                .put("ids", ids.toString())
            array.put(item)
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}