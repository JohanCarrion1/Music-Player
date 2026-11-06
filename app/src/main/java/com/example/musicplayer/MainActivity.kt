package com.example.musicplayer

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.musicplayer.data.Playlist
import com.example.musicplayer.data.Song
import com.example.musicplayer.data.ThemePrefs
import com.example.musicplayer.ui.screens.EditTagsDialog
import com.example.musicplayer.ui.screens.HomeScreen
import com.example.musicplayer.ui.screens.LyricsScreen
import com.example.musicplayer.ui.screens.NowPlayingScreen
import com.example.musicplayer.ui.screens.SettingsSheet
import com.example.musicplayer.ui.screens.VideoScreen
import com.example.musicplayer.data.AlbumArtProvider
import com.example.musicplayer.ui.theme.MusicPlayerTheme
import com.example.musicplayer.ui.theme.AccentPurple
import com.example.musicplayer.viewmodel.PlayerViewModel
import com.example.musicplayer.viewmodel.PlayerUiState
import com.example.musicplayer.ui.theme.AccentName

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MusicPlayerApp()
        }
    }
}

@Composable
private fun MusicPlayerApp(viewModel: PlayerViewModel = viewModel()) {
    val context = LocalContext.current
    val themePrefs = remember { ThemePrefs(context) }
    var darkSetting by remember { mutableStateOf(themePrefs.darkTheme) }
    var accentIndex by remember { mutableStateOf(themePrefs.accentIndex) }
    val systemDark = isSystemInDarkTheme()

    val currentArt = viewModel.uiState.value.currentSong?.albumArtUri
    var dynamicAccent by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(currentArt) {
        dynamicAccent = if (currentArt != null) {
            withContext(Dispatchers.IO) {
                AlbumArtProvider.dominantColor(context, currentArt)
            }
        } else {
            null
        }
    }

    val accentColor = if (accentIndex >= 5) (dynamicAccent ?: AccentPurple) else null

    MusicPlayerTheme(
        darkTheme = darkSetting ?: systemDark,
        accentIndex = accentIndex.coerceIn(0, 4),
        accentColor = accentColor,
    ) {
        MusicPlayerContent(
            viewModel = viewModel,
            themePrefs = themePrefs,
            darkSetting = darkSetting,
            accentIndex = accentIndex,
            onSetDark = {
                darkSetting = it
                themePrefs.darkTheme = it
            },
            onSetAccent = {
                accentIndex = it
                themePrefs.accentIndex = it
            },
        )
    }
}

@Composable
private fun MusicPlayerContent(
    viewModel: PlayerViewModel,
    themePrefs: ThemePrefs,
    darkSetting: Boolean?,
    accentIndex: Int,
    onSetDark: (Boolean?) -> Unit,
    onSetAccent: (Int) -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Song?>(null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var notifDenied by remember { mutableStateOf(false) }

    val audioPermission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // Opcional: la notificación se muestra si se concede el permiso
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (ContextCompat.checkSelfPermission(context, audioPermission)
            != PackageManager.PERMISSION_GRANTED
        ) {
            audioLauncher.launch(audioPermission)
        }
        notifDenied = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
    }

    if (notifDenied) {
        AlertDialog(
            onDismissRequest = { notifDenied = false },
            title = { Text("Activa las notificaciones") },
            text = {
                Text(
                    "Para ver la canción en el panel de notificaciones y en el control de medios " +
                        "de One UI (arriba y al deslizar), activa las notificaciones de Mi Música.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    notifDenied = false
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }) {
                    Text("Activar")
                }
            },
            dismissButton = {
                TextButton(onClick = { notifDenied = false }) {
                    Text("Ahora no")
                }
            },
        )
    }

    val lyricsSong = state.currentSong
    if (showLyrics && lyricsSong != null && !lyricsSong.isVideo) {
        LyricsScreen(
            song = lyricsSong,
            positionMs = state.positionMs,
            onBack = { showLyrics = false },
        )
        return
    }

    if (showNowPlaying && state.currentSong != null) {
        val currentSong = state.currentSong!!
        if (currentSong.isVideo) {
            VideoScreen(
                title = currentSong.title,
                player = viewModel.currentPlayer,
                onBack = { showNowPlaying = false },
                onAudioOnlyChanged = viewModel::setAudioOnly,
            )
        } else {
            NowPlayingScreen(
                state = state,
                onBack = { showNowPlaying = false },
                onTogglePlay = viewModel::togglePlayback,
                onNext = viewModel::next,
                onPrevious = viewModel::previous,
                onSeek = viewModel::seekTo,
                onShuffle = viewModel::toggleShuffle,
                onRepeat = viewModel::toggleRepeat,
                onOpenLyrics = { showLyrics = true },
                onStartSleepTimer = viewModel::startSleepTimer,
                onCancelSleepTimer = viewModel::cancelSleepTimer,
                onToggleFavorite = viewModel::toggleFavorite,
                onPlayQueueItem = viewModel::playQueueIndex,
            )
        }
    } else {
        HomeScreen(
            state = state,
            onRefresh = viewModel::refreshLibrary,
            onPlaySong = viewModel::playSong,
            onPlayVideo = viewModel::playVideo,
            onPlayPlaylist = { playlist: Playlist, song: Song? ->
                if (song == null) {
                    viewModel.playPlaylist(playlist)
                } else {
                    viewModel.playPlaylistFrom(playlist, song)
                }
            },
            onCreatePlaylist = viewModel::createPlaylist,
            onAddToPlaylist = viewModel::addToPlaylist,
            onRemoveFromPlaylist = viewModel::removeFromPlaylist,
            onDeletePlaylist = viewModel::deletePlaylist,
            onRenamePlaylist = viewModel::renamePlaylist,
            onReorderPlaylists = viewModel::reorderPlaylists,
            onReorderPlaylist = viewModel::reorderPlaylist,
            onImportPlaylist = viewModel::importPlaylist,
            onRequestPermission = { audioLauncher.launch(audioPermission) },
            onTogglePlay = viewModel::togglePlayback,
            onNext = viewModel::next,
            onOpenPlayer = { showNowPlaying = true },
            onEditTags = { editTarget = it },
            onExcludedChanged = viewModel::setExcludedFolders,
            onOpenSettings = { settingsOpen = true },
        )
    }

    if (settingsOpen) {
        SettingsSheet(
            darkSetting = darkSetting,
            accentIndex = accentIndex,
            onSetDark = onSetDark,
            onSetAccent = onSetAccent,
            onDismiss = { settingsOpen = false },
        )
    }

    editTarget?.let { song ->
        EditTagsDialog(
            song = song,
            onDismiss = { editTarget = null },
            onSaved = {
                viewModel.refreshLibrary()
                editTarget = null
            },
        )
    }
}