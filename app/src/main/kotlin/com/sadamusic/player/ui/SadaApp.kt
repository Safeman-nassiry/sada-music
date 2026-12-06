package com.sadamusic.player.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sadamusic.player.audio.AudioSpectrumAnalyzer
import com.sadamusic.player.data.ArtworkLoader
import com.sadamusic.player.data.MediaSecurity
import com.sadamusic.player.i18n.AppStrings
import com.sadamusic.player.i18n.Localization
import com.sadamusic.player.model.Album
import com.sadamusic.player.model.Artist
import com.sadamusic.player.model.LibraryCategory
import com.sadamusic.player.model.LibrarySnapshot
import com.sadamusic.player.model.MusicFolder
import com.sadamusic.player.model.NavTab
import com.sadamusic.player.model.PlaybackSnapshot
import com.sadamusic.player.model.PlayerVisualMode
import com.sadamusic.player.model.RepeatMode
import com.sadamusic.player.model.Song
import com.sadamusic.player.model.UserPlaylist
import com.sadamusic.player.ui.components.AudioParticleSculpture
import com.sadamusic.player.ui.components.HumanParticleSculpture
import com.sadamusic.player.ui.components.LivingBackdrop
import com.sadamusic.player.ui.components.SongArtworkBox
import com.sadamusic.player.ui.theme.SadaTheme
import com.sadamusic.player.ui.theme.StudioThemeSpec
import java.util.Locale

