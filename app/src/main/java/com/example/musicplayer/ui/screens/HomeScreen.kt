package com.example.musicplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.musicplayer.R
import com.example.musicplayer.data.M3uStore
import com.example.musicplayer.data.Playlist
import com.example.musicplayer.data.Song
import com.example.musicplayer.ui.components.PlayerBar
import com.example.musicplayer.ui.components.ReorderableList
import com.example.musicplayer.ui.theme.SpotifyBlack
import com.example.musicplayer.ui.theme.SpotifyCard
import com.example.musicplayer.ui.theme.SpotifyGreen
import com.example.musicplayer.ui.theme.SpotifySurface
import com.example.musicplayer.ui.theme.PaletteOne
import com.example.musicplayer.ui.theme.PaletteTwo
import com.example.musicplayer.ui.theme.PaletteThree
import com.example.musicplayer.ui.theme.PaletteFour
import com.example.musicplayer.ui.theme.PaletteFive
import com.example.musicplayer.ui.util.formatDuration
import com.example.musicplayer.viewmodel.PlayerUiState
import kotlinx.coroutines.launch

private val ArtPalettes = listOf(PaletteOne, PaletteTwo, PaletteThree, PaletteFour, PaletteFive)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: PlayerUiState,
    onRefresh: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlayVideo: (Song) -> Unit,
    onPlayPlaylist: (Playlist, Song?) -> Unit,
    onCreatePlaylist: (String, Long?) -> Unit,
    onAddToPlaylist: (Long, Long) -> Unit,
    onRemoveFromPlaylist: (Long, Long) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onReorderPlaylists: (List<Long>) -> Unit,
    onReorderPlaylist: (Long, List<Long>) -> Unit,
    onImportPlaylist: (String, List<Long>) -> Unit,
    onRequestPermission: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit,
    onEditTags: (Song) -> Unit,
    onExcludedChanged: (List<String>) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    if (!state.permissionGranted) {
        PermissionScreen(onRequest = onRequestPermission)
        return
    }

    var tab by rememberSaveable { mutableStateOf(0) }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var settingsMenuOpen by remember { mutableStateOf(false) }
    var createDialogOpen by rememberSaveable { mutableStateOf(false) }
    var createForSongId by remember { mutableStateOf<Long?>(null) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var sortCriterion by rememberSaveable { mutableStateOf("title") }

    Scaffold(
        containerColor = SpotifyBlack,
        bottomBar = {
            state.currentSong?.let { song ->
                PlayerBar(
                    song = song,
                    isPlaying = state.isPlaying,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onClick = onOpenPlayer,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SpotifyBlack)
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            Text(
                text = stringResource(R.string.music_library),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
                IconButton(onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) searchQuery = ""
                }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { settingsMenuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Más opciones", tint = Color.White)
                    }
                    DropdownMenu(expanded = settingsMenuOpen, onDismissRequest = { settingsMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Ajustes") },
                            onClick = {
                                settingsMenuOpen = false
                                onOpenSettings()
                            },
                        )
                    }
                }
            }
            if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                placeholder = { Text(stringResource(R.string.search_placeholder), color = Color(0xFFB3B3B3)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFFB3B3B3)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SpotifyGreen,
                    unfocusedBorderColor = Color(0xFF535353),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = SpotifyGreen,
                ),
            )
            Spacer(Modifier.height(8.dp))
            }
            ScrollableTabRow(
                selectedTabIndex = tab,
                edgePadding = 8.dp,
                containerColor = SpotifyBlack,
                contentColor = Color.White,
                indicator = {},
                divider = {},
            ) {
                Tab(
                    selected = tab == 0,
                    onClick = {
                        tab = 0
                        selectedPlaylist = null
                    },
                    selectedContentColor = Color.Black,
                    unselectedContentColor = Color.White,
                    modifier = if (tab == 0) {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyGreen)
                    } else {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyCard)
                    },
                    text = { Text("Videos", modifier = Modifier.padding(horizontal = 4.dp)) },
                )
                Tab(
                    selected = tab == 1,
                    onClick = {
                        tab = 1
                        selectedPlaylist = null
                    },
                    selectedContentColor = Color.Black,
                    unselectedContentColor = Color.White,
                    modifier = if (tab == 1) {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyGreen)
                    } else {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyCard)
                    },
                    text = { Text(stringResource(R.string.songs), modifier = Modifier.padding(horizontal = 4.dp)) },
                )
                Tab(
                    selected = tab == 2,
                    onClick = {
                        tab = 2
                        selectedPlaylist = null
                    },
                    selectedContentColor = Color.Black,
                    unselectedContentColor = Color.White,
                    modifier = if (tab == 2) {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyGreen)
                    } else {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyCard)
                    },
                    text = { Text(stringResource(R.string.playlists), modifier = Modifier.padding(horizontal = 4.dp)) },
                )
                Tab(
                    selected = tab == 3,
                    onClick = {
                        tab = 3
                        selectedPlaylist = null
                    },
                    selectedContentColor = Color.Black,
                    unselectedContentColor = Color.White,
                    modifier = if (tab == 3) {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyGreen)
                    } else {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyCard)
                    },
                    text = { Text("Carpetas", modifier = Modifier.padding(horizontal = 4.dp)) },
                )
                Tab(
                    selected = tab == 4,
                    onClick = {
                        tab = 4
                        selectedPlaylist = null
                    },
                    selectedContentColor = Color.Black,
                    unselectedContentColor = Color.White,
                    modifier = if (tab == 4) {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyGreen)
                    } else {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyCard)
                    },
                    text = { Text("Artistas", modifier = Modifier.padding(horizontal = 4.dp)) },
                )
                Tab(
                    selected = tab == 5,
                    onClick = {
                        tab = 5
                        selectedPlaylist = null
                    },
                    selectedContentColor = Color.Black,
                    unselectedContentColor = Color.White,
                    modifier = if (tab == 5) {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyGreen)
                    } else {
                        Modifier.clip(RoundedCornerShape(50)).background(SpotifyCard)
                    },
                    text = { Text("Álbumes", modifier = Modifier.padding(horizontal = 4.dp)) },
                )
            }

            val filtered = remember(state.songs, searchQuery) {
                if (searchQuery.isBlank()) {
                    state.songs
                } else {
                    val q = searchQuery.trim().lowercase()
                    state.songs.filter {
                        it.title.lowercase().contains(q) ||
                            it.artist.lowercase().contains(q) ||
                            it.album.lowercase().contains(q)
                    }
                }
            }

            val filteredVideos = remember(state.videos, searchQuery) {
                if (searchQuery.isBlank()) {
                    state.videos
                } else {
                    val q = searchQuery.trim().lowercase()
                    state.videos.filter { it.title.lowercase().contains(q) }
                }
            }

            val sortedSongs = remember(filtered, sortCriterion) {
                when (sortCriterion) {
                    "artist" -> filtered.sortedBy { it.artist.lowercase() }
                    "album" -> filtered.sortedBy { it.album.lowercase() }
                    "recent" -> filtered.sortedByDescending { it.dateAddedMs ?: 0L }
                    else -> filtered.sortedBy { it.title.lowercase() }
                }
            }

            when (tab) {
                0 -> SongsContent(
                    state = state,
                    songs = filteredVideos,
                    onPlay = onPlayVideo,
                    onAddToPlaylist = { playlist, song -> onAddToPlaylist(playlist.id, song.id) },
                    onNewPlaylist = { song ->
                        createForSongId = song.id
                        createDialogOpen = true
                    },
                    onEditTags = onEditTags,
                )

                1 -> Column {
                    SortMenuRow(
                        current = sortCriterion,
                        onChange = { sortCriterion = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                    SongsContent(
                        state = state,
                        songs = sortedSongs,
                        onPlay = onPlaySong,
                        onAddToPlaylist = { playlist, song -> onAddToPlaylist(playlist.id, song.id) },
                        onNewPlaylist = { song ->
                            createForSongId = song.id
                            createDialogOpen = true
                        },
                        onEditTags = onEditTags,
                    )
                }

                2 -> PlaylistsContent(
                    state = state,
                    selected = selectedPlaylist,
                    onBack = { selectedPlaylist = null },
                    onSelect = { selectedPlaylist = it },
                    onPlay = { playlist, song -> onPlayPlaylist(playlist, song) },
                    onNewPlaylist = {
                        createForSongId = null
                        createDialogOpen = true
                    },
                    onRename = { renameTarget = it },
                    onDelete = { playlist -> onDeletePlaylist(playlist.id) },
                    onRemoveFromPlaylist = { playlistId, songId ->
                        onRemoveFromPlaylist(playlistId, songId)
                    },
                    onReorderPlaylists = { ids -> onReorderPlaylists(ids) },
                    onReorderPlaylist = { playlistId, ids -> onReorderPlaylist(playlistId, ids) },
                    onImportPlaylist = { name, ids -> onImportPlaylist(name, ids) },
                )

                3 -> FoldersContent(
                    state = state,
                    onPlayItem = { song ->
                        if (song.isVideo) onPlayVideo(song) else onPlaySong(song)
                    },
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onOpenPlayer = onOpenPlayer,
                    onAddToPlaylist = { playlist, song ->
                        onAddToPlaylist(playlist.id, song.id)
                    },
                    onNewPlaylist = { song ->
                        createForSongId = song.id
                        createDialogOpen = true
                    },
                    onEditTags = onEditTags,
                    onExcludedChanged = { folders -> onExcludedChanged(folders) },
                    onRefresh = onRefresh,
                )

                4 -> ArtistsContent(
                    state = state,
                    songs = filtered,
                    onPlay = onPlaySong,
                    onAddToPlaylist = { playlist, song -> onAddToPlaylist(playlist.id, song.id) },
                    onNewPlaylist = { song ->
                        createForSongId = song.id
                        createDialogOpen = true
                    },
                    onEditTags = onEditTags,
                )

                else -> AlbumsContent(
                    state = state,
                    songs = filtered,
                    onPlay = onPlaySong,
                    onAddToPlaylist = { playlist, song -> onAddToPlaylist(playlist.id, song.id) },
                    onNewPlaylist = { song ->
                        createForSongId = song.id
                        createDialogOpen = true
                    },
                    onEditTags = onEditTags,
                )
            }
        }
    }

    if (createDialogOpen) {
        PlaylistNameDialog(
            title = stringResource(R.string.new_playlist),
            initialValue = "",
            confirmText = stringResource(R.string.create),
            onConfirm = { name ->
                onCreatePlaylist(name, createForSongId)
                createForSongId = null
                createDialogOpen = false
            },
            onDismiss = {
                createForSongId = null
                createDialogOpen = false
            },
        )
    }

    renameTarget?.let { playlist ->
        PlaylistNameDialog(
            title = stringResource(R.string.rename_playlist),
            initialValue = playlist.name,
            confirmText = stringResource(R.string.save),
            onConfirm = { name ->
                onRenamePlaylist(playlist.id, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }
}

@Composable
private fun SongsContent(
    state: PlayerUiState,
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onAddToPlaylist: (Playlist, Song) -> Unit,
    onNewPlaylist: (Song) -> Unit,
    onEditTags: (Song) -> Unit,
) {
    when {
        state.isLoading && state.songs.isEmpty() -> LoadingBox()
        songs.isEmpty() -> EmptyState(
            title = stringResource(R.string.empty_library_title),
            message = stringResource(R.string.empty_library_message),
        )

        else -> LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        ) {
            items(songs, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    isCurrent = state.currentSong?.id == song.id,
                    onPlay = { onPlay(song) },
                    playlists = state.playlists,
                    onAddToPlaylist = { playlist -> onAddToPlaylist(playlist, song) },
                    onNewPlaylist = { onNewPlaylist(song) },
                    onEditTags = { onEditTags(song) },
                )
            }
        }
    }
}

