package com.example.musicplayer.viewmodel

import android.app.Application
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicplayer.MusicService
import com.example.musicplayer.data.FolderPrefs
import com.example.musicplayer.data.MusicRepository
import com.example.musicplayer.data.Playlist
import com.example.musicplayer.data.PlaylistStore
import com.example.musicplayer.data.Song
import com.example.musicplayer.widget.WidgetState
import com.example.musicplayer.widget.MusicWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val songs: List<Song> = emptyList(),
    val videos: List<Song> = emptyList(),
    val currentQueue: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isShuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val isLoading: Boolean = true,
    val permissionGranted: Boolean = true,
    val playlists: List<Playlist> = emptyList(),
    val excludedFolders: List<String> = emptyList(),
    val folders: List<String> = emptyList(),
    val sleepRemainingMs: Long = 0,
    val error: String? = null,
) {
    val currentSong: Song?
        get() = currentQueue.getOrNull(currentIndex)
}

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)
    private val playlistStore = PlaylistStore(application)
    private val folderPrefs = FolderPrefs(application)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var controller: MediaController? = null
    private var positionJob: Job? = null
    private var sleepTimerJob: Job? = null

    val currentPlayer: Player?
        get() = controller

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromPlayer()
            pushWidgetState(force = true)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            pushWidgetState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(isShuffle = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update { it.copy(error = "No se pudo reproducir esta canción") }
        }
    }

    init {
        viewModelScope.launch {
            bindController()
            refreshLibrary()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(permissionGranted = granted) }
        if (granted) refreshLibrary()
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val excluded = folderPrefs.excludedFolders().toSet()
            val songs = repository.loadSongs(excluded)
            val videos = repository.loadVideos(excluded)
            val folders = repository.loadFolders()
            val playlists = playlistStore.load()
            _uiState.update {
                it.copy(
                    songs = songs,
                    videos = videos,
                    folders = folders,
                    excludedFolders = excluded.toList(),
                    playlists = playlists,
                    isLoading = false,
                    currentQueue = it.currentQueue,
                )
            }
        }
    }

    fun setExcludedFolders(folders: List<String>) {
        folderPrefs.setExcludedFolders(folders)
        refreshLibrary()
    }

    fun playSong(song: Song) {
        playFromQueue(song, _uiState.value.songs)
    }

    fun playVideo(video: Song) {
        enableVideoTrack()
        playFromQueue(video, _uiState.value.videos)
    }

    private fun enableVideoTrack() {
        controller?.let { player ->
            runCatching {
                player.setTrackSelectionParameters(
                    player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                        .build(),
                )
            }
        }
    }

    fun setAudioOnly(enabled: Boolean) {
        controller?.let { player ->
            runCatching {
                player.setTrackSelectionParameters(
                    player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, enabled)
                        .build(),
                )
            }
        }
    }

    fun playPlaylist(playlist: Playlist) {
        playPlaylistFrom(playlist, null)
    }

    fun playPlaylistFrom(playlist: Playlist, startSong: Song?) {
        val ordered = playlist.songIds.mapNotNull { id -> _uiState.value.songs.find { it.id == id } }
        if (ordered.isEmpty()) return
        val first = startSong ?: ordered.first()
        playFromQueue(first, ordered)
    }

    private fun playFromQueue(first: Song, queue: List<Song>) {
        val player = controller ?: return
        val index = queue.indexOf(first).coerceAtLeast(0)
        player.setMediaItems(queue.map { it.toMediaItem() }, index, 0)
        _uiState.update { it.copy(currentQueue = queue, currentIndex = index) }
        player.prepare()
        player.play()
    }

    fun togglePlayback() {
        controller?.let {
            if (it.isPlaying) it.pause() else it.play()
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = viewModelScope.launch {
            var remainingMs = minutes * 60_000L
            while (remainingMs > 0) {
                _uiState.update { it.copy(sleepRemainingMs = remainingMs) }
                remainingMs -= 1000
                delay(1000)
            }
            _uiState.update { it.copy(sleepRemainingMs = 0) }
            controller?.pause()
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _uiState.update { it.copy(sleepRemainingMs = 0) }
    }

    fun next() {
        controller?.seekToNext()
    }

    fun previous() {
        controller?.seekToPrevious()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun toggleFavorite(song: Song) {
        val fav = _uiState.value.playlists.firstOrNull { it.name == "Favoritos" }
        if (fav == null) {
            createPlaylist("Favoritos", song.id)
        } else if (song.id in fav.songIds) {
            removeFromPlaylist(fav.id, song.id)
        } else {
            addToPlaylist(fav.id, song.id)
        }
    }

    fun playQueueIndex(index: Int) {
        controller?.seekTo(index, 0)
    }

    fun toggleShuffle() {
        controller?.let {
            it.shuffleModeEnabled = !it.shuffleModeEnabled
        }
    }

    fun toggleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun createPlaylist(name: String, songId: Long? = null) {
        if (name.isBlank()) return
        val playlist = playlistStore.create(name.trim(), songId)
        _uiState.update { it.copy(playlists = playlistStore.load()) }
    }

    fun addToPlaylist(playlistId: Long, songId: Long) {
        playlistStore.add(playlistId, songId)
        _uiState.update { it.copy(playlists = playlistStore.load()) }
    }

    fun removeFromPlaylist(playlistId: Long, songId: Long) {
        playlistStore.remove(playlistId, songId)
        _uiState.update { it.copy(playlists = playlistStore.load()) }
    }

    fun deletePlaylist(playlistId: Long) {
        playlistStore.delete(playlistId)
        _uiState.update { it.copy(playlists = playlistStore.load()) }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        playlistStore.rename(playlistId, name)
        _uiState.update { it.copy(playlists = playlistStore.load()) }
    }

    fun reorderPlaylist(playlistId: Long, ids: List<Long>) {
        playlistStore.setOrder(playlistId, ids)
        _uiState.update { it.copy(playlists = playlistStore.load()) }
    }

    fun reorderPlaylists(ids: List<Long>) {
        playlistStore.reorderPlaylists(ids)
        _uiState.update { it.copy(playlists = playlistStore.load()) }
    }

    fun importPlaylist(name: String, ids: List<Long>) {
        val playlist = playlistStore.importSongs(name, ids)
        if (playlist != null) {
            _uiState.update { it.copy(playlists = playlistStore.load()) }
        }
    }

    private suspend fun bindController() {
        runCatching {
            val token = SessionToken(
                getApplication(),
                ComponentName(getApplication(), MusicService::class.java),
            )
            val future = MediaController.Builder(getApplication(), token).buildAsync()
            val player = future.await()
            player.addListener(playerListener)
            _uiState.update {
                it.copy(
                    isShuffle = player.shuffleModeEnabled,
                    repeatMode = player.repeatMode,
                )
            }
            controller = player
            if (player.repeatMode == Player.REPEAT_MODE_OFF) {
                player.repeatMode = Player.REPEAT_MODE_ALL
            }
            syncFromPlayer()
            startPositionTicker()
        }.onFailure { error ->
            _uiState.update { it.copy(error = error.message) }
        }
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        positionJob = viewModelScope.launch {
            while (isActive) {
                controller?.let { player ->
                    _uiState.update {
                        it.copy(
                            positionMs = player.currentPosition,
                            durationMs = player.duration.coerceAtLeast(0L),
                        )
                    }
                }
                delay(500)
            }
        }
    }

    private fun syncFromPlayer() {
        controller?.let { player ->
            val queueSize = _uiState.value.currentQueue.size
            _uiState.update {
                it.copy(
                    currentIndex = player.currentMediaItemIndex.coerceIn(0, (queueSize - 1).coerceAtLeast(0)),
                    positionMs = player.currentPosition,
                    durationMs = player.duration.coerceAtLeast(0L),
                )
            }
        }
    }

    private var lastPushedTitle: String? = null
    private var lastPushedPlaying: Boolean? = null

    private fun pushWidgetState(force: Boolean = false) {
        val song = _uiState.value.currentSong ?: return
        val playing = _uiState.value.isPlaying
        if (!force && lastPushedTitle == song.title && lastPushedPlaying == playing) return
        lastPushedTitle = song.title
        lastPushedPlaying = playing
        MusicWidgetProvider.update(
            getApplication(),
            WidgetState(
                title = song.title,
                artist = song.artist,
                isPlaying = playing,
                hasMedia = true,
            ),
        )
    }

    private fun Song.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(albumArtUri)
                    .build(),
            )
            .build()

    override fun onCleared() {
        controller?.removeListener(playerListener)
        positionJob?.cancel()
        controller?.let { runCatching { it.release() } }
        controller = null
        super.onCleared()
    }
}