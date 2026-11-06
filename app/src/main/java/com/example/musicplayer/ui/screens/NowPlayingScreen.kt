package com.example.musicplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.musicplayer.audiofx.AudioFxManager
import com.example.musicplayer.R
import com.example.musicplayer.data.Song
import com.example.musicplayer.ui.theme.SpotifyBlack
import com.example.musicplayer.ui.theme.SpotifyGreen
import com.example.musicplayer.ui.theme.SpotifySurface
import com.example.musicplayer.ui.util.formatDuration
import com.example.musicplayer.viewmodel.PlayerUiState
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.collectAsState
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Dialog
import com.example.musicplayer.data.AlbumArtProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onStartSleepTimer: (Int) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onToggleFavorite: (Song) -> Unit = {},
    onPlayQueueItem: (Int) -> Unit = {},
) {
    val song = state.currentSong ?: return
    BackHandler(onBack = onBack)

    var dragPosition by remember { mutableStateOf<Float?>(null) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val favPlaylist = state.playlists.firstOrNull { it.name == "Favoritos" }
    val isFavorite = favPlaylist?.songIds?.contains(song.id) == true
    val context = LocalContext.current
    var artColor by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(song.albumArtUri) {
        artColor = if (song.albumArtUri != null) {
            withContext(Dispatchers.IO) { AlbumArtProvider.dominantColor(context, song.albumArtUri) }
        } else {
            null
        }
    }
    val fxSettings by AudioFxManager.settings.collectAsState()
    val duration = state.durationMs.coerceAtLeast(1L)
    val sliderValue = (dragPosition ?: state.positionMs.toFloat()).coerceIn(0f, duration.toFloat())

    val bgColor = artColor?.let { lerp(Color(0xFF161616), it, 0.22f) } ?: Color(0xFF161616)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Cerrar",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onToggleFavorite(song) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorito",
                        tint = if (isFavorite) SpotifyGreen else Color(0xFFB3B3B3),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Más opciones",
                            tint = Color.White,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Ecualizador") },
                            onClick = {
                                menuOpen = false
                                showEqualizer = true
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (state.sleepRemainingMs > 0) {
                                        "Temporizador: ${state.sleepRemainingMs / 60_000 + 1} min"
                                    } else {
                                        "Temporizador de sueño"
                                    },
                                )
                            },
                            onClick = {
                                menuOpen = false
                                showSleepDialog = true
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = bgColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_stat_music),
                    contentDescription = null,
                    tint = SpotifyGreen,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Mi Música",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9E9E9E),
                )
            }

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                NowPlayingArt(song)
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = song.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFB3B3B3),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            Slider(
                value = sliderValue,
                onValueChange = { dragPosition = it },
                onValueChangeFinished = {
                    dragPosition?.let { onSeek(it.toLong()) }
                    dragPosition = null
                },
                valueRange = 0f..duration.toFloat(),
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = artColor ?: SpotifyGreen,
                    inactiveTrackColor = Color(0xFF535353),
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDuration(state.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB3B3B3),
                )
                Text(
                    text = formatDuration(duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB3B3B3),
                )
            }

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Aleatorio",
                        tint = if (state.isShuffle) SpotifyGreen else Color(0xFFB3B3B3),
                    )
                }
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(SpotifyGreen, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = onTogglePlay, modifier = Modifier.size(72.dp)) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir o pausar",
                            tint = Color.Black,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Siguiente",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
                IconButton(onClick = onRepeat) {
                    Icon(
                        imageVector = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = "Repetir",
                        tint = if (state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) {
                            SpotifyGreen
                        } else {
                            Color(0xFFB3B3B3)
                        },
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showQueue = true }) {
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = "Cola de reproducción",
                        tint = Color(0xFFB3B3B3),
                    )
                }
                IconButton(
                    onClick = { showEqualizer = true },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = "Ecualizador",
                        tint = Color(0xFFB3B3B3),
                    )
                }
                IconButton(onClick = onOpenLyrics) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Letra",
                        tint = Color(0xFFB3B3B3),
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Slider(
                        value = ((fxSettings.volumeBoost - 100) / 100f).coerceIn(0f, 1f),
                        onValueChange = {
                            AudioFxManager.setVolumeBoost(100 + (it * 100f).toInt())
                        },
                        modifier = Modifier.width(80.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color(0xFF535353),
                        ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${fxSettings.volumeBoost}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.width(44.dp),
                    )
                }
                IconButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Escuchando \"${song.title}\" — ${song.artist}",
                        )
                    }
                    context.startActivity(Intent.createChooser(send, "Compartir"))
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Compartir",
                        tint = Color(0xFFB3B3B3),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showEqualizer) {
        EqualizerSheet(onDismiss = { showEqualizer = false })
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingMs = state.sleepRemainingMs,
            onStart = onStartSleepTimer,
            onCancel = onCancelSleepTimer,
            onDismiss = { showSleepDialog = false },
        )
    }

    if (showQueue) {
        Dialog(onDismissRequest = { showQueue = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF181818),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 16.dp),
                ) {
                    Text(
                        text = "Cola de reproducción",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    Column(
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        state.currentQueue.forEachIndexed { index, qSong ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPlayQueueItem(index)
                                        showQueue = false
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = qSong.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (index == state.currentIndex) SpotifyGreen else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = qSong.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB3B3B3),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (index == state.currentIndex && state.isPlaying) {
                                    Icon(
                                        imageVector = Icons.Rounded.Equalizer,
                                        contentDescription = null,
                                        tint = SpotifyGreen,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingArt(song: Song) {
    val artUri = song.albumArtUri
    if (artUri != null) {
        AsyncImage(
            model = artUri,
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop,
            fallback = ColorPainter(Color(0xFF333333)),
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF333333)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color(0xFFB3B3B3),
                modifier = Modifier.size(96.dp),
            )
        }
    }
}

@Composable
private fun SleepTimerButton(
    remainingMs: Long,
    onStart: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = "Temporizador de sueño",
                modifier = Modifier.size(20.dp),
            )
        }
        if (remainingMs > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)),
            ) {
                Text(
                    text = "${(remainingMs / 60_000) + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
    }
    if (open) {
        SleepTimerDialog(
            remainingMs = remainingMs,
            onStart = { minutes ->
                open = false
                onStart(minutes)
            },
            onCancel = {
                open = false
                onCancel()
            },
            onDismiss = { open = false },
        )
    }
}

@Composable
private fun SleepTimerDialog(
    remainingMs: Long,
    onStart: (Int) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Temporizador de sueño") },
        text = {
            Column {
                if (remainingMs > 0) {
                    Text(
                        text = "Restante: ${formatDuration(remainingMs)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                val options = listOf(5, 10, 15, 30, 45, 60)
                options.forEach { minutes ->
                    TextButton(
                        onClick = { onStart(minutes) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("$minutes minutos")
                    }
                }
            }
        },
        confirmButton = {
            if (remainingMs > 0) {
                TextButton(onClick = onCancel) {
                    Text("Apagar temporizador")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
        shape = RoundedCornerShape(24.dp),
    )
}