package com.sadamusic.player.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sadamusic.player.SadaApplication
import com.sadamusic.player.model.ArtworkThemeMode
import com.sadamusic.player.model.LibraryCategory
import com.sadamusic.player.model.LibrarySnapshot
import com.sadamusic.player.model.NavTab
import com.sadamusic.player.model.PlayerVisualMode
import com.sadamusic.player.model.Song
import com.sadamusic.player.model.SortOrder
import com.sadamusic.player.model.UserPlaylist
import com.sadamusic.player.ui.theme.AlbumColorExtractor
import com.sadamusic.player.ui.theme.ExtractedArtworkPalette
import com.sadamusic.player.ui.theme.StudioThemeSpec
import com.sadamusic.player.ui.theme.StudioThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

sealed interface CollectionDetail {
    val title: String
    val subtitle: String
    val songs: List<Song>

    data class AlbumDetail(
        val albumId: Long,
        override val title: String,
        override val subtitle: String,
        val artSong: Song?,
        override val songs: List<Song>
    ) : CollectionDetail

    data class ArtistDetail(
        override val title: String,
        override val subtitle: String,
        override val songs: List<Song>
    ) : CollectionDetail

    data class FolderDetail(
        val path: String,
        override val title: String,
        override val subtitle: String,
        override val songs: List<Song>
    ) : CollectionDetail

    data class PlaylistDetail(
        val playlistId: String,
        override val title: String,
        override val subtitle: String,
        override val songs: List<Song>
    ) : CollectionDetail
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SadaApplication
    val controller = app.playbackController
    val artworkLoader = app.artworkLoader
    private val store = app.localStore
    private val repository = app.libraryRepository

    val settings = controller.settings
    val snapshot = controller.snapshot
    val favoriteIds = controller.favoriteIds
    val recentIds = controller.recentIds

    private val _hasPermission = MutableStateFlow(false)
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val _library = MutableStateFlow(LibrarySnapshot())
    val library: StateFlow<LibrarySnapshot> = _library.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _playlists = MutableStateFlow(store.loadPlaylists())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()

    private val _activeTab = MutableStateFlow(NavTab.LIBRARY)
    val activeTab: StateFlow<NavTab> = _activeTab.asStateFlow()

    private val _libraryCategory = MutableStateFlow(LibraryCategory.SONGS)
    val libraryCategory: StateFlow<LibraryCategory> = _libraryCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _detailCollection = MutableStateFlow<CollectionDetail?>(null)
    val detailCollection: StateFlow<CollectionDetail?> = _detailCollection.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isQueueOpen = MutableStateFlow(false)
    val isQueueOpen: StateFlow<Boolean> = _isQueueOpen.asStateFlow()

    private val _actionSong = MutableStateFlow<Song?>(null)
    val actionSong: StateFlow<Song?> = _actionSong.asStateFlow()

    private val _currentArtwork = MutableStateFlow<Bitmap?>(null)
    val currentArtwork: StateFlow<Bitmap?> = _currentArtwork.asStateFlow()

    private val _currentPalette = MutableStateFlow<ExtractedArtworkPalette?>(null)
    private val paletteCache = ConcurrentHashMap<Long, ExtractedArtworkPalette>()

