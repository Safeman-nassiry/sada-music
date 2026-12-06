package com.sadamusic.player.model

import kotlinx.serialization.Serializable

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val dateAddedSec: Long = 0L,
    val mimeType: String = "",
    val bitrateKbps: Int = 0,
    val folderPath: String = "",
    val folderName: String = "",
    val contentUri: String = "",
    val albumArtUri: String = "",
    val sizeBytes: Long = 0L
) {
    val cleanTitle: String get() = title.ifBlank { "Unknown Track" }
    val cleanArtist: String get() = artist.ifBlank { "Unknown Artist" }
    val cleanAlbum: String get() = album.ifBlank { "Unknown Album" }
}

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val year: Int,
    val artUri: String,
    val songs: List<Song>
) {
    val songCount: Int get() = songs.size
    val totalDurationMs: Long get() = songs.sumOf { it.durationMs }
}

data class Artist(
    val name: String,
    val albumCount: Int,
    val songs: List<Song>
) {
    val songCount: Int get() = songs.size
}

data class MusicFolder(
    val path: String,
    val name: String,
    val songs: List<Song>
) {
    val songCount: Int get() = songs.size
}

data class LibrarySnapshot(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<MusicFolder> = emptyList()
) {
    val isEmpty: Boolean get() = songs.isEmpty()
}

@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val songIds: List<Long> = emptyList(),
    val createdAtMs: Long = 0L
)

@Serializable
enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

@Serializable
enum class SortOrder {
    TITLE,
    ARTIST,
    ALBUM,
    DATE_ADDED,
    DURATION
}

@Serializable
enum class ArtworkThemeMode {
    AUTO,
    DARK,
    LIGHT
}

@Serializable
enum class PlayerVisualMode {
    HUMAN_3D,
    PARTICLE_3D,
    ARTWORK_WITH_3D_FALLBACK
}

enum class NavTab {
    PLAYER,
    LIBRARY,
    SEARCH,
    COLLECTIONS
}

enum class LibraryCategory {
    SONGS,
    ALBUMS,
    ARTISTS,
    FOLDERS
}

@Serializable
data class AppSettings(
    val themeId: String = "daylight",
    val dynamicArtworkTheme: Boolean = true,
    val artworkThemeMode: ArtworkThemeMode = ArtworkThemeMode.AUTO,
    val playerVisualMode: PlayerVisualMode = PlayerVisualMode.HUMAN_3D,
    val livingAnimationEnabled: Boolean = true,
    val languageCode: String = "en",
    val minDurationSec: Int = 5,
    val playbackSpeed: Float = 1.0f,
    val widgetThemeId: String = "electric-blue",
    val sortOrder: SortOrder = SortOrder.TITLE,
    val sortAscending: Boolean = true
)

@Serializable
data class PersistedPlaybackState(
    val queueSongIds: List<Long> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF
)

data class PlaybackSnapshot(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val sleepTimerRemainingSec: Int? = null,
    val sleepAtEndOfTrack: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}
