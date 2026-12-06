package com.sadamusic.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.sadamusic.player.MainActivity
import com.sadamusic.player.R
import com.sadamusic.player.SadaApplication
import com.sadamusic.player.audio.SadaPlaybackService
import com.sadamusic.player.model.AppSettings
import com.sadamusic.player.model.PlaybackSnapshot

const val WIDGET_ACTION_TOGGLE_PLAY = "com.sadamusic.player.WIDGET_TOGGLE_PLAY"
const val WIDGET_ACTION_NEXT = "com.sadamusic.player.WIDGET_NEXT"
const val WIDGET_ACTION_PREV = "com.sadamusic.player.WIDGET_PREV"
const val WIDGET_ACTION_SHUFFLE = "com.sadamusic.player.WIDGET_SHUFFLE"

abstract class BaseSadaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? SadaApplication ?: return
        SadaWidgetUpdater.updateAll(
            context,
            app.playbackController.snapshot.value,
            app.playbackController.settings.value
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val serviceAction = when (intent.action) {
            WIDGET_ACTION_TOGGLE_PLAY -> SadaPlaybackService.ACTION_TOGGLE_PLAY
            WIDGET_ACTION_NEXT -> SadaPlaybackService.ACTION_NEXT
            WIDGET_ACTION_PREV -> SadaPlaybackService.ACTION_PREV
            WIDGET_ACTION_SHUFFLE -> SadaPlaybackService.ACTION_SHUFFLE
            else -> return
        }
        val svcIntent = Intent(context, SadaPlaybackService::class.java).apply {
            action = serviceAction
        }
        runCatching { ContextCompat.startForegroundService(context, svcIntent) }
            .onFailure { runCatching { context.startService(svcIntent) } }
    }
}

class SadaCapsuleWidgetProvider : BaseSadaWidgetProvider()
class SadaCardWidgetProvider : BaseSadaWidgetProvider()

object SadaWidgetUpdater {
    fun updateAll(context: Context, snapshot: PlaybackSnapshot, settings: AppSettings) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val capsuleIds = manager.getAppWidgetIds(ComponentName(context, SadaCapsuleWidgetProvider::class.java))
        val cardIds = manager.getAppWidgetIds(ComponentName(context, SadaCardWidgetProvider::class.java))

        if (capsuleIds.isNotEmpty()) {
            val views = buildViews(context, R.layout.widget_sada_capsule, snapshot, settings, isCard = false)
            capsuleIds.forEach { manager.updateAppWidget(it, views) }
        }
        if (cardIds.isNotEmpty()) {
            val views = buildViews(context, R.layout.widget_sada_card, snapshot, settings, isCard = true)
            cardIds.forEach { manager.updateAppWidget(it, views) }
        }
    }

    private fun buildViews(
        context: Context,
        layoutId: Int,
        snapshot: PlaybackSnapshot,
        settings: AppSettings,
        isCard: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutId)
        val isLight = settings.widgetThemeId == "daylight" || settings.widgetThemeId == "swiss"

        val bgRes = when (settings.widgetThemeId) {
            "daylight" -> R.drawable.widget_bg_daylight
            "crimson" -> R.drawable.widget_bg_crimson
            "ultraviolet" -> R.drawable.widget_bg_ultraviolet
            "emerald" -> R.drawable.widget_bg_emerald
            "swiss" -> R.drawable.widget_bg_swiss
            "obsidian" -> R.drawable.widget_bg_obsidian
            else -> R.drawable.widget_bg_electric_blue
        }
        views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

        val primaryColor = if (isLight) Color.parseColor("#0F0F10") else Color.WHITE
        val mutedColor = if (isLight) Color.parseColor("#64646C") else Color.parseColor("#CCFFFFFF")

        val song = snapshot.currentSong
        views.setTextViewText(R.id.widget_title, song?.cleanTitle ?: "Sada")
        views.setTextViewText(R.id.widget_subtitle, song?.cleanArtist ?: "Offline Music")
        views.setTextColor(R.id.widget_title, primaryColor)
        views.setTextColor(R.id.widget_subtitle, mutedColor)

        views.setImageViewResource(
            R.id.widget_btn_play,
            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        views.setInt(
            R.id.widget_btn_play,
            "setBackgroundResource",
            if (isLight) R.drawable.widget_play_btn_dark else R.drawable.widget_play_btn_light
        )
        views.setInt(R.id.widget_btn_play, "setColorFilter", if (isLight) Color.WHITE else Color.parseColor("#0A0C12"))
        views.setInt(R.id.widget_btn_prev, "setColorFilter", primaryColor)
        views.setInt(R.id.widget_btn_next, "setColorFilter", primaryColor)

        if (isCard) {
            views.setInt(R.id.widget_btn_shuffle, "setColorFilter", if (snapshot.shuffleEnabled) primaryColor else mutedColor)
            val app = context.applicationContext as? SadaApplication
            val cachedArt = if (song != null && app != null) {
                app.artworkLoader.getCached(song, 256) ?: app.artworkLoader.getCached(song, 128)
            } else null
            if (cachedArt != null) {
                views.setImageViewBitmap(R.id.widget_art, cachedArt)
            } else {
                views.setImageViewResource(R.id.widget_art, R.drawable.ic_stat_sada)
            }
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

        val providerClass = if (isCard) SadaCardWidgetProvider::class.java else SadaCapsuleWidgetProvider::class.java
        fun broadcastIntent(action: String, reqCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                reqCode,
                Intent(context, providerClass).apply { this.action = action },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        views.setOnClickPendingIntent(R.id.widget_btn_play, broadcastIntent(WIDGET_ACTION_TOGGLE_PLAY, 101))
        views.setOnClickPendingIntent(R.id.widget_btn_prev, broadcastIntent(WIDGET_ACTION_PREV, 102))
        views.setOnClickPendingIntent(R.id.widget_btn_next, broadcastIntent(WIDGET_ACTION_NEXT, 103))
        if (isCard) {
            views.setOnClickPendingIntent(R.id.widget_btn_shuffle, broadcastIntent(WIDGET_ACTION_SHUFFLE, 104))
        }

        return views
    }
}
