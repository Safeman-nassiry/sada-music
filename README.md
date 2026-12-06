<div align="center">

# Sada (صدى)

### Pure, calm, 100% offline Android music player.

Inspired by the reliability and simplicity of **Auxio** — crafted with a calm minimalist Studio UI, dynamic album-art living themes, and zero network permissions.

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-111111?style=flat-square)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%2B%20Media3-374151?style=flat-square)](#)
[![Privacy](https://img.shields.io/badge/Internet%20Permissions-0-16A34A?style=flat-square)](#privacy--security)
[![License: MIT](https://img.shields.io/badge/License-MIT-6B7280?style=flat-square)](LICENSE)

</div>

---

## Highlights

- **Dynamic Album-Art Themes** — Extracts a harmonious 3-color palette directly from the playing track's album cover (< 2ms on-device, zero external libraries) to drive silky 650ms color crossfades in **Auto / Dark / Light** tones, with **30 FPS Living Aurora** or **Static Minimal** motion.
- **11 Built-in Studio Fallback Themes** — When a track has no cover art (or dynamic theming is toggled off), gracefully falls back to *Daylight Mist*, *Electric Blue*, *Crimson Velvet*, *Ultraviolet Haze*, *Midnight Ocean*, *Emerald Aurora*, *Sunset Amber*, *Velvet Rose*, *Pure White*, *Warm Paper*, or *Pure Black*.
- **Auxio-Grade Offline Library & Playback**
  - Fast single-pass `MediaStore` indexer for **Songs, Albums, Artists, Folders, Favorites, Custom Playlists, and Recently Played**.
  - Gapless **AndroidX Media3 (ExoPlayer + MediaSession)** background service with lockscreen & notification artwork, Bluetooth/headset auto-pause (`handleAudioBecomingNoisy`), playback speed (`0.75×` – `2.0×`), queue management (*Play Next*, *Add to Queue*, reorder/remove), and a gentle fade-out **Sleep Timer** (minutes or *End of Track*).
  - Persistent playback state restored automatically across launches.
- **Ultra-Lightweight Architecture** — Zero third-party image or networking SDKs. Built-in bounded `LruCache` artwork loader (supports MediaStore thumbnails + embedded FLAC/MP3/M4A artwork) and R8 resource shrinking.
- **2 Home Screen Widgets** — Minimalist **Capsule (4×1)** and **Studio Card (4×2)** with 7 selectable widget themes.
- **Full Arabic & English (RTL / LTR)** — Automatic system language detection plus instant in-app switcher.

---

## Privacy & Security

- **Zero Internet Permissions**: `INTERNET` and `ACCESS_NETWORK_STATE` are not declared anywhere in `AndroidManifest.xml`.
- **Zero Cloud Backup**: `android:allowBackup="false"` with explicit deny-all backup/extraction rules.
- **Scoped Storage Only**: Uses `READ_MEDIA_AUDIO` (Android 13+) / `READ_EXTERNAL_STORAGE` (Android 8–12).
- **Hardened Metadata & URI Handling**: Strict `content://` allowlist blocks path traversal and non-local schemes; Unicode BiDi/control characters are stripped from untrusted audio tags.

---

## Build from Source

Requires **JDK 21** and **Android SDK (API 36)**.

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified release APK
./gradlew assembleRelease
```

---

## License

Released under the [MIT License](LICENSE).
