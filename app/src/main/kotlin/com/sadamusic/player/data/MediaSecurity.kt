package com.sadamusic.player.data

import java.net.URI
import java.util.Locale

/**
 * Offline security & input sanitization utilities for Sada.
 * Strictly enforces local content:// URIs, strips BiDi/control spoofing characters,
 * and bounds all user/metadata strings.
 */
object MediaSecurity {
    private val CONTROL_AND_BIDI_REGEX = Regex("[\\u0000-\\u001F\\u007F\\u202A-\\u202E\\u2066-\\u2069]")

    /**
     * Validates that an audio URI is strictly local content-provider scoped.
     * Blocks http/https/ftp/file/javascript schemes to guarantee zero network or path-traversal egress.
     */
    fun isSafeLocalAudioUri(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        val trimmed = uriString.trim()
        if (trimmed.length > 2048) return false
        if (trimmed.contains("..")) return false
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "content") return false
        return !parsed.authority.isNullOrBlank()
    }

    /**
     * Strips invisible control characters and Unicode BiDi override markers from untrusted ID3/Vorbis tags.
     */
    fun sanitizeText(raw: String?, maxLength: Int = 180, fallback: String = ""): String {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = CONTROL_AND_BIDI_REGEX.replace(raw, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxLength)
        return cleaned.ifBlank { fallback }
    }

    fun sanitizePlaylistName(raw: String?): String =
        sanitizeText(raw, maxLength = 60, fallback = "")

    fun normalizeFolderName(relativePath: String?): Pair<String, String> {
        val clean = sanitizeText(relativePath, maxLength = 260, fallback = "Music/")
            .replace('\\', '/')
            .trim('/')
        if (clean.isBlank()) return "Music" to "Music"
        val leaf = clean.substringAfterLast('/', clean).ifBlank { "Music" }
        return clean to leaf
    }

    fun formatDuration(durationMs: Long): String {
        val safeSec = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
        val hours = safeSec / 3600
        val minutes = (safeSec % 3600) / 60
        val seconds = safeSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatAudioBadge(mimeType: String, bitrateKbps: Int): String {
        val codec = when {
            mimeType.contains("flac", ignoreCase = true) -> "FLAC"
            mimeType.contains("opus", ignoreCase = true) -> "OPUS"
            mimeType.contains("ogg", ignoreCase = true) || mimeType.contains("vorbis", ignoreCase = true) -> "OGG"
            mimeType.contains("wav", ignoreCase = true) || mimeType.contains("x-wav", ignoreCase = true) -> "WAV"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "AAC"
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "MP3"
            mimeType.contains("alac", ignoreCase = true) -> "ALAC"
            else -> ""
        }
        return when {
            codec.isNotBlank() && bitrateKbps > 0 -> "$codec · ${bitrateKbps}k"
            codec.isNotBlank() -> codec
            bitrateKbps > 0 -> "${bitrateKbps}k"
            else -> ""
        }
    }
}