@Composable
private fun SortMenuRow(
    current: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val label = when (current) {
        "artist" -> "Artista"
        "album" -> "Álbum"
        "recent" -> "Añadidos recientes"
        else -> "Título"
    }
    Box(modifier = modifier.zIndex(1000f)) {
        TextButton(onClick = { open = true }) {
            Icon(
                imageVector = Icons.Rounded.Sort,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Ordenar por: $label")
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
            )
        }
        if (open) {
            Popup(
                popupPositionProvider = SortMenuPosition,
                onDismissRequest = { open = false },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                ),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        listOf(
                            "title" to "Título",
                            "artist" to "Artista",
                            "album" to "Álbum",
                            "recent" to "Añadidos recientes",
                        ).forEach { (key, name) ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    onChange(key)
                                    open = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private object SortMenuPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val margin = 8
        val x = anchorBounds.left.coerceIn(
            margin,
            (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin),
        )
        val belowY = anchorBounds.bottom + margin
        val fitsBelow = belowY + popupContentSize.height <= windowSize.height - margin
        val y = if (fitsBelow) {
            belowY
        } else {
            (anchorBounds.top - popupContentSize.height - margin).coerceAtLeast(margin)
        }
        return IntOffset(x, y)
    }
}

@Composable
private fun AlbumsContent(
    state: PlayerUiState,
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onAddToPlaylist: (Playlist, Song) -> Unit,
    onNewPlaylist: (Song) -> Unit,
    onEditTags: (Song) -> Unit = {},
) {
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    val albumSongs = songs.filter { it.album == selectedAlbum }

    if (selectedAlbum != null) {
        CollectionHeader(
            title = selectedAlbum!!,
            subtitle = "${albumSongs.size} canciones",
            onBack = { selectedAlbum = null },
        )
        SongsContent(
            state = state,
            songs = albumSongs,
            onPlay = onPlay,
            onAddToPlaylist = onAddToPlaylist,
            onNewPlaylist = onNewPlaylist,
            onEditTags = onEditTags,
        )
        return
    }

    val albums = remember(songs) {
        songs.groupBy { it.album }.entries.sortedBy { it.key.lowercase() }
    }
    if (albums.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.empty_library_title),
            message = stringResource(R.string.empty_library_message),
        )
        return
    }

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        items(albums, key = { it.key }) { (album, items) ->
            val first = items.first()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedAlbum = album }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongArt(
                    artUri = first.albumArtUri,
                    title = first.title,
                    size = 52.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${items.size} ${if (items.size == 1) "canción" else "canciones"} · ${items.first().artist}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistsContent(
    state: PlayerUiState,
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onAddToPlaylist: (Playlist, Song) -> Unit,
    onNewPlaylist: (Song) -> Unit,
    onEditTags: (Song) -> Unit = {},
) {
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    val artistSongs = songs.filter { it.artist == selectedArtist }

    if (selectedArtist != null) {
        CollectionHeader(
            title = selectedArtist!!,
            subtitle = "${artistSongs.size} canciones",
            onBack = { selectedArtist = null },
        )
        SongsContent(
            state = state,
            songs = artistSongs,
            onPlay = onPlay,
            onAddToPlaylist = onAddToPlaylist,
            onNewPlaylist = onNewPlaylist,
            onEditTags = onEditTags,
        )
        return
    }

    val artists = remember(songs) {
        songs.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }
    }
    if (artists.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.empty_library_title),
            message = stringResource(R.string.empty_library_message),
        )
        return
    }

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        items(artists, key = { it.key }) { (artist, items) ->
            val first = items.first()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedArtist = artist }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(52.dp / 2))
                        .background(Brush.linearGradient(artGradient(artist))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (items.size == 1) "1 canción" else "${items.size} canciones",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Rounded.ArrowBack, contentDescription = "Volver")
        }
        Column(modifier = Modifier.padding(start = 4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaylistsContent(
    state: PlayerUiState,
    selected: Playlist?,
    onBack: () -> Unit,
    onSelect: (Playlist) -> Unit,
    onPlay: (Playlist, Song?) -> Unit,
    onNewPlaylist: () -> Unit,
    onRename: (Playlist) -> Unit,
    onDelete: (Playlist) -> Unit,
    onRemoveFromPlaylist: (Long, Long) -> Unit,
    onReorderPlaylists: (List<Long>) -> Unit,
    onReorderPlaylist: (Long, List<Long>) -> Unit,
    onImportPlaylist: (String, List<Long>) -> Unit,
) {
    val context = LocalContext.current
    val m3u = remember(context) { M3uStore(context) }
    val scope = rememberCoroutineScope()
    fun toast(message: String) {
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val parsed = m3u.parsePlaylist(uri, null)
                if (parsed == null) {
                    toast("No se encontraron canciones en el archivo .m3u")
                } else {
                    onImportPlaylist(parsed.first, parsed.second)
                    toast("Playlist \"${parsed.first}\" importada (${parsed.second.size} canciones)")
                }
            }
        }
    }

    var reorderLists by remember { mutableStateOf(false) }
    var formsWarning by remember { mutableStateOf(false) }

    if (selected != null) {
        PlaylistDetail(
            state = state,
            playlist = selected,
            onBack = onBack,
            onPlayAll = { onPlay(selected, null) },
            onPlaySong = { song -> onPlay(selected, song) },
            onRemoveSong = { song -> onRemoveFromPlaylist(selected.id, song.id) },
            onReorder = { ids -> onReorderPlaylist(selected.id, ids) },
            onExport = {
                scope.launch {
                    val ok = m3u.exportPlaylist(selected, state.songs)
                    formsWarning = !ok
                }
            },
        )
        return
    }

    if (state.playlists.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            EmptyState(
                title = stringResource(R.string.empty_playlists_title),
                message = stringResource(R.string.empty_playlists_message),
            )
            Button(onClick = onNewPlaylist) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.new_playlist))
            }
            TextButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Importar .m3u")
            }
            Spacer(Modifier.weight(1.4f))
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onNewPlaylist,
                modifier = Modifier.weight(1f).height(40.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.new_playlist))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Importar .m3u")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { reorderLists = !reorderLists }) {
                Icon(
                    imageVector = if (reorderLists) Icons.Rounded.Done else Icons.Rounded.SwapVert,
                    contentDescription = null,
                )
                Spacer(Modifier.width(6.dp))
                Text(if (reorderLists) "Hecho" else "Reordenar")
            }
        }
        Spacer(Modifier.height(4.dp))

        if (reorderLists) {
            var order by remember { mutableStateOf(state.playlists.map { it.id }) }
            ReorderableList(
                items = order,
                itemKey = { it },
                onMove = { from, to ->
                    order = order.toMutableList().apply { add(to, removeAt(from)) }
                },
            ) { _, id ->
                val playlist = state.playlists.firstOrNull { it.id == id }
                if (playlist != null) {
                    ReorderRow(
                        title = playlist.name,
                        subtitle = if (playlist.songIds.size == 1) "1 canción" else "${playlist.songIds.size} canciones",
                    )
                }
            }
            TextButton(
                onClick = {
                    onReorderPlaylists(order)
                    reorderLists = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Text("Guardar orden")
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                gridItems(state.playlists, key = { it.id }) { playlist ->
                    PlaylistCard(
                        playlist = playlist,
                        songs = state.songs,
                        onClick = { onSelect(playlist) },
                        onRename = { onRename(playlist) },
                        onDelete = { onDelete(playlist) },
                    )
                }
            }
        }
    }

    if (formsWarning) {
        AlertDialog(
            onDismissRequest = { formsWarning = false },
            title = { Text("No exportado") },
            text = { Text("No se pudo exportar: la playlist está vacía o las canciones no tienen ruta de archivo.") },
            confirmButton = {
                TextButton(onClick = { formsWarning = false }) {
                    Text("OK")
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
private fun ReorderRow(
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Mantener pulsado para mover",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaylistDetail(
    state: PlayerUiState,
    playlist: Playlist,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onRemoveSong: (Song) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onExport: () -> Unit,
) {
    var reorderMode by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var exportDone by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Volver")
            }
            Text(
                text = if (reorderMode) "Reordenar canciones" else playlist.name,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (reorderMode) {
                TextButton(
                    onClick = {
                        onReorder(playlist.songIds)
                        reorderMode = false
                    },
                ) {
                    Text("Hecho")
                }
            } else {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Opciones")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Reordenar canciones") },
                            leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                reorderMode = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Exportar .m3u") },
                            leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onExport()
                                exportDone = true
                            },
                        )
                    }
                }
            }
        }

        val songs = remember(playlist, state.songs) {
            playlist.songIds.mapNotNull { id -> state.songs.find { it.id == id } }
        }

        if (songs.isEmpty()) {
            EmptyState(
                title = "Playlist vacía",
                message = "Añade canciones desde el menú de cada tema.",
            )
            return
        }

        if (reorderMode) {
            var order by remember { mutableStateOf(playlist.songIds) }
            ReorderableList(
                items = order,
                itemKey = { it },
                onMove = { from, to ->
                    order = order.toMutableList().apply { add(to, removeAt(from)) }
                },
            ) { _, id ->
                val song = songs.firstOrNull { it.id == id }
                if (song != null) {
                    ReorderRow(title = song.title, subtitle = "${song.artist} • ${song.album}")
                }
            }
            TextButton(
                onClick = {
                    onReorder(order)
                    reorderMode = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Text("Guardar orden")
            }
            return@Column
        }

        Button(
            onClick = onPlayAll,
            enabled = songs.isNotEmpty(),
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.play_all))
        }

        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
        ) {
            items(songs, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    isCurrent = state.currentSong?.id == song.id,
                    onPlay = { onPlaySong(song) },
                    playlists = emptyList(),
                    onAddToPlaylist = {},
                    onNewPlaylist = {},
                    onEditTags = {},
                    onRemove = { onRemoveSong(song) },
                )
            }
        }
    }

    if (exportDone) {
        val context = LocalContext.current
        LaunchedEffect(exportDone) {
            android.widget.Toast.makeText(
                context,
                "Playlist exportada a Descargas",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
            exportDone = false
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    playlists: List<Playlist>,
    onAddToPlaylist: (Playlist) -> Unit,
    onNewPlaylist: () -> Unit,
    onEditTags: () -> Unit = {},
    onRemove: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onMove: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongArt(
            artUri = song.albumArtUri,
            title = song.title,
            size = 52.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                text = "${song.artist} • ${song.album}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Reproduciendo",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.add_to_playlist))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (onRemove != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.remove_from_playlist)) },
                        leadingIcon = { Icon(Icons.Rounded.PlaylistRemove, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                    HorizontalDivider()
                }
                if (!song.isVideo) {
                    DropdownMenuItem(
                        text = { Text("Editar etiquetas") },
                        leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEditTags()
                        },
                    )
                    HorizontalDivider()
                }
                if (onRename != null) {
                    DropdownMenuItem(
                        text = { Text("Renombrar") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                }
                if (onMove != null) {
                    DropdownMenuItem(
                        text = { Text("Mover") },
                        leadingIcon = { Icon(Icons.Rounded.DriveFileMove, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onMove()
                        },
                    )
                }
                if (onDelete != null) {
                    DropdownMenuItem(
                        text = { Text("Eliminar") },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                    HorizontalDivider()
                }
                playlists.forEach { playlist ->
                    DropdownMenuItem(
                        text = { Text(playlist.name) },
                        leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onAddToPlaylist(playlist)
                        },
                    )
                }
                if (playlists.isNotEmpty()) {
                    HorizontalDivider()
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.new_playlist)) },
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onNewPlaylist()
                    },
                )
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: Playlist,
    songs: List<Song>,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val firstSong = remember(playlist, songs) {
        playlist.songIds.firstNotNullOfOrNull { id -> songs.find { it.id == id } }
    }
    val artTitle = firstSong?.title ?: playlist.name
    val artColors = remember(artTitle) { artGradient(artTitle) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SpotifyCard)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(artColors)),
            contentAlignment = Alignment.Center,
        ) {
            if (firstSong?.albumArtUri != null) {
                AsyncImage(
                    model = firstSong.albumArtUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    fallback = ColorPainter(artColors.first()),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (playlist.songIds.size == 1) {
                        "1 canción"
                    } else {
                        stringResource(R.string.songs_count, playlist.songIds.size)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Opciones",
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename_playlist)) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete_playlist)) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SongArt(artUri: android.net.Uri?, title: String, size: Dp) {
    val colors = remember(title) { artGradient(title) }
    if (artUri != null) {
        AsyncImage(
            model = artUri,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size / 3)),
            contentScale = ContentScale.Crop,
            fallback = ColorPainter(colors.first()),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size / 4))
                .background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

private fun artGradient(title: String): List<Color> =
    ArtPalettes[Math.floorMod(title.hashCode(), ArtPalettes.size)]

@Composable
private fun PermissionScreen(onRequest: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Headphones,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp),
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.permission_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onRequest) {
                Text(stringResource(R.string.permission_action))
            }
        }
    }
}

@Composable
private fun LoadingBox() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyState(title: String, message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialValue: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                shape = RoundedCornerShape(12.dp),
            )
        },
        confirmButton = {
            TextButton(
                enabled = value.isNotBlank(),
                onClick = { onConfirm(value) },
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        shape = RoundedCornerShape(24.dp),
    )
}