@Composable
fun SadaApp(
    viewModel: MainViewModel,
    onRequestPermission: () -> Unit,
    onThemeModeChanged: (isDark: Boolean) -> Unit,
    onMoveToBackground: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val snapshot by viewModel.snapshot.collectAsState()
    val library by viewModel.library.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val hasPermission by viewModel.hasPermission.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val recentIds by viewModel.recentIds.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val libraryCategory by viewModel.libraryCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val detailCollection by viewModel.detailCollection.collectAsState()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsState()
    val isQueueOpen by viewModel.isQueueOpen.collectAsState()
    val actionSong by viewModel.actionSong.collectAsState()
    val currentArtwork by viewModel.currentArtwork.collectAsState()
    val theme by viewModel.activeTheme.collectAsState()

    var showSortSheet by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }

    val strings = remember(settings.languageCode) { Localization.forCode(settings.languageCode) }

    LaunchedEffect(theme.isDark) {
        onThemeModeChanged(theme.isDark)
    }

    // Natural Android Back navigation hierarchy
    BackHandler(enabled = actionSong != null) { viewModel.closeSongActions() }
    BackHandler(enabled = actionSong == null && showSortSheet) { showSortSheet = false }
    BackHandler(enabled = actionSong == null && !showSortSheet && isQueueOpen) { viewModel.closeQueue() }
    BackHandler(enabled = actionSong == null && !showSortSheet && !isQueueOpen && isSettingsOpen) { viewModel.closeSettings() }
    BackHandler(enabled = actionSong == null && !showSortSheet && !isQueueOpen && !isSettingsOpen && detailCollection != null) {
        viewModel.closeDetail()
    }
    BackHandler(enabled = actionSong == null && !showSortSheet && !isQueueOpen && !isSettingsOpen && detailCollection == null && activeTab != NavTab.LIBRARY) {
        viewModel.selectTab(NavTab.LIBRARY)
    }
    BackHandler(enabled = actionSong == null && !showSortSheet && !isQueueOpen && !isSettingsOpen && detailCollection == null && activeTab == NavTab.LIBRARY && snapshot.isPlaying) {
        onMoveToBackground()
    }

    val layoutDir = if (strings.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    SadaTheme(studioTheme = theme) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            Box(modifier = Modifier.fillMaxSize()) {
                LivingBackdrop(
                    theme = theme,
                    animateMotion = settings.livingAnimationEnabled
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    TopHeaderBar(
                        theme = theme,
                        title = detailCollection?.title ?: strings.appName,
                        badge = when {
                            detailCollection != null -> strings.tracksCount(detailCollection!!.songs.size)
                            hasPermission && library.songs.isNotEmpty() -> strings.tracksCount(library.songs.size)
                            else -> null
                        },
                        showBack = detailCollection != null,
                        onBack = { viewModel.closeDetail() },
                        onQuickThemeClick = { viewModel.toggleQuickLightDark() },
                        onSettingsClick = { viewModel.openSettings() }
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (!hasPermission && snapshot.currentSong == null) {
                            PermissionScreen(
                                theme = theme,
                                strings = strings,
                                onGrantClick = onRequestPermission
                            )
                        } else if (detailCollection != null) {
                            CollectionDetailScreen(
                                detail = detailCollection!!,
                                theme = theme,
                                strings = strings,
                                artworkLoader = viewModel.artworkLoader,
                                currentSongId = snapshot.currentSong?.id,
                                onPlayAll = {
                                    if (detailCollection!!.songs.isNotEmpty()) {
                                        viewModel.controller.playQueue(detailCollection!!.songs, 0)
                                    }
                                },
                                onShuffleAll = { viewModel.controller.shuffleAll(detailCollection!!.songs) },
                                onSongClick = { song -> viewModel.playSongFromList(song, detailCollection!!.songs) },
                                onSongMore = { song -> viewModel.openSongActions(song) },
                                onRemoveFromPlaylist = (detailCollection as? CollectionDetail.PlaylistDetail)?.let { pl ->
                                    { song -> viewModel.removeSongFromPlaylist(pl.playlistId, song.id) }
                                }
                            )
                        } else {
                            when (activeTab) {
                                NavTab.PLAYER -> PlayerScreen(
                                    theme = theme,
                                    strings = strings,
                                    snapshot = snapshot,
                                    artworkBitmap = currentArtwork,
                                    artworkLoader = viewModel.artworkLoader,
                                    spectrumAnalyzer = viewModel.controller.spectrumAnalyzer,
                                    visualMode = settings.playerVisualMode,
                                    isVisualActive = !isSettingsOpen && !isQueueOpen && actionSong == null && !showSortSheet && !showNewPlaylistDialog,
                                    isFavorite = snapshot.currentSong?.let { favoriteIds.contains(it.id) } == true,
                                    onTogglePlay = { viewModel.controller.togglePlayPause() },
                                    onNext = { viewModel.controller.next() },
                                    onPrev = { viewModel.controller.previous() },
                                    onSeek = { viewModel.controller.seekTo(it) },
                                    onToggleShuffle = { viewModel.controller.toggleShuffle() },
                                    onCycleRepeat = { viewModel.controller.cycleRepeatMode() },
                                    onToggleFavorite = { snapshot.currentSong?.let { viewModel.controller.toggleFavorite(it.id) } },
                                    onCycleSpeed = {
                                        val presets = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                        val cur = settings.playbackSpeed
                                        val next = presets.firstOrNull { it > cur + 0.05f } ?: presets.first()
                                        viewModel.controller.setPlaybackSpeed(next)
                                    },
                                    onOpenQueue = { viewModel.openQueue() },
                                    onOpenSettings = { viewModel.openSettings() },
                                    onOpenLibrary = { viewModel.selectTab(NavTab.LIBRARY) }
                                )

                                NavTab.LIBRARY -> LibraryScreen(
                                    theme = theme,
                                    strings = strings,
                                    library = library,
                                    isScanning = isScanning,
                                    category = libraryCategory,
                                    currentSongId = snapshot.currentSong?.id,
                                    artworkLoader = viewModel.artworkLoader,
                                    onSelectCategory = { viewModel.selectLibraryCategory(it) },
                                    onOpenSort = { showSortSheet = true },
                                    onShuffleLibrary = { viewModel.controller.shuffleAll(library.songs) },
                                    onRescan = { viewModel.scanLibrary(clearArtworkCache = true) },
                                    onSongClick = { song -> viewModel.playSongFromList(song, library.songs) },
                                    onSongMore = { viewModel.openSongActions(it) },
                                    onAlbumClick = { album ->
                                        viewModel.openDetail(
                                            CollectionDetail.AlbumDetail(
                                                albumId = album.id,
                                                title = album.name,
                                                subtitle = buildList {
                                                    add(album.artist)
                                                    if (album.year > 0) add(album.year.toString())
                                                }.joinToString(" · "),
                                                artSong = album.songs.firstOrNull(),
                                                songs = album.songs
                                            )
                                        )
                                    },
                                    onArtistClick = { artist ->
                                        viewModel.openDetail(
                                            CollectionDetail.ArtistDetail(
                                                title = artist.name,
                                                subtitle = "${strings.albumsCount(artist.albumCount)} · ${strings.tracksCount(artist.songCount)}",
                                                songs = artist.songs
                                            )
                                        )
                                    },
                                    onFolderClick = { folder ->
                                        viewModel.openDetail(
                                            CollectionDetail.FolderDetail(
                                                path = folder.path,
                                                title = folder.name,
                                                subtitle = folder.path,
                                                songs = folder.songs
                                            )
                                        )
                                    }
                                )

                                NavTab.SEARCH -> SearchScreen(
                                    theme = theme,
                                    strings = strings,
                                    query = searchQuery,
                                    library = library,
                                    currentSongId = snapshot.currentSong?.id,
                                    artworkLoader = viewModel.artworkLoader,
                                    onQueryChange = { viewModel.updateSearchQuery(it) },
                                    onSongClick = { song, results -> viewModel.playSongFromList(song, results) },
                                    onSongMore = { viewModel.openSongActions(it) },
                                    onAlbumClick = { album ->
                                        viewModel.openDetail(
                                            CollectionDetail.AlbumDetail(
                                                albumId = album.id,
                                                title = album.name,
                                                subtitle = album.artist,
                                                artSong = album.songs.firstOrNull(),
                                                songs = album.songs
                                            )
                                        )
                                    },
                                    onFolderClick = { folder ->
                                        viewModel.openDetail(
                                            CollectionDetail.FolderDetail(
                                                path = folder.path,
                                                title = folder.name,
                                                subtitle = folder.path,
                                                songs = folder.songs
                                            )
                                        )
                                    }
                                )

                                NavTab.COLLECTIONS -> CollectionsScreen(
                                    theme = theme,
                                    strings = strings,
                                    favorites = viewModel.resolveSongsByIds(favoriteIds.toList()),
                                    recents = viewModel.resolveSongsByIds(recentIds),
                                    playlists = playlists,
                                    currentSongId = snapshot.currentSong?.id,
                                    artworkLoader = viewModel.artworkLoader,
                                    onSongClick = { song, list -> viewModel.playSongFromList(song, list) },
                                    onSongMore = { viewModel.openSongActions(it) },
                                    onCreatePlaylistClick = { showNewPlaylistDialog = true },
                                    onPlaylistClick = { pl ->
                                        val plSongs = viewModel.resolveSongsByIds(pl.songIds)
                                        viewModel.openDetail(
                                            CollectionDetail.PlaylistDetail(
                                                playlistId = pl.id,
                                                title = pl.name,
                                                subtitle = strings.tracksCount(plSongs.size),
                                                songs = plSongs
                                            )
                                        )
                                    },
                                    onDeletePlaylist = { viewModel.deletePlaylist(it) }
                                )
                            }
                        }
                    }

                    // Minimalist Persistent MiniPlayer Strip (on non-Player tabs)
                    val curSong = snapshot.currentSong
                    if ((activeTab != NavTab.PLAYER || detailCollection != null) && curSong != null) {
                        MiniPlayerStrip(
                            theme = theme,
                            snapshot = snapshot,
                            artworkLoader = viewModel.artworkLoader,
                            preloadedArt = currentArtwork,
                            onExpand = {
                                viewModel.closeDetail()
                                viewModel.selectTab(NavTab.PLAYER)
                            },
                            onTogglePlay = { viewModel.controller.togglePlayPause() },
                            onNext = { viewModel.controller.next() }
                        )
                    }

                    BottomIconNav(
                        theme = theme,
                        activeTab = activeTab,
                        onSelect = { tab ->
                            viewModel.closeDetail()
                            viewModel.selectTab(tab)
                        }
                    )
                }

                // Overlays
                if (isSettingsOpen) {
                    SettingsOverlay(
                        theme = theme,
                        strings = strings,
                        settings = settings,
                        snapshot = snapshot,
                        library = library,
                        viewModel = viewModel,
                        onClose = { viewModel.closeSettings() }
                    )
                }

                if (isQueueOpen) {
                    QueueOverlay(
                        theme = theme,
                        strings = strings,
                        snapshot = snapshot,
                        artworkLoader = viewModel.artworkLoader,
                        onJumpTo = { viewModel.controller.jumpToQueueIndex(it) },
                        onRemove = { viewModel.controller.removeFromQueue(it) },
                        onClose = { viewModel.closeQueue() }
                    )
                }

                actionSong?.let { target ->
                    SongActionsOverlay(
                        song = target,
                        theme = theme,
                        strings = strings,
                        isFavorite = favoriteIds.contains(target.id),
                        playlists = playlists,
                        onPlayNext = {
                            viewModel.controller.playNext(target)
                            viewModel.closeSongActions()
                        },
                        onAddToQueue = {
                            viewModel.controller.addToQueue(target)
                            viewModel.closeSongActions()
                        },
                        onToggleFavorite = {
                            viewModel.controller.toggleFavorite(target.id)
                            viewModel.closeSongActions()
                        },
                        onAddToPlaylist = { plId ->
                            viewModel.addSongToPlaylist(plId, target.id)
                            viewModel.closeSongActions()
                        },
                        onCreatePlaylistWithSong = { name ->
                            viewModel.createPlaylist(name, target)
                            viewModel.closeSongActions()
                        },
                        onClose = { viewModel.closeSongActions() }
                    )
                }

                if (showSortSheet) {
                    SortPickerOverlay(
                        theme = theme,
                        strings = strings,
                        currentOrder = settings.sortOrder,
                        ascending = settings.sortAscending,
                        onSelect = {
                            viewModel.setSortOrder(it)
                            showSortSheet = false
                        },
                        onClose = { showSortSheet = false }
                    )
                }

                if (showNewPlaylistDialog) {
                    NewPlaylistOverlay(
                        theme = theme,
                        strings = strings,
                        onCreate = { name ->
                            viewModel.createPlaylist(name)
                            showNewPlaylistDialog = false
                        },
                        onClose = { showNewPlaylistDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun TopHeaderBar(
    theme: StudioThemeSpec,
    title: String,
    badge: String?,
    showBack: Boolean,
    onBack: () -> Unit,
    onQuickThemeClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (showBack) {
                IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = theme.text,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = title,
                color = theme.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "· $badge",
                    color = theme.textSubtle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onQuickThemeClick) {
                Icon(
                    imageVector = if (theme.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle Light/Dark",
                    tint = theme.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Settings",
                    tint = theme.text,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionScreen(
    theme: StudioThemeSpec,
    strings: AppStrings,
    onGrantClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(theme.bgSubtle)
                .border(1.dp, theme.hairline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = theme.text,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = strings.permissionTitle,
            color = theme.text,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = strings.permissionSubtitle,
            color = theme.textMuted,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(theme.accent)
                .clickable(onClick = onGrantClick)
                .padding(horizontal = 28.dp, vertical = 14.dp)
        ) {
            Text(
                text = strings.grantPermission,
                color = theme.accentFg,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PlayerScreen(
    theme: StudioThemeSpec,
    strings: AppStrings,
    snapshot: PlaybackSnapshot,
    artworkBitmap: Bitmap?,
    artworkLoader: ArtworkLoader,
    spectrumAnalyzer: AudioSpectrumAnalyzer,
    visualMode: PlayerVisualMode,
    isVisualActive: Boolean,
    isFavorite: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    val song = snapshot.currentSong
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var peekArtwork by remember(song?.id, visualMode) { mutableStateOf(false) }

    val showArtwork = artworkBitmap != null && (
        (visualMode == PlayerVisualMode.ARTWORK_WITH_3D_FALLBACK && !peekArtwork) ||
            (visualMode != PlayerVisualMode.ARTWORK_WITH_3D_FALLBACK && peekArtwork)
        )

    val displayFraction = if (isScrubbing) scrubFraction else snapshot.progressFraction
    val displayPosMs = if (isScrubbing) (scrubFraction * snapshot.durationMs).toLong() else snapshot.positionMs

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Flexible frameless 3D hero viewport: fills available space cleanly without ever
        // pushing the Favorite/Speed/Sleep/Queue row onto the bottom navigation bar.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp, bottom = 8.dp)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (song == null) {
                            onOpenLibrary()
                        } else if (artworkBitmap != null) {
                            peekArtwork = !peekArtwork
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (showArtwork) {
                SongArtworkBox(
                    song = song,
                    artworkLoader = artworkLoader,
                    theme = theme,
                    size = 240.dp,
                    cornerRadius = 22.dp,
                    decodePx = 512,
                    preloadedBitmap = artworkBitmap
                )
            } else if (visualMode == PlayerVisualMode.PARTICLE_3D) {
                AudioParticleSculpture(
                    analyzer = spectrumAnalyzer,
                    theme = theme,
                    isPlaying = snapshot.isPlaying,
                    isVisible = isVisualActive,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                HumanParticleSculpture(
                    analyzer = spectrumAnalyzer,
                    theme = theme,
                    isPlaying = snapshot.isPlaying,
                    isVisible = isVisualActive,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Track Title & Artist Metadata
        Text(
            text = song?.cleanTitle ?: strings.nothingPlaying,
            color = theme.text,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (song != null) "${song.cleanArtist} · ${song.cleanAlbum}" else strings.selectTrackHint,
            color = theme.textMuted,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        val codecBadge = remember(song?.mimeType, song?.bitrateKbps) {
            if (song != null) MediaSecurity.formatAudioBadge(song.mimeType, song.bitrateKbps) else ""
        }
        if (codecBadge.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = codecBadge,
                color = theme.textSubtle,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        // Clean Scrubbable Timeline
        Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = displayFraction,
                onValueChange = {
                    isScrubbing = true
                    scrubFraction = it
                },
                onValueChangeFinished = {
                    if (snapshot.durationMs > 0L) {
                        onSeek((scrubFraction * snapshot.durationMs).toLong())
                    }
                    isScrubbing = false
                },
                enabled = song != null && snapshot.durationMs > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = theme.accent,
                    activeTrackColor = theme.accent,
                    inactiveTrackColor = theme.hairline,
                    disabledThumbColor = theme.textSubtle,
                    disabledActiveTrackColor = theme.textSubtle,
                    disabledInactiveTrackColor = theme.hairline
                )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = MediaSecurity.formatDuration(displayPosMs),
                    color = theme.textSubtle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = MediaSecurity.formatDuration(snapshot.durationMs),
                    color = theme.textSubtle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Signature Chill-Style Minimalist Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (snapshot.shuffleEnabled) theme.text else theme.textSubtle,
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(onClick = onPrev) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = theme.text,
                    modifier = Modifier.size(30.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(theme.accent)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                if (snapshot.isBuffering) {
                    CircularProgressIndicator(
                        color = theme.accentFg,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                        tint = theme.accentFg,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = theme.text,
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (snapshot.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (snapshot.repeatMode != RepeatMode.OFF) theme.text else theme.textSubtle,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Calm Utility Row: Favorite · Speed · Sleep Timer · Queue
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleFavorite, enabled = song != null) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) theme.heart else theme.textMuted,
                    modifier = Modifier.size(21.dp)
                )
            }

            val speedLabel = String.format(Locale.US, "%.2g×", snapshot.playbackSpeed)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onCycleSpeed)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = speedLabel,
                    color = if (snapshot.playbackSpeed != 1.0f) theme.text else theme.textMuted,
                    fontSize = 13.sp,
                    fontWeight = if (snapshot.playbackSpeed != 1.0f) FontWeight.SemiBold else FontWeight.Medium
                )
            }

            val sleepActive = snapshot.sleepTimerRemainingSec != null || snapshot.sleepAtEndOfTrack
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    Icons.Rounded.Bedtime,
                    contentDescription = "Sleep Timer",
                    tint = if (sleepActive) theme.text else theme.textMuted,
                    modifier = Modifier.size(19.dp)
                )
                snapshot.sleepTimerRemainingSec?.let { rem ->
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${(rem + 59) / 60}${strings.minutesShort}",
                        color = theme.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(onClick = onOpenQueue) {
                Icon(
                    Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    tint = theme.textMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun LibraryScreen(
    theme: StudioThemeSpec,
    strings: AppStrings,
    library: LibrarySnapshot,
    isScanning: Boolean,
    category: LibraryCategory,
    currentSongId: Long?,
    artworkLoader: ArtworkLoader,
    onSelectCategory: (LibraryCategory) -> Unit,
    onOpenSort: () -> Unit,
    onShuffleLibrary: () -> Unit,
    onRescan: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMore: (Song) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onFolderClick: (MusicFolder) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Minimalist Category Tabs + Sort & Shuffle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(
                    LibraryCategory.SONGS to strings.songs,
                    LibraryCategory.ALBUMS to strings.albums,
                    LibraryCategory.ARTISTS to strings.artists,
                    LibraryCategory.FOLDERS to strings.folders
                )
                tabs.forEach { (cat, label) ->
                    MinimalTabText(
                        label = label,
                        selected = category == cat,
                        theme = theme,
                        onClick = { onSelectCategory(cat) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (category == LibraryCategory.SONGS) {
                    IconButton(onClick = onOpenSort, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = strings.sortBy,
                            tint = theme.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (library.songs.isNotEmpty()) {
                    IconButton(onClick = onShuffleLibrary, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = strings.shuffleAll,
                            tint = theme.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = theme.hairline)

        if (isScanning && library.isEmpty) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = theme.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(strings.scanning, color = theme.textMuted, fontSize = 13.sp)
                }
            }
        } else if (library.isEmpty) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Text(strings.emptyLibraryTitle, color = theme.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(strings.emptyLibrarySubtitle, color = theme.textMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(theme.accent)
                            .clickable(onClick = onRescan)
                            .padding(horizontal = 22.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = theme.accentFg, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.rescan, color = theme.accentFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                when (category) {
                    LibraryCategory.SONGS -> {
                        items(library.songs, key = { it.id }) { song ->
                            CleanSongRow(
                                song = song,
                                isActive = song.id == currentSongId,
                                theme = theme,
                                artworkLoader = artworkLoader,
                                onClick = { onSongClick(song) },
                                onMoreClick = { onSongMore(song) }
                            )
                        }
                    }

                    LibraryCategory.ALBUMS -> {
                        items(library.albums, key = { it.id }) { album ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAlbumClick(album) }
                                    .padding(horizontal = 20.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SongArtworkBox(
                                        song = album.songs.firstOrNull(),
                                        artworkLoader = artworkLoader,
                                        theme = theme,
                                        size = 48.dp,
                                        cornerRadius = 10.dp,
                                        decodePx = 160
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = album.name,
                                            color = theme.text,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${album.artist} · ${strings.tracksCount(album.songCount)}",
                                            color = theme.textMuted,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                HorizontalDivider(color = theme.hairline)
                            }
                        }
                    }

                    LibraryCategory.ARTISTS -> {
                        items(library.artists, key = { it.name }) { artist ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onArtistClick(artist) }
                                    .padding(horizontal = 20.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(theme.bgSubtle)
                                            .border(0.75.dp, theme.hairline, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Person, contentDescription = null, tint = theme.textMuted, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = artist.name,
                                            color = theme.text,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${strings.albumsCount(artist.albumCount)} · ${strings.tracksCount(artist.songCount)}",
                                            color = theme.textMuted,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                                HorizontalDivider(color = theme.hairline)
                            }
                        }
                    }

                    LibraryCategory.FOLDERS -> {
                        items(library.folders, key = { it.path }) { folder ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onFolderClick(folder) }
                                    .padding(horizontal = 20.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(theme.bgSubtle)
                                            .border(0.75.dp, theme.hairline, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = theme.textMuted, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.name,
                                            color = theme.text,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${folder.path} · ${strings.tracksCount(folder.songCount)}",
                                            color = theme.textMuted,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                HorizontalDivider(color = theme.hairline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionDetailScreen(
    detail: CollectionDetail,
    theme: StudioThemeSpec,
    strings: AppStrings,
    artworkLoader: ArtworkLoader,
    currentSongId: Long?,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMore: (Song) -> Unit,
    onRemoveFromPlaylist: ((Song) -> Unit)?
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val artSong = (detail as? CollectionDetail.AlbumDetail)?.artSong ?: detail.songs.firstOrNull()
                    SongArtworkBox(
                        song = artSong,
                        artworkLoader = artworkLoader,
                        theme = theme,
                        size = 76.dp,
                        cornerRadius = 14.dp,
                        decodePx = 256
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = detail.title,
                            color = theme.text,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = detail.subtitle,
                            color = theme.textMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(theme.accent)
                            .clickable(enabled = detail.songs.isNotEmpty(), onClick = onPlayAll)
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = theme.accentFg, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.playAll, color = theme.accentFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(theme.bgSubtle)
                            .border(0.75.dp, theme.hairline, CircleShape)
                            .clickable(enabled = detail.songs.isNotEmpty(), onClick = onShuffleAll)
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = theme.text, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.shuffleAll, color = theme.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            HorizontalDivider(color = theme.hairline)
        }

        items(detail.songs, key = { it.id }) { song ->
            CleanSongRow(
                song = song,
                isActive = song.id == currentSongId,
                theme = theme,
                artworkLoader = artworkLoader,
                trailingDelete = onRemoveFromPlaylist?.let { rem -> { rem(song) } },
                onClick = { onSongClick(song) },
                onMoreClick = { onSongMore(song) }
            )
        }
    }
}

@Composable
private fun SearchScreen(
    theme: StudioThemeSpec,
    strings: AppStrings,
    query: String,
    library: LibrarySnapshot,
    currentSongId: Long?,
    artworkLoader: ArtworkLoader,
    onQueryChange: (String) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onSongMore: (Song) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onFolderClick: (MusicFolder) -> Unit
) {
    val q = query.trim()
    val matchingSongs = remember(q, library.songs) {
        if (q.isEmpty()) emptyList()
        else library.songs.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true) ||
                it.folderName.contains(q, ignoreCase = true)
        }
    }
    val matchingAlbums = remember(q, library.albums) {
        if (q.isEmpty()) emptyList()
        else library.albums.filter {
            it.name.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }.take(6)
    }
    val matchingFolders = remember(q, library.folders) {
        if (q.isEmpty()) emptyList()
        else library.folders.filter {
            it.name.contains(q, ignoreCase = true) || it.path.contains(q, ignoreCase = true)
        }.take(4)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = theme.textMuted, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(strings.searchHint, color = theme.textSubtle, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = theme.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(theme.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = theme.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
        HorizontalDivider(color = theme.hairline)

        if (q.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.searchHint, color = theme.textSubtle, fontSize = 14.sp)
            }
        } else if (matchingSongs.isEmpty() && matchingAlbums.isEmpty() && matchingFolders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.noResults, color = theme.textMuted, fontSize = 14.sp)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (matchingAlbums.isNotEmpty()) {
                    item { SectionLabel(strings.albums, theme) }
                    items(matchingAlbums, key = { "alb_${it.id}" }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAlbumClick(album) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SongArtworkBox(album.songs.firstOrNull(), artworkLoader, theme, 40.dp, 8.dp, 128)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(album.name, color = theme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(album.artist, color = theme.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        HorizontalDivider(color = theme.hairline, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
                if (matchingFolders.isNotEmpty()) {
                    item { SectionLabel(strings.folders, theme) }
                    items(matchingFolders, key = { "fld_${it.path}" }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFolderClick(folder) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = theme.textMuted, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(folder.name, color = theme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                Text(folder.path, color = theme.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        HorizontalDivider(color = theme.hairline, modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
                if (matchingSongs.isNotEmpty()) {
                    item { SectionLabel(strings.songs, theme) }
                    items(matchingSongs, key = { "sng_${it.id}" }) { song ->
                        CleanSongRow(
                            song = song,
                            isActive = song.id == currentSongId,
                            theme = theme,
                            artworkLoader = artworkLoader,
                            onClick = { onSongClick(song, matchingSongs) },
                            onMoreClick = { onSongMore(song) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionsScreen(
    theme: StudioThemeSpec,
    strings: AppStrings,
    favorites: List<Song>,
    recents: List<Song>,
    playlists: List<UserPlaylist>,
    currentSongId: Long?,
    artworkLoader: ArtworkLoader,
    onSongClick: (Song, List<Song>) -> Unit,
    onSongMore: (Song) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onPlaylistClick: (UserPlaylist) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    var segment by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                MinimalTabText(strings.favorites, segment == 0, theme) { segment = 0 }
                MinimalTabText(strings.playlists, segment == 1, theme) { segment = 1 }
                MinimalTabText(strings.recents, segment == 2, theme) { segment = 2 }
            }
            if (segment == 1) {
                IconButton(onClick = onCreatePlaylistClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.newPlaylist, tint = theme.text, modifier = Modifier.size(22.dp))
                }
            }
        }
        HorizontalDivider(color = theme.hairline)

        when (segment) {
            0 -> {
                if (favorites.isEmpty()) {
                    EmptyCenteredLabel(strings.noFavoritesYet, theme)
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(favorites, key = { it.id }) { song ->
                            CleanSongRow(
                                song = song,
                                isActive = song.id == currentSongId,
                                theme = theme,
                                artworkLoader = artworkLoader,
                                onClick = { onSongClick(song, favorites) },
                                onMoreClick = { onSongMore(song) }
                            )
                        }
                    }
                }
            }

            1 -> {
                if (playlists.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.noPlaylistsYet, color = theme.textMuted, fontSize = 14.sp)
                            Spacer(Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(theme.accent)
                                    .clickable(onClick = onCreatePlaylistClick)
                                    .padding(horizontal = 22.dp, vertical = 10.dp)
                            ) {
                                Text(strings.newPlaylist, color = theme.accentFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(playlists, key = { it.id }) { pl ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlaylistClick(pl) }
                                    .padding(horizontal = 20.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pl.name, color = theme.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(2.dp))
                                        Text(strings.tracksCount(pl.songIds.size), color = theme.textMuted, fontSize = 12.sp)
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = theme.textSubtle, modifier = Modifier.size(19.dp))
                                    }
                                }
                                HorizontalDivider(color = theme.hairline)
                            }
                        }
                    }
                }
            }

            else -> {
                if (recents.isEmpty()) {
                    EmptyCenteredLabel(strings.noRecentsYet, theme)
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(recents, key = { it.id }) { song ->
                            CleanSongRow(
                                song = song,
                                isActive = song.id == currentSongId,
                                theme = theme,
                                artworkLoader = artworkLoader,
                                onClick = { onSongClick(song, recents) },
                                onMoreClick = { onSongMore(song) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CleanSongRow(
    song: Song,
    isActive: Boolean,
    theme: StudioThemeSpec,
    artworkLoader: ArtworkLoader,
    trailingDelete: (() -> Unit)? = null,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongArtworkBox(
                song = song,
                artworkLoader = artworkLoader,
                theme = theme,
                size = 44.dp,
                cornerRadius = 9.dp,
                decodePx = 140
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isActive) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(theme.activeDot)
                        )
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        text = song.cleanTitle,
                        color = theme.text,
                        fontSize = 15.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${song.cleanArtist} · ${MediaSecurity.formatDuration(song.durationMs)}",
                    color = theme.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingDelete != null) {
                IconButton(onClick = trailingDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = theme.textSubtle, modifier = Modifier.size(18.dp))
                }
            }
            if (onMoreClick != null) {
                IconButton(onClick = onMoreClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = theme.textSubtle, modifier = Modifier.size(18.dp))
                }
            }
        }
        HorizontalDivider(color = theme.hairline)
    }
}

@Composable
private fun MiniPlayerStrip(
    theme: StudioThemeSpec,
    snapshot: PlaybackSnapshot,
    artworkLoader: ArtworkLoader,
    preloadedArt: Bitmap?,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    val song = snapshot.currentSong ?: return
    Column(modifier = Modifier.fillMaxWidth()) {
        // Ultra-slim 2dp progress hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(theme.hairline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(snapshot.progressFraction.coerceIn(0f, 1f))
                    .height(2.dp)
                    .background(theme.accent)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onExpand)
                .padding(horizontal = 20.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongArtworkBox(
                song = song,
                artworkLoader = artworkLoader,
                theme = theme,
                size = 38.dp,
                cornerRadius = 8.dp,
                decodePx = 128,
                preloadedBitmap = preloadedArt
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.cleanTitle,
                    color = theme.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.cleanArtist,
                    color = theme.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = theme.text,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = theme.textMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomIconNav(
    theme: StudioThemeSpec,
    activeTab: NavTab,
    onSelect: (NavTab) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = theme.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple(NavTab.PLAYER, Icons.Rounded.Album, Icons.Outlined.Album),
                Triple(NavTab.LIBRARY, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
                Triple(NavTab.SEARCH, Icons.Rounded.Search, Icons.Outlined.Search),
                Triple(NavTab.COLLECTIONS, Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder)
            )
            items.forEach { (tab, activeIcon, inactiveIcon) ->
                val selected = activeTab == tab
                IconButton(onClick = { onSelect(tab) }) {
                    Icon(
                        imageVector = if (selected) activeIcon else inactiveIcon,
                        contentDescription = tab.name,
                        tint = if (selected) theme.text else theme.textSubtle,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalTabText(
    label: String,
    selected: Boolean,
    theme: StudioThemeSpec,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (selected) theme.text else theme.textMuted,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(if (selected) theme.accent else androidx.compose.ui.graphics.Color.Transparent)
        )
    }
}

@Composable
private fun SectionLabel(text: String, theme: StudioThemeSpec) {
    Text(
        text = text.uppercase(Locale.ROOT),
        color = theme.textSubtle,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun EmptyCenteredLabel(text: String, theme: StudioThemeSpec) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = theme.textMuted, fontSize = 14.sp)
    }
}
