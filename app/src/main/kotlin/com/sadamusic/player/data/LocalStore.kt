package com.sadamusic.player.data

import android.content.Context
import com.sadamusic.player.model.AppSettings
import com.sadamusic.player.model.PersistedPlaybackState
import com.sadamusic.player.model.UserPlaylist
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Private, strictly local preferences & collection storage (MODE_PRIVATE, allowBackup=false).
 * All reads are resilient to malformed data and strictly bounded in size.
 */
class LocalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrDefault(AppSettings())
            .let { s ->
                s.copy(
                    playbackSpeed = s.playbackSpeed.coerceIn(0.5f, 2.0f),
                    minDurationSec = s.minDurationSec.coerceIn(0, 120)
                )
            }
    }

    fun saveSettings(settings: AppSettings) {
        val safe = settings.copy(
            playbackSpeed = settings.playbackSpeed.coerceIn(0.5f, 2.0f),
            minDurationSec = settings.minDurationSec.coerceIn(0, 120)
        )
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(safe)).apply()
    }

    fun loadFavoriteIds(): Set<Long> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptySet()
        return runCatching { json.decodeFromString<List<Long>>(raw).take(MAX_FAVORITES).toSet() }
            .getOrDefault(emptySet())
    }

    fun saveFavoriteIds(ids: Set<Long>) {
        prefs.edit().putString(KEY_FAVORITES, json.encodeToString(ids.take(MAX_FAVORITES))).apply()
    }

    fun loadRecentIds(): List<Long> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<Long>>(raw).take(MAX_RECENTS) }
            .getOrDefault(emptyList())
    }

    fun pushRecentId(songId: Long): List<Long> {
        val updated = (listOf(songId) + loadRecentIds().filterNot { it == songId }).take(MAX_RECENTS)
        prefs.edit().putString(KEY_RECENTS, json.encodeToString(updated)).apply()
        return updated
    }

    fun loadPlaylists(): List<UserPlaylist> {
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<UserPlaylist>>(raw).take(MAX_PLAYLISTS) }
            .getOrDefault(emptyList())
    }

    fun savePlaylists(playlists: List<UserPlaylist>) {
        val bounded = playlists.take(MAX_PLAYLISTS).map {
            it.copy(
                name = MediaSecurity.sanitizePlaylistName(it.name).ifBlank { "Playlist" },
                songIds = it.songIds.distinct().take(MAX_SONGS_PER_PLAYLIST)
            )
        }
        prefs.edit().putString(KEY_PLAYLISTS, json.encodeToString(bounded)).apply()
    }

    fun createPlaylist(name: String, initialSongIds: List<Long> = emptyList()): List<UserPlaylist> {
        val cleanName = MediaSecurity.sanitizePlaylistName(name)
        if (cleanName.isBlank()) return loadPlaylists()
        val current = loadPlaylists()
        val created = UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            songIds = initialSongIds.distinct().take(MAX_SONGS_PER_PLAYLIST),
            createdAtMs = System.currentTimeMillis()
        )
        val updated = (listOf(created) + current).take(MAX_PLAYLISTS)
        savePlaylists(updated)
        return updated
    }

    fun loadPlaybackState(): PersistedPlaybackState {
        val raw = prefs.getString(KEY_PLAYBACK_STATE, null) ?: return PersistedPlaybackState()
        return runCatching { json.decodeFromString<PersistedPlaybackState>(raw) }
            .getOrDefault(PersistedPlaybackState())
    }

    fun savePlaybackState(state: PersistedPlaybackState) {
        val bounded = state.copy(
            queueSongIds = state.queueSongIds.take(MAX_PERSISTED_QUEUE),
            positionMs = state.positionMs.coerceAtLeast(0L)
        )
        prefs.edit().putString(KEY_PLAYBACK_STATE, json.encodeToString(bounded)).apply()
    }

    companion object {
        private const val PREFS_NAME = "sada_music_local_store_v1"
        private const val KEY_SETTINGS = "settings"
        private const val KEY_FAVORITES = "favorite_ids"
        private const val KEY_RECENTS = "recent_ids"
        private const val KEY_PLAYLISTS = "playlists"
        private const val KEY_PLAYBACK_STATE = "playback_state"

        private const val MAX_FAVORITES = 5_000
        private const val MAX_RECENTS = 60
        private const val MAX_PLAYLISTS = 200
        private const val MAX_SONGS_PER_PLAYLIST = 2_000
        private const val MAX_PERSISTED_QUEUE = 1_000
    }
}