    /**
     * Resolves the live StudioThemeSpec:
     * - If Dynamic Album Art Theme is ON and the current track has cover art -> adaptive artwork theme.
     * - Otherwise -> gracefully falls back to the user's selected Studio Theme.
     */
    val activeTheme: StateFlow<StudioThemeSpec> = combine(
        settings,
        _currentPalette
    ) { prefs, palette ->
        val fallback = StudioThemes.byId(prefs.themeId)
        if (prefs.dynamicArtworkTheme && palette != null) {
            val dark = when (prefs.artworkThemeMode) {
                ArtworkThemeMode.DARK -> true
                ArtworkThemeMode.LIGHT -> false
                ArtworkThemeMode.AUTO -> fallback.isDark
            }
            AlbumColorExtractor.toStudioTheme(
                palette = palette,
                isDark = dark,
                isLiving = prefs.livingAnimationEnabled
            )
        } else {
            fallback.copy(isLiving = fallback.isLiving && prefs.livingAnimationEnabled)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = StudioThemes.byId(settings.value.themeId)
    )

    init {
        observeCurrentTrackArtwork()
    }

    private fun observeCurrentTrackArtwork() {
        viewModelScope.launch {
            snapshot
                .map { it.currentSong }
                .distinctUntilChanged { old, new -> old?.id == new?.id && old?.albumId == new?.albumId }
                .collect { song ->
                    if (song == null) {
                        _currentArtwork.value = null
                        _currentPalette.value = null
                        return@collect
                    }
                    val bitmap = artworkLoader.loadArtwork(song, sizePx = 512)
                    _currentArtwork.value = bitmap
                    if (bitmap == null) {
                        _currentPalette.value = null
                    } else {
                        val cacheKey = if (song.albumId > 0L) song.albumId else song.id
                        val cached = paletteCache[cacheKey]
                        if (cached != null) {
                            _currentPalette.value = cached
                        } else {
                            val extracted = withContext(Dispatchers.Default) {
                                AlbumColorExtractor.extractFromBitmap(bitmap)
                            }
                            paletteCache[cacheKey] = extracted
                            _currentPalette.value = extracted
                        }
                    }
                }
        }
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        _hasPermission.value = granted
        if (granted && _library.value.isEmpty && !_isScanning.value) {
            scanLibrary()
        }
    }

    fun scanLibrary(clearArtworkCache: Boolean = false) {
        if (!_hasPermission.value) return
        viewModelScope.launch {
            _isScanning.value = true
            if (clearArtworkCache) {
                artworkLoader.clear()
                paletteCache.clear()
            }
            val prefs = settings.value
            val scanned = repository.scanLibrary(
                minDurationSec = prefs.minDurationSec,
                sortOrder = prefs.sortOrder,
                ascending = prefs.sortAscending
            )
            _library.value = scanned
            _isScanning.value = false
            controller.restoreFromLibrary(scanned.songs)
            refreshOpenPlaylistDetail()
        }
    }

    fun handleExternalAudioUri(uri: Uri) {
        viewModelScope.launch {
            val externalSong = repository.resolveExternalAudioUri(uri) ?: return@launch
            controller.playQueue(listOf(externalSong), 0)
            _activeTab.value = NavTab.PLAYER
        }
    }

    fun selectTab(tab: NavTab) {
        _activeTab.value = tab
        if (tab != NavTab.LIBRARY && tab != NavTab.COLLECTIONS) {
            _detailCollection.value = null
        }
    }

    fun selectLibraryCategory(category: LibraryCategory) {
        _libraryCategory.value = category
        _detailCollection.value = null
    }

    fun openDetail(detail: CollectionDetail) {
        _detailCollection.value = detail
    }

    fun closeDetail() {
        _detailCollection.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun openQueue() {
        _isQueueOpen.value = true
    }

    fun closeQueue() {
        _isQueueOpen.value = false
    }

    fun openSongActions(song: Song) {
        _actionSong.value = song
    }

    fun closeSongActions() {
        _actionSong.value = null
    }

    fun playSongFromList(song: Song, list: List<Song>, openPlayer: Boolean = false) {
        val idx = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        controller.playQueue(list, idx)
        if (openPlayer) {
            _activeTab.value = NavTab.PLAYER
        }
    }

    fun setSortOrder(order: SortOrder) {
        val current = settings.value
        val nextAsc = if (current.sortOrder == order) !current.sortAscending else true
        controller.updateSettings { it.copy(sortOrder = order, sortAscending = nextAsc) }
        val resorted = repository.sortSongs(_library.value.songs, order, nextAsc)
        _library.value = _library.value.copy(songs = resorted)
    }

    // ─── Theme & Preferences ──────────────────────────────────────────────────

    fun toggleQuickLightDark() {
        val currentTheme = activeTheme.value
        val prefs = settings.value
        if (prefs.dynamicArtworkTheme && currentTheme.isFromArtwork) {
            val nextMode = if (currentTheme.isDark) ArtworkThemeMode.LIGHT else ArtworkThemeMode.DARK
            controller.updateSettings { it.copy(artworkThemeMode = nextMode) }
        } else {
            val nextId = if (currentTheme.isDark) "daylight" else "obsidian"
            controller.updateSettings { it.copy(themeId = nextId) }
        }
    }

    fun setThemeId(id: String) {
        controller.updateSettings { it.copy(themeId = id) }
    }

    fun setDynamicArtworkTheme(enabled: Boolean) {
        controller.updateSettings { it.copy(dynamicArtworkTheme = enabled) }
    }

    fun setArtworkThemeMode(mode: ArtworkThemeMode) {
        controller.updateSettings { it.copy(artworkThemeMode = mode) }
    }

    fun setPlayerVisualMode(mode: PlayerVisualMode) {
        controller.updateSettings { it.copy(playerVisualMode = mode) }
    }

    fun setLivingAnimationEnabled(enabled: Boolean) {
        controller.updateSettings { it.copy(livingAnimationEnabled = enabled) }
    }

    fun setWidgetThemeId(id: String) {
        controller.updateSettings { it.copy(widgetThemeId = id) }
    }

    fun setLanguageCode(code: String) {
        controller.updateSettings { it.copy(languageCode = code) }
    }

    fun setMinDurationSec(sec: Int) {
        controller.updateSettings { it.copy(minDurationSec = sec) }
        scanLibrary()
    }

    // ─── Playlists ────────────────────────────────────────────────────────────

    fun createPlaylist(name: String, initialSong: Song? = null) {
        val ids = if (initialSong != null) listOf(initialSong.id) else emptyList()
        _playlists.value = store.createPlaylist(name, ids)
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _playlists.value.filterNot { it.id == playlistId }
        store.savePlaylists(updated)
        _playlists.value = updated
        if ((_detailCollection.value as? CollectionDetail.PlaylistDetail)?.playlistId == playlistId) {
            _detailCollection.value = null
        }
    }

    fun addSongToPlaylist(playlistId: String, songId: Long) {
        val updated = _playlists.value.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(songIds = (pl.songIds + songId).distinct())
            } else pl
        }
        store.savePlaylists(updated)
        _playlists.value = updated
        refreshOpenPlaylistDetail()
    }

    fun removeSongFromPlaylist(playlistId: String, songId: Long) {
        val updated = _playlists.value.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(songIds = pl.songIds.filterNot { it == songId })
            } else pl
        }
        store.savePlaylists(updated)
        _playlists.value = updated
        refreshOpenPlaylistDetail()
    }

    fun resolveSongsByIds(ids: List<Long>): List<Song> {
        val byId = _library.value.songs.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    private fun refreshOpenPlaylistDetail() {
        val current = _detailCollection.value as? CollectionDetail.PlaylistDetail ?: return
        val pl = _playlists.value.firstOrNull { it.id == current.playlistId } ?: return
        val songs = resolveSongsByIds(pl.songIds)
        _detailCollection.value = current.copy(songs = songs)
    }
}
