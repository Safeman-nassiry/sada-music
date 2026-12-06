package com.sadamusic.player.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.sadamusic.player.MainActivity
import com.sadamusic.player.R
import com.sadamusic.player.SadaApplication
import com.sadamusic.player.data.MediaSecurity
import com.sadamusic.player.model.RepeatMode
import com.sadamusic.player.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 100% Offline Media3 Foreground Playback Service for Sada.
 * - Gapless queue playback via ExoPlayer with audio focus & Bluetooth/headset unplug auto-pause.
 * - Rich MediaStyle lockscreen & shade notification with real album cover art.
 * - Zero ForegroundServiceDidNotStartInTimeException via immediate foreground promotion.
 */
@OptIn(UnstableApi::class)
class SadaPlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var isInForeground = false
    private var positionJob: Job? = null
    private var cachedNotificationSongId: Long = Long.MIN_VALUE
    private var cachedNotificationArt: Bitmap? = null

    private val controller: SadaPlaybackController
        get() = (application as SadaApplication).playbackController

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val spectrumProcessor = AudioSpectrumProcessor(controller.spectrumAnalyzer)
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(spectrumProcessor))
                    .build()
            }
        }

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exo.playbackParameters = PlaybackParameters(controller.settings.value.playbackSpeed)
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && controller.snapshot.value.sleepAtEndOfTrack) {
                    controller.setSleepAtEndOfTrack(false)
                }
                syncControllerState()
                updatePositionTicker()
                postMediaNotification(forceForeground = exo.isPlaying || playbackState == Player.STATE_BUFFERING)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                controller.spectrumAnalyzer.setPlaying(isPlaying)
                syncControllerState()
                updatePositionTicker()
                postMediaNotification(forceForeground = isPlaying)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncControllerState()
                refreshNotificationArtAndPost(forceForeground = exo.isPlaying)
            }

            override fun onPlayerError(error: PlaybackException) {
                // Skip gracefully to next playable item if a local file was removed
                if (exo.hasNextMediaItem()) {
                    exo.seekToNextMediaItem()
                    exo.prepare()
                    exo.play()
                } else {
                    syncControllerState()
                    postMediaNotification(forceForeground = false)
                }
            }
        })

        player = exo

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, exo)
            .setId("sada_music_session")
            .setSessionActivity(openAppIntent)
            .build()

        postMediaNotification(forceForeground = true)
        attachControllerCallbacks(exo)

        // Hydrate any queue requested before service was created
        controller.consumePendingQueue()?.let { (songs, startIdx, posAndPlay) ->
            loadQueueIntoPlayer(exo, songs, startIdx, posAndPlay.first, posAndPlay.second)
        }
    }

    private fun attachControllerCallbacks(exo: ExoPlayer) {
        controller.onServiceSetQueue = { songs, startIdx, startPos, playNow ->
            loadQueueIntoPlayer(exo, songs, startIdx, startPos, playNow)
        }
        controller.onServiceTogglePlayPause = {
            if (exo.isPlaying) {
                exo.pause()
            } else if (exo.mediaItemCount > 0) {
                if (exo.playbackState == Player.STATE_ENDED) {
                    exo.seekTo(0, 0L)
                }
                exo.play()
            } else {
                val snap = controller.snapshot.value
                if (snap.queue.isNotEmpty()) {
                    val idx = snap.currentIndex.coerceIn(0, snap.queue.lastIndex)
                    loadQueueIntoPlayer(exo, snap.queue, idx, snap.positionMs, true)
                }
            }
        }
        controller.onServicePause = {
            exo.pause()
        }
        controller.onServiceNext = {
            if (exo.hasNextMediaItem()) {
                exo.seekToNextMediaItem()
                exo.play()
            } else if (exo.mediaItemCount > 0) {
                exo.seekTo(0, 0L)
                exo.play()
            }
        }
        controller.onServicePrev = {
            if (exo.currentPosition > 3_500L) {
                exo.seekTo(0L)
            } else if (exo.hasPreviousMediaItem()) {
                exo.seekToPreviousMediaItem()
                exo.play()
            } else if (exo.mediaItemCount > 0) {
                exo.seekTo(exo.mediaItemCount - 1, 0L)
                exo.play()
            }
        }
        controller.onServiceSeekTo = { posMs ->
            exo.seekTo(posMs.coerceAtLeast(0L))
            syncControllerState()
        }
        controller.onServiceSeekToQueueIndex = { idx ->
            if (idx in 0 until exo.mediaItemCount) {
                exo.seekTo(idx, 0L)
                exo.play()
            }
        }
        controller.onServiceSetShuffle = { enabled ->
            exo.shuffleModeEnabled = enabled
        }
        controller.onServiceSetRepeat = { mode ->
            exo.repeatMode = mode.toExoRepeatMode()
        }
        controller.onServiceSetSpeed = { speed ->
            exo.playbackParameters = PlaybackParameters(speed.coerceIn(0.5f, 2.0f))
        }
        controller.onServiceSetVolume = { vol ->
            exo.volume = vol.coerceIn(0f, 1f)
        }
        controller.onServiceInsertNext = { song ->
            toMediaItem(song)?.let { item ->
                val insertPos = (exo.currentMediaItemIndex + 1).coerceIn(0, exo.mediaItemCount)
                exo.addMediaItem(insertPos, item)
            }
        }
        controller.onServiceAppendQueue = { song ->
            toMediaItem(song)?.let { item ->
                exo.addMediaItem(item)
            }
        }
        controller.onServiceRemoveAt = { idx ->
            if (idx in 0 until exo.mediaItemCount && idx != exo.currentMediaItemIndex) {
                exo.removeMediaItem(idx)
            }
        }
        controller.onServiceRefreshNotification = {
            refreshNotificationArtAndPost(forceForeground = exo.isPlaying)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!isInForeground) {
            postMediaNotification(forceForeground = true)
        }
        val exo = player
        when (intent?.action) {
            ACTION_START_PENDING -> {
                if (exo != null) {
                    controller.consumePendingQueue()?.let { (songs, startIdx, posAndPlay) ->
                        loadQueueIntoPlayer(exo, songs, startIdx, posAndPlay.first, posAndPlay.second)
                    }
                }
            }
            ACTION_TOGGLE_PLAY -> controller.togglePlayPause()
            ACTION_NEXT -> controller.next()
            ACTION_PREV -> controller.previous()
            ACTION_SHUFFLE -> controller.toggleShuffle()
            ACTION_STOP -> {
                exo?.stop()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                isInForeground = false
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        postMediaNotification(forceForeground = startInForegroundRequired || (player?.isPlaying == true))
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (player?.isPlaying != true) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isInForeground = false
            stopSelf()
        }
    }

    private fun loadQueueIntoPlayer(
        exo: ExoPlayer,
        songs: List<Song>,
        startIndex: Int,
        startPosMs: Long,
        playImmediately: Boolean
    ) {
        val items = songs.mapNotNull { toMediaItem(it) }
        if (items.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, items.lastIndex)
        exo.shuffleModeEnabled = controller.snapshot.value.shuffleEnabled
        exo.repeatMode = controller.snapshot.value.repeatMode.toExoRepeatMode()
        exo.playbackParameters = PlaybackParameters(controller.settings.value.playbackSpeed)
        exo.setMediaItems(items, safeIdx, startPosMs.coerceAtLeast(0L))
        exo.prepare()
        exo.playWhenReady = playImmediately
        syncControllerState()
        refreshNotificationArtAndPost(forceForeground = playImmediately)
    }

    private fun toMediaItem(song: Song): MediaItem? {
        if (!MediaSecurity.isSafeLocalAudioUri(song.contentUri)) return null
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(song.cleanTitle)
            .setArtist(song.cleanArtist)
            .setAlbumTitle(song.cleanAlbum)
        if (MediaSecurity.isSafeLocalAudioUri(song.albumArtUri)) {
            metaBuilder.setArtworkUri(Uri.parse(song.albumArtUri))
        }
        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(Uri.parse(song.contentUri))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private fun syncControllerState() {
        val exo = player ?: return
        val duration = exo.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        controller.onServicePlaybackChanged(
            isPlaying = exo.isPlaying,
            isBuffering = exo.playbackState == Player.STATE_BUFFERING,
            currentIndex = exo.currentMediaItemIndex,
            positionMs = exo.currentPosition.coerceAtLeast(0L),
            durationMs = duration
        )
    }

    private fun updatePositionTicker() {
        val exo = player ?: return
        if (exo.isPlaying) {
            if (positionJob?.isActive == true) return
            positionJob = serviceScope.launch {
                while (isActive && exo.isPlaying) {
                    val dur = exo.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
                    controller.onServicePositionTick(exo.currentPosition.coerceAtLeast(0L), dur)
                    delay(500L)
                }
            }
        } else {
            positionJob?.cancel()
            positionJob = null
        }
    }

    private fun refreshNotificationArtAndPost(forceForeground: Boolean) {
        val song = controller.snapshot.value.currentSong
        if (song == null) {
            cachedNotificationSongId = Long.MIN_VALUE
            cachedNotificationArt = null
            postMediaNotification(forceForeground)
            return
        }
        if (song.id == cachedNotificationSongId) {
            postMediaNotification(forceForeground)
            return
        }
        cachedNotificationSongId = song.id
        cachedNotificationArt = controller.artworkLoader.getCached(song, 256)
        postMediaNotification(forceForeground)
        if (cachedNotificationArt == null) {
            serviceScope.launch {
                val loaded = controller.artworkLoader.loadArtwork(song, 256)
                if (cachedNotificationSongId == song.id && loaded != null) {
                    cachedNotificationArt = loaded
                    postMediaNotification(forceForeground = player?.isPlaying == true)
                }
            }
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Sada Music Playback",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Offline local music playback controls"
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun postMediaNotification(forceForeground: Boolean) {
        val session = mediaSession ?: return
        val snap = controller.snapshot.value
        val song = snap.currentSong
        val isPlaying = snap.isPlaying || (player?.isPlaying == true)

        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        fun serviceAction(action: String, reqCode: Int): PendingIntent =
            PendingIntent.getService(
                this,
                reqCode,
                Intent(this, SadaPlaybackService::class.java).apply { this.action = action },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sada)
            .setContentTitle(song?.cleanTitle ?: "Sada")
            .setContentText(
                if (song != null) "${song.cleanArtist} · ${song.cleanAlbum}" else "Offline Music Player"
            )
            .setContentIntent(openAppIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setOngoing(isPlaying)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .addAction(R.drawable.ic_widget_prev, "Previous", serviceAction(ACTION_PREV, 11))
            .addAction(
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                if (isPlaying) "Pause" else "Play",
                serviceAction(ACTION_TOGGLE_PLAY, 12)
            )
            .addAction(R.drawable.ic_widget_next, "Next", serviceAction(ACTION_NEXT, 13))
            .setStyle(
                MediaStyleNotificationHelper.MediaStyle(session)
                    .setShowActionsInCompactView(0, 1, 2)
            )

        cachedNotificationArt?.let { builder.setLargeIcon(it) }

        val notification = builder.build()
        runCatching {
            if (forceForeground || !isInForeground) {
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                isInForeground = true
            } else {
                NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        positionJob?.cancel()
        serviceScope.cancel()
        controller.onServiceSetQueue = null
        controller.onServiceTogglePlayPause = null
        controller.onServicePause = null
        controller.onServiceNext = null
        controller.onServicePrev = null
        controller.onServiceSeekTo = null
        controller.onServiceSeekToQueueIndex = null
        controller.onServiceSetShuffle = null
        controller.onServiceSetRepeat = null
        controller.onServiceSetSpeed = null
        controller.onServiceSetVolume = null
        controller.onServiceInsertNext = null
        controller.onServiceAppendQueue = null
        controller.onServiceRemoveAt = null
        controller.onServiceRefreshNotification = null
        isInForeground = false
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    private fun RepeatMode.toExoRepeatMode(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    companion object {
        const val CHANNEL_ID = "sada_playback_channel"
        const val NOTIFICATION_ID = 20440
        const val ACTION_START_PENDING = "com.sadamusic.player.ACTION_START_PENDING"
        const val ACTION_TOGGLE_PLAY = "com.sadamusic.player.ACTION_TOGGLE_PLAY"
        const val ACTION_NEXT = "com.sadamusic.player.ACTION_NEXT"
        const val ACTION_PREV = "com.sadamusic.player.ACTION_PREV"
        const val ACTION_SHUFFLE = "com.sadamusic.player.ACTION_SHUFFLE"
        const val ACTION_STOP = "com.sadamusic.player.ACTION_STOP"
    }
}
