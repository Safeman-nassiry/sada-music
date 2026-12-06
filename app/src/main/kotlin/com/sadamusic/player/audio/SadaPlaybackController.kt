package com.sadamusic.player.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.sadamusic.player.data.ArtworkLoader
import com.sadamusic.player.data.LocalStore
import com.sadamusic.player.model.AppSettings
import com.sadamusic.player.model.PersistedPlaybackState
import com.sadamusic.player.model.PlaybackSnapshot
import com.sadamusic.player.model.RepeatMode
import com.sadamusic.player.model.Song
import com.sadamusic.player.widget.SadaWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Central state & queue coordinator bridging Compose UI, Widgets, and SadaPlaybackService (Media3).
 * Handles queue edits, shuffle/repeat, playback speed, sleep timer (with fade-out & end-of-track),
 * and automatic playback state restoration across launches.
 */
class SadaPlaybackController(
    private val context: Context,
    private val store: LocalStore,
    val artworkLoader: ArtworkLoader
) {
    val spectrumAnalyzer = AudioSpectrumAnalyzer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _snapshot = MutableStateFlow(
        PlaybackSnapshot(playbackSpeed = _settings.value.playbackSpeed)
    )
    val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

    private val _favoriteIds = MutableStateFlow(store.loadFavoriteIds())
    val favoriteIds: StateFlow<Set<Long>> = _favoriteIds.asStateFlow()

    private val _recentIds = MutableStateFlow(store.loadRecentIds())
    val recentIds: StateFlow<List<Long>> = _recentIds.asStateFlow()

    // Direct callbacks attached by SadaPlaybackService when running
    internal var onServiceSetQueue: ((songs: List<Song>, startIndex: Int, startPositionMs: Long, playImmediately: Boolean) -> Unit)? = null
    internal var onServiceTogglePlayPause: (() -> Unit)? = null
    internal var onServicePause: (() -> Unit)? = null
    internal var onServiceNext: (() -> Unit)? = null
    internal var onServicePrev: (() -> Unit)? = null
    internal var onServiceSeekTo: ((Long) -> Unit)? = null
    internal var onServiceSeekToQueueIndex: ((Int) -> Unit)? = null
    internal var onServiceSetShuffle: ((Boolean) -> Unit)? = null
    internal var onServiceSetRepeat: ((RepeatMode) -> Unit)? = null
    internal var onServiceSetSpeed: ((Float) -> Unit)? = null
    internal var onServiceSetVolume: ((Float) -> Unit)? = null
    internal var onServiceInsertNext: ((Song) -> Unit)? = null
    internal var onServiceAppendQueue: ((Song) -> Unit)? = null
    internal var onServiceRemoveAt: ((Int) -> Unit)? = null
    internal var onServiceRefreshNotification: (() -> Unit)? = null

    private var pendingStartQueue: Triple<List<Song>, Int, Pair<Long, Boolean>>? = null
    private var sleepTimerJob: Job? = null

    fun consumePendingQueue(): Triple<List<Song>, Int, Pair<Long, Boolean>>? {
        val pending = pendingStartQueue
        pendingStartQueue = null
        return pending
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        store.saveSettings(next)
        if (_snapshot.value.playbackSpeed != next.playbackSpeed) {
            _snapshot.value = _snapshot.value.copy(playbackSpeed = next.playbackSpeed)
            onServiceSetSpeed?.invoke(next.playbackSpeed)
        }
        SadaWidgetUpdater.updateAll(context, _snapshot.value, next)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        updateSettings { it.copy(playbackSpeed = clamped) }
    }

    fun restoreFromLibrary(allSongs: List<Song>) {
        if (_snapshot.value.queue.isNotEmpty() || allSongs.isEmpty()) return
        val persisted = store.loadPlaybackState()
        val byId = allSongs.associateBy { it.id }
        val restoredQueue = persisted.queueSongIds.mapNotNull { byId[it] }
        if (restoredQueue.isEmpty()) return

        val safeIndex = persisted.currentIndex.coerceIn(0, restoredQueue.lastIndex)
        val song = restoredQueue[safeIndex]
        _snapshot.value = _snapshot.value.copy(
            currentSong = song,
            queue = restoredQueue,
            currentIndex = safeIndex,
            positionMs = persisted.positionMs.coerceIn(0L, song.durationMs.coerceAtLeast(0L)),
            durationMs = song.durationMs,
            shuffleEnabled = persisted.shuffleEnabled,
            repeatMode = persisted.repeatMode,
            playbackSpeed = _settings.value.playbackSpeed
        )
        SadaWidgetUpdater.updateAll(context, _snapshot.value, _settings.value)
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0, startPositionMs: Long = 0L, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val targetSong = songs[safeIndex]

        val nextSnap = _snapshot.value.copy(
            currentSong = targetSong,
            queue = songs,
            currentIndex = safeIndex,
            positionMs = startPositionMs,
            durationMs = targetSong.durationMs,
            isBuffering = true,
            shuffleEnabled = shuffle
        )
        _snapshot.value = nextSnap
        recordRecent(targetSong.id)
        persistState(nextSnap)
        SadaWidgetUpdater.updateAll(context, nextSnap, _settings.value)

        val callback = onServiceSetQueue
        if (callback != null) {
            onServiceSetShuffle?.invoke(shuffle)
            callback.invoke(songs, safeIndex, startPositionMs, true)
        } else {
            pendingStartQueue = Triple(songs, safeIndex, startPositionMs to true)
            startServiceWithAction(SadaPlaybackService.ACTION_START_PENDING)
        }
    }

    fun shuffleAll(songs: List<Song>) {
        if (songs.isEmpty()) return
        val shuffled = songs.shuffled()
        playQueue(shuffled, startIndex = 0, shuffle = false)
    }

    fun togglePlayPause() {
        val snap = _snapshot.value
        val cb = onServiceTogglePlayPause
        if (cb != null) {
            cb.invoke()
        } else if (snap.queue.isNotEmpty()) {
            val idx = snap.currentIndex.coerceIn(0, snap.queue.lastIndex)
            pendingStartQueue = Triple(snap.queue, idx, snap.positionMs to true)
            startServiceWithAction(SadaPlaybackService.ACTION_START_PENDING)
        }
    }

    fun pause() {
        onServicePause?.invoke()
    }

    fun next() {
        val cb = onServiceNext
        if (cb != null) {
            cb.invoke()
        } else {
            val snap = _snapshot.value
            if (snap.queue.isNotEmpty()) {
                val nextIdx = (snap.currentIndex + 1) % snap.queue.size
                playQueue(snap.queue, nextIdx)
            }
        }
    }

    fun previous() {
        val cb = onServicePrev
        if (cb != null) {
            cb.invoke()
        } else {
            val snap = _snapshot.value
            if (snap.queue.isNotEmpty()) {
                val prevIdx = if (snap.currentIndex > 0) snap.currentIndex - 1 else snap.queue.lastIndex
                playQueue(snap.queue, prevIdx)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val safePos = positionMs.coerceIn(0L, _snapshot.value.durationMs.coerceAtLeast(0L))
        _snapshot.value = _snapshot.value.copy(positionMs = safePos)
        onServiceSeekTo?.invoke(safePos)
    }

    fun jumpToQueueIndex(index: Int) {
        val q = _snapshot.value.queue
        if (index !in q.indices) return
        val cb = onServiceSeekToQueueIndex
        if (cb != null) {
            cb.invoke(index)
        } else {
            playQueue(q, index)
        }
    }

    fun playNext(song: Song) {
        val snap = _snapshot.value
        if (snap.queue.isEmpty()) {
            playQueue(listOf(song), 0)
            return
        }
        val insertIdx = (snap.currentIndex + 1).coerceIn(0, snap.queue.size)
        val updated = snap.queue.toMutableList().apply { add(insertIdx, song) }
        _snapshot.value = snap.copy(queue = updated)
        persistState(_snapshot.value)
        onServiceInsertNext?.invoke(song)
    }

    fun addToQueue(song: Song) {
        val snap = _snapshot.value
        if (snap.queue.isEmpty()) {
            playQueue(listOf(song), 0)
            return
        }
        val updated = snap.queue + song
        _snapshot.value = snap.copy(queue = updated)
        persistState(_snapshot.value)
        onServiceAppendQueue?.invoke(song)
    }

    fun removeFromQueue(index: Int) {
        val snap = _snapshot.value
        if (index !in snap.queue.indices || index == snap.currentIndex) return
        val updated = snap.queue.toMutableList().apply { removeAt(index) }
        val newCurrentIdx = if (index < snap.currentIndex) snap.currentIndex - 1 else snap.currentIndex
        _snapshot.value = snap.copy(queue = updated, currentIndex = newCurrentIdx)
        persistState(_snapshot.value)
        onServiceRemoveAt?.invoke(index)
    }

    fun toggleShuffle() {
        val next = !_snapshot.value.shuffleEnabled
        _snapshot.value = _snapshot.value.copy(shuffleEnabled = next)
        onServiceSetShuffle?.invoke(next)
        persistState(_snapshot.value)
    }

    fun cycleRepeatMode() {
        val next = when (_snapshot.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _snapshot.value = _snapshot.value.copy(repeatMode = next)
        onServiceSetRepeat?.invoke(next)
        persistState(_snapshot.value)
    }

    fun toggleFavorite(songId: Long) {
        val current = _favoriteIds.value
        val updated = if (current.contains(songId)) current - songId else current + songId
        _favoriteIds.value = updated
        store.saveFavoriteIds(updated)
    }

    fun isFavorite(songId: Long): Boolean = _favoriteIds.value.contains(songId)

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        onServiceSetVolume?.invoke(1f)
        if (minutes == null || minutes <= 0) {
            _snapshot.value = _snapshot.value.copy(
                sleepTimerRemainingSec = null,
                sleepAtEndOfTrack = false
            )
            return
        }
        val totalSec = minutes * 60
        _snapshot.value = _snapshot.value.copy(
            sleepTimerRemainingSec = totalSec,
            sleepAtEndOfTrack = false
        )
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _snapshot.value = _snapshot.value.copy(sleepTimerRemainingSec = remaining)
                // Gentle fade-out in the final 5 seconds
                if (remaining in 1..5) {
                    onServiceSetVolume?.invoke((remaining / 5f).coerceIn(0.15f, 1f))
                }
            }
            onServicePause?.invoke()
            onServiceSetVolume?.invoke(1f)
            _snapshot.value = _snapshot.value.copy(sleepTimerRemainingSec = null)
        }
    }

    fun setSleepAtEndOfTrack(enabled: Boolean) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        onServiceSetVolume?.invoke(1f)
        _snapshot.value = _snapshot.value.copy(
            sleepTimerRemainingSec = null,
            sleepAtEndOfTrack = enabled
        )
    }

    // ─── Service State Callbacks ──────────────────────────────────────────────

    internal fun onServicePlaybackChanged(
        isPlaying: Boolean,
        isBuffering: Boolean,
        currentIndex: Int,
        positionMs: Long,
        durationMs: Long
    ) {
        val prev = _snapshot.value
        val song = prev.queue.getOrNull(currentIndex) ?: prev.currentSong
        val trackChanged = song != null && song.id != prev.currentSong?.id

        // Handle "Sleep at end of track" cleanly when ExoPlayer advances to the next track
        if (trackChanged && prev.sleepAtEndOfTrack) {
            onServicePause?.invoke()
            val updated = prev.copy(
                currentSong = song,
                currentIndex = currentIndex,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = durationMs.takeIf { it > 0L } ?: song.durationMs,
                sleepAtEndOfTrack = false
            )
            _snapshot.value = updated
            persistState(updated)
            SadaWidgetUpdater.updateAll(context, updated, _settings.value)
            return
        }

        val resolvedDuration = durationMs.takeIf { it > 0L } ?: song?.durationMs ?: prev.durationMs
        val updated = prev.copy(
            currentSong = song,
            currentIndex = if (currentIndex in prev.queue.indices) currentIndex else prev.currentIndex,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = resolvedDuration
        )
        _snapshot.value = updated

        if (trackChanged) {
            recordRecent(song.id)
            persistState(updated)
            SadaWidgetUpdater.updateAll(context, updated, _settings.value)
        } else if (prev.isPlaying != isPlaying) {
            persistState(updated)
            SadaWidgetUpdater.updateAll(context, updated, _settings.value)
        }
    }

    internal fun onServicePositionTick(positionMs: Long, durationMs: Long) {
        val prev = _snapshot.value
        val resolvedDuration = durationMs.takeIf { it > 0L } ?: prev.durationMs
        _snapshot.value = prev.copy(
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = resolvedDuration
        )
    }

    private fun recordRecent(songId: Long) {
        if (songId <= 0L) return
        _recentIds.value = store.pushRecentId(songId)
    }

    private fun persistState(snap: PlaybackSnapshot) {
        if (snap.queue.isEmpty()) return
        store.savePlaybackState(
            PersistedPlaybackState(
                queueSongIds = snap.queue.map { it.id },
                currentIndex = snap.currentIndex.coerceAtLeast(0),
                positionMs = snap.positionMs,
                shuffleEnabled = snap.shuffleEnabled,
                repeatMode = snap.repeatMode
            )
        )
    }

    private fun startServiceWithAction(action: String) {
        val intent = Intent(context, SadaPlaybackService::class.java).apply {
            this.action = action
        }
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }.onFailure {
            runCatching { context.startService(intent) }
        }
    }
}
