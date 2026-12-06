package com.sadamusic.player.ui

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sadamusic.player.BuildConfig
import com.sadamusic.player.data.ArtworkLoader
import com.sadamusic.player.i18n.AppStrings
import com.sadamusic.player.i18n.Localization
import com.sadamusic.player.model.AppSettings
import com.sadamusic.player.model.ArtworkThemeMode
import com.sadamusic.player.model.LibrarySnapshot
import com.sadamusic.player.model.PlaybackSnapshot
import com.sadamusic.player.model.PlayerVisualMode
import com.sadamusic.player.model.Song
import com.sadamusic.player.model.SortOrder
import com.sadamusic.player.model.UserPlaylist
import com.sadamusic.player.ui.theme.StudioThemeSpec
import com.sadamusic.player.ui.theme.StudioThemes
import java.util.Locale

private enum class SettingsRoute {
    HUB,
    APPEARANCE,
    PLAYBACK,
    LIBRARY,
    WIDGETS,
    LANGUAGE,
    ABOUT
}

/**
 * Chill FM-style drill-down Settings navigation:
 * Minimalist Hub list with hairline dividers & chevrons -> tap each row to enter its focused sub-page.
 */
@Composable
fun SettingsOverlay(
    theme: StudioThemeSpec,
    strings: AppStrings,
    settings: AppSettings,
    snapshot: PlaybackSnapshot,
    library: LibrarySnapshot,
    viewModel: MainViewModel,
    onClose: () -> Unit
) {
    var route by remember { mutableStateOf(SettingsRoute.HUB) }

    BackHandler {
        if (route != SettingsRoute.HUB) {
            route = SettingsRoute.HUB
        } else {
            onClose()
        }
    }

    val title = when (route) {
        SettingsRoute.HUB -> strings.settings
        SettingsRoute.APPEARANCE -> strings.appearance
        SettingsRoute.PLAYBACK -> strings.playbackAndAudio
        SettingsRoute.LIBRARY -> strings.library
        SettingsRoute.WIDGETS -> strings.homeWidgets
        SettingsRoute.LANGUAGE -> strings.language
        SettingsRoute.ABOUT -> strings.privacyAndAbout
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Minimal Top Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (route != SettingsRoute.HUB) {
                    IconButton(onClick = { route = SettingsRoute.HUB }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = theme.text
                        )
                    }
                } else {
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    color = theme.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = theme.textMuted)
            }
        }
        HorizontalDivider(color = theme.hairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            when (route) {
                SettingsRoute.HUB -> {
                    val speedLabel = String.format(Locale.US, "%.2g×", settings.playbackSpeed)
                    val sleepValue = when {
                        snapshot.sleepAtEndOfTrack -> strings.sleepEndOfTrack
                        snapshot.sleepTimerRemainingSec != null -> "${(snapshot.sleepTimerRemainingSec + 59) / 60}${strings.minutesShort}"
                        else -> speedLabel
                    }

                    SettingsNavRow(
                        label = strings.appearance,
                        value = if (theme.isFromArtwork) strings.dynamicAlbumTheme else theme.name,
                        theme = theme,
                        onClick = { route = SettingsRoute.APPEARANCE }
                    )
                    SettingsNavRow(
                        label = strings.playbackAndAudio,
                        value = sleepValue,
                        theme = theme,
                        onClick = { route = SettingsRoute.PLAYBACK }
                    )
                    SettingsNavRow(
                        label = strings.library,
                        value = strings.tracksCount(library.songs.size),
                        theme = theme,
                        onClick = { route = SettingsRoute.LIBRARY }
                    )
                    SettingsNavRow(
                        label = strings.homeWidgets,
                        value = StudioThemes.byId(settings.widgetThemeId).name,
                        theme = theme,
                        onClick = { route = SettingsRoute.WIDGETS }
                    )
                    SettingsNavRow(
                        label = strings.language,
                        value = Localization.labelForCode(settings.languageCode),
                        theme = theme,
                        onClick = { route = SettingsRoute.LANGUAGE }
                    )
                    SettingsNavRow(
                        label = strings.privacyAndAbout,
                        value = "v${BuildConfig.VERSION_NAME}",
                        theme = theme,
                        onClick = { route = SettingsRoute.ABOUT }
                    )
                }

                SettingsRoute.APPEARANCE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(top = 8.dp)) {
                        // Player Visual Mode (3D Listener vs 3D Sphere vs Cover Art / 3D fallback)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.playerVisual, color = theme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SelectablePill(
                                    label = strings.visualHuman3D,
                                    selected = settings.playerVisualMode == PlayerVisualMode.HUMAN_3D,
                                    theme = theme,
                                    onClick = { viewModel.setPlayerVisualMode(PlayerVisualMode.HUMAN_3D) }
                                )
                                SelectablePill(
                                    label = strings.visualParticle3D,
                                    selected = settings.playerVisualMode == PlayerVisualMode.PARTICLE_3D,
                                    theme = theme,
                                    onClick = { viewModel.setPlayerVisualMode(PlayerVisualMode.PARTICLE_3D) }
                                )
                                SelectablePill(
                                    label = strings.visualCoverOr3D,
                                    selected = settings.playerVisualMode == PlayerVisualMode.ARTWORK_WITH_3D_FALLBACK,
                                    theme = theme,
                                    onClick = { viewModel.setPlayerVisualMode(PlayerVisualMode.ARTWORK_WITH_3D_FALLBACK) }
                                )
                            }
                        }

                        HorizontalDivider(color = theme.hairline)

                        SettingsToggleRow(
                            title = strings.dynamicAlbumTheme,
                            subtitle = strings.dynamicAlbumThemeDesc,
                            checked = settings.dynamicArtworkTheme,
                            theme = theme,
                            onCheckedChange = { viewModel.setDynamicArtworkTheme(it) }
                        )

                        if (settings.dynamicArtworkTheme) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(strings.artworkThemeMode, color = theme.textMuted, fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        ArtworkThemeMode.AUTO to strings.modeAuto,
                                        ArtworkThemeMode.DARK to strings.modeDark,
                                        ArtworkThemeMode.LIGHT to strings.modeLight
                                    ).forEach { (mode, label) ->
                                        SelectablePill(
                                            label = label,
                                            selected = settings.artworkThemeMode == mode,
                                            theme = theme,
                                            onClick = { viewModel.setArtworkThemeMode(mode) }
                                        )
                                    }
                                }
                            }
                        }

                        SettingsToggleRow(
                            title = strings.livingMotion,
                            subtitle = strings.livingMotionDesc,
                            checked = settings.livingAnimationEnabled,
                            theme = theme,
                            onCheckedChange = { viewModel.setLivingAnimationEnabled(it) }
                        )

                        HorizontalDivider(color = theme.hairline)

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${strings.fallbackTheme} · ${strings.livingThemes}", color = theme.textMuted, fontSize = 13.sp)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StudioThemes.living.forEach { spec ->
                                    ThemeSwatchChip(
                                        spec = spec,
                                        selected = settings.themeId == spec.id,
                                        currentTheme = theme,
                                        onClick = { viewModel.setThemeId(spec.id) }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.minimalThemes, color = theme.textMuted, fontSize = 13.sp)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StudioThemes.minimal.forEach { spec ->
                                    ThemeSwatchChip(
                                        spec = spec,
                                        selected = settings.themeId == spec.id,
                                        currentTheme = theme,
                                        onClick = { viewModel.setThemeId(spec.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsRoute.PLAYBACK -> {
                    Column(verticalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.padding(top = 8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "${strings.playbackSpeed} · ${String.format(Locale.US, "%.2g×", settings.playbackSpeed)}",
                                color = theme.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0.75f, 1.0f, 1.15f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                    SelectablePill(
                                        label = String.format(Locale.US, "%.2g×", speed),
                                        selected = kotlin.math.abs(settings.playbackSpeed - speed) < 0.03f,
                                        theme = theme,
                                        onClick = { viewModel.controller.setPlaybackSpeed(speed) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = theme.hairline)

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val sleepStatus = when {
                                snapshot.sleepAtEndOfTrack -> strings.sleepEndOfTrack
                                snapshot.sleepTimerRemainingSec != null -> "${(snapshot.sleepTimerRemainingSec + 59) / 60} ${strings.minutesShort}"
                                else -> strings.sleepOff
                            }
                            Text(
                                "${strings.sleepTimer} · $sleepStatus",
                                color = theme.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SelectablePill(
                                    label = strings.sleepOff,
                                    selected = snapshot.sleepTimerRemainingSec == null && !snapshot.sleepAtEndOfTrack,
                                    theme = theme,
                                    onClick = { viewModel.controller.setSleepTimerMinutes(null) }
                                )
                                SelectablePill(
                                    label = strings.sleepEndOfTrack,
                                    selected = snapshot.sleepAtEndOfTrack,
                                    theme = theme,
                                    onClick = { viewModel.controller.setSleepAtEndOfTrack(true) }
                                )
                                listOf(10, 15, 30, 45, 60).forEach { min ->
                                    val activeMin = snapshot.sleepTimerRemainingSec?.let { (it + 59) / 60 }
                                    SelectablePill(
                                        label = "$min${strings.minutesShort}",
                                        selected = !snapshot.sleepAtEndOfTrack && activeMin != null && kotlin.math.abs(activeMin - min) <= 1,
                                        theme = theme,
                                        onClick = { viewModel.controller.setSleepTimerMinutes(min) }
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsRoute.LIBRARY -> {
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(top = 8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.minDurationFilter, color = theme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(strings.minDurationDesc, color = theme.textMuted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "Off", 5 to "5s", 15 to "15s", 30 to "30s").forEach { (sec, label) ->
                                    SelectablePill(
                                        label = label,
                                        selected = settings.minDurationSec == sec,
                                        theme = theme,
                                        onClick = { viewModel.setMinDurationSec(sec) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = theme.hairline)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.bgSubtle)
                                .border(0.75.dp, theme.hairline, RoundedCornerShape(12.dp))
                                .clickable { viewModel.scanLibrary(clearArtworkCache = true) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(strings.rescan, color = theme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    "${strings.tracksCount(library.songs.size)} · ${strings.albumsCount(library.albums.size)} · ${library.folders.size} ${strings.folders}",
                                    color = theme.textMuted,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = theme.text, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                SettingsRoute.WIDGETS -> {
                    val previewSpec = StudioThemes.byId(settings.widgetThemeId)
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(top = 8.dp)) {
                        // Live Capsule Preview matching selected Widget Theme
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.linearGradient(previewSpec.swatchColors))
                                .border(0.75.dp, theme.hairline, RoundedCornerShape(20.dp))
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = snapshot.currentSong?.cleanTitle ?: "Sada",
                                    color = previewSpec.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = snapshot.currentSong?.cleanArtist ?: "Offline Music",
                                    color = previewSpec.textMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = previewSpec.text, modifier = Modifier.size(20.dp))
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(previewSpec.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = previewSpec.accentFg, modifier = Modifier.size(20.dp))
                                }
                                Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = previewSpec.text, modifier = Modifier.size(20.dp))
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.widgetTheme, color = theme.textMuted, fontSize = 13.sp)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StudioThemes.widgetThemes.forEach { spec ->
                                    ThemeSwatchChip(
                                        spec = spec,
                                        selected = settings.widgetThemeId == spec.id,
                                        currentTheme = theme,
                                        onClick = { viewModel.setWidgetThemeId(spec.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsRoute.LANGUAGE -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Localization.supportedLanguages.forEach { (code, label) ->
                            val selected = settings.languageCode.equals(code, ignoreCase = true)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setLanguageCode(code) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 15.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) theme.text else theme.textMuted,
                                        fontSize = 15.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                                HorizontalDivider(color = theme.hairline)
                            }
                        }
                    }
                }

                SettingsRoute.ABOUT -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(theme.bgSubtle)
                                .border(0.75.dp, theme.hairline, RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = theme.activeDot, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.privacyBadge, color = theme.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(strings.privacyDetails, color = theme.textMuted, fontSize = 12.sp, lineHeight = 18.sp)
                            Text(
                                "Sada v${BuildConfig.VERSION_NAME}",
                                color = theme.textSubtle,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsNavRow(
    label: String,
    value: String,
    theme: StudioThemeSpec,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = theme.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = value,
                    color = theme.textMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = theme.textSubtle,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        HorizontalDivider(color = theme.hairline)
    }
}

@Composable
fun QueueOverlay(
    theme: StudioThemeSpec,
    strings: AppStrings,
    snapshot: PlaybackSnapshot,
    artworkLoader: ArtworkLoader,
    onJumpTo: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.bg.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(strings.upNext, color = theme.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text(strings.tracksCount(snapshot.queue.size), color = theme.textMuted, fontSize = 12.sp)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = theme.text)
            }
        }
        HorizontalDivider(color = theme.hairline)

        if (snapshot.queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.queueEmpty, color = theme.textMuted, fontSize = 14.sp)
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(snapshot.queue, key = { index, song -> "${index}_${song.id}" }) { index, song ->
                    val isCurrent = index == snapshot.currentIndex
                    CleanSongRow(
                        song = song,
                        isActive = isCurrent,
                        theme = theme,
                        artworkLoader = artworkLoader,
                        trailingDelete = if (!isCurrent) { { onRemove(index) } } else null,
                        onClick = { onJumpTo(index) }
                    )
                }
            }
        }
    }
}

@Composable
fun SongActionsOverlay(
    song: Song,
    theme: StudioThemeSpec,
    strings: AppStrings,
    isFavorite: Boolean,
    playlists: List<UserPlaylist>,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onCreatePlaylistWithSong: (String) -> Unit,
    onClose: () -> Unit
) {
    var pickingPlaylist by remember { mutableStateOf(false) }
    var newPlName by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(theme.bg)
                .border(0.75.dp, theme.hairline, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(song.cleanTitle, color = theme.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.cleanArtist, color = theme.textMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = theme.hairline)

            if (!pickingPlaylist) {
                ActionRow(Icons.Rounded.QueuePlayNext, strings.playNext, theme, onPlayNext)
                ActionRow(Icons.Rounded.Add, strings.addToQueue, theme, onAddToQueue)
                ActionRow(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                    theme,
                    onToggleFavorite
                )
                ActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, strings.addToPlaylist, theme) { pickingPlaylist = true }
            } else {
                Spacer(Modifier.height(6.dp))
                Text(strings.addToPlaylist, color = theme.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                playlists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAddToPlaylist(pl.id) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(pl.name, color = theme.text, fontSize = 15.sp)
                        Text("${pl.songIds.size}", color = theme.textSubtle, fontSize = 12.sp)
                    }
                    HorizontalDivider(color = theme.hairline)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.bgSubtle)
                            .border(0.75.dp, theme.hairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (newPlName.isEmpty()) {
                            Text(strings.playlistNameHint, color = theme.textSubtle, fontSize = 14.sp)
                        }
                        BasicTextField(
                            value = newPlName,
                            onValueChange = { newPlName = it },
                            singleLine = true,
                            textStyle = TextStyle(color = theme.text, fontSize = 14.sp),
                            cursorBrush = SolidColor(theme.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(theme.accent)
                            .clickable(enabled = newPlName.isNotBlank()) { onCreatePlaylistWithSong(newPlName) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(strings.create, color = theme.accentFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun SortPickerOverlay(
    theme: StudioThemeSpec,
    strings: AppStrings,
    currentOrder: SortOrder,
    ascending: Boolean,
    onSelect: (SortOrder) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(theme.bg)
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(strings.sortBy, color = theme.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = theme.hairline)
            val options = listOf(
                SortOrder.TITLE to strings.sortTitle,
                SortOrder.ARTIST to strings.sortArtist,
                SortOrder.ALBUM to strings.sortAlbum,
                SortOrder.DATE_ADDED to strings.sortDateAdded,
                SortOrder.DURATION to strings.sortDuration
            )
            options.forEach { (order, label) ->
                val selected = order == currentOrder
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(order) }
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selected) "$label (${if (ascending) "↑" else "↓"})" else label,
                        color = if (selected) theme.text else theme.textMuted,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = theme.text, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = theme.hairline)
            }
        }
    }
}

@Composable
fun NewPlaylistOverlay(
    theme: StudioThemeSpec,
    strings: AppStrings,
    onCreate: (String) -> Unit,
    onClose: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(theme.bg)
                .border(0.75.dp, theme.hairline, RoundedCornerShape(18.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(strings.newPlaylist, color = theme.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.bgSubtle)
                    .border(0.75.dp, theme.hairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (name.isEmpty()) {
                    Text(strings.playlistNameHint, color = theme.textSubtle, fontSize = 14.sp)
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = TextStyle(color = theme.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(theme.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = strings.cancel,
                    color = theme.textMuted,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(onClick = onClose)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(theme.accent)
                        .clickable(enabled = name.isNotBlank()) { onCreate(name) }
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(strings.create, color = theme.accentFg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    theme: StudioThemeSpec,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = theme.text, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = theme.text, fontSize = 15.sp)
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    theme: StudioThemeSpec,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = theme.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = theme.textMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = theme.accentFg,
                checkedTrackColor = theme.accent,
                uncheckedThumbColor = theme.textMuted,
                uncheckedTrackColor = theme.bgSubtle,
                uncheckedBorderColor = theme.hairline
            )
        )
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    theme: StudioThemeSpec,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) theme.accent else theme.bgSubtle)
            .border(0.75.dp, if (selected) theme.accent else theme.hairline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) theme.accentFg else theme.textMuted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun ThemeSwatchChip(
    spec: StudioThemeSpec,
    selected: Boolean,
    currentTheme: StudioThemeSpec,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(spec.swatchColors))
                .border(
                    width = if (selected) 2.2.dp else 0.75.dp,
                    color = if (selected) currentTheme.accent else currentTheme.hairline,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (spec.isDark) Color.White else Color.Black,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = spec.name,
            color = if (selected) currentTheme.text else currentTheme.textMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
