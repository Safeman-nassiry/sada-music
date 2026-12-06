<div align="center">

<img src="docs/sada-hero-banner.jpg" alt="Sada — Pure offline Android music player with 3D audio-reactive particle sculpture" width="100%" />

<br />
<br />

# Sada

### Pure, calm, 100% offline Android music player.

Inspired by the reliability of **Auxio** — crafted with a minimalist studio interface, a real-time **3D audio-reactive particle simulation**, dynamic album-art themes, and **zero network permissions**.

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-111111?style=flat-square)](https://developer.android.com)
[![Stack](https://img.shields.io/badge/Kotlin-Compose%20%2B%20Media3%20%2B%20GLES2-2563EB?style=flat-square)](#architecture)
[![Privacy](https://img.shields.io/badge/Network%20Permissions-0-16A34A?style=flat-square)](#privacy--security)
[![APK](https://img.shields.io/badge/Release%20APK-~2.6%20MB-374151?style=flat-square)](#build-from-source)
[![License: MIT](https://img.shields.io/badge/License-MIT-6B7280?style=flat-square)](LICENSE)

</div>

---

## Real-Time 3D Audio-Reactive Particle Engine

Sada replaces static placeholders with a live, frameless **6,800-particle 3D organic manifold** rendered directly over the player backdrop using **OpenGL ES 2.0 on a transparent `TextureView`** — zero borders, zero cards, zero artificial neon glow.

| Audio Signal | Real-Time Extraction | Visual Response |
| :--- | :--- | :--- |
| **Silence / Pause** | RMS below noise floor (`< 0.011`) | Smoothly settles and freezes in its exact current organic pose (`0` motion, GPU thread sleeps) |
| **Loudness (RMS)** | Live decoded PCM envelope | Continuously scales flow velocity, rotation drift, and sculptural breathing |
| **Bass (`20–250 Hz`)** | 512-pt Hann-windowed FFT | Drives deep radial lobe expansion and slow core-axis torsion |
| **Mid (`250–2500 Hz`)** | 512-pt Hann-windowed FFT | Morphs organic fold curvature, ribbon torsion, and harmonic wave coupling |
| **High (`2.5–14 kHz`)** | 512-pt Hann-windowed FFT | Adds crisp fine edge ripples and delicate outer-mist shimmer |

- **Real Audio, Zero Microphone Permission**: Decoded PCM frames are tapped directly inside ExoPlayer's `DefaultAudioSink` via a zero-allocation pass-through `BaseAudioProcessor` (`AudioSpectrumProcessor`). No `RECORD_AUDIO` permission and no fake timer animations.
- **Locked 30 FPS & Battery-Smart**: Paced strictly to 30 FPS (`33.3ms`) on a dedicated GL thread that suspends automatically when paused, off the Player tab, behind overlays, or in the background.
- **Theme-Matched Particles**: Particle colors adapt smoothly to both dark and light themes — including dynamic palettes extracted from your album artwork.

---

## Highlights

- **Dynamic Album-Art Themes** — Zero-dependency on-device color quantization (`< 2ms`) extracts a harmonious 3-color palette from the current track's cover art with smooth 650ms crossfades in **Auto / Dark / Light** tones.
- **11 Built-in Studio Themes** — Graceful fallback whenever a track has no artwork (*Daylight Mist*, *Electric Blue*, *Crimson Velvet*, *Ultraviolet Haze*, *Midnight Ocean*, *Emerald Aurora*, *Sunset Amber*, *Velvet Rose*, *Pure White*, *Warm Paper*, *Pure Black*).
- **Complete Local Music Library** — Fast single-pass `MediaStore` indexing for **Songs, Albums, Artists, Folders, Favorites, Custom Playlists, and Recents**, plus instant offline search and multi-mode sorting.
- **Gapless Media3 Playback** — Background `MediaSessionService` with lockscreen & notification album art, Bluetooth/headset disconnect auto-pause, playback speed (`0.75×` – `2.0×`), queue management (*Play Next*, *Add to Queue*, reorder/remove), persistent state restoration, and a fade-out **Sleep Timer** (minutes or *End of Track*).
- **2 Minimalist Home Screen Widgets** — **Capsule (4×1)** and **Studio Card (4×2)** with 7 selectable themes.
- **Global Languages** — English (default), Español, Français, Deutsch, Português, العربية (full RTL), Русский, 中文, 日本語, हिन्दी, and Türkçe.

---

## Privacy & Security

- **Zero Network Access**: Neither `INTERNET` nor `ACCESS_NETWORK_STATE` is declared in `AndroidManifest.xml`.
- **Zero Microphone Access**: Real-time audio reactivity operates directly on ExoPlayer's internal PCM audio pipeline (`RECORD_AUDIO` is never requested).
- **Zero Cloud Backup**: `android:allowBackup="false"` with explicit deny-all backup and extraction rules.
- **Scoped Storage & Hardened Metadata**: Strict `content://` URI allowlist blocks non-local schemes and path traversal; untrusted audio tags are stripped of control and BiDi spoofing characters.

---

## Architecture

```text
app/src/main/kotlin/com/sadamusic/player/
├── audio/
│   ├── AudioSpectrumAnalyzer.kt     # Zero-alloc 512-pt Radix-2 FFT + Bass/Mid/High/RMS/Flux
│   ├── AudioSpectrumProcessor.kt    # Pass-through Media3 BaseAudioProcessor (no RECORD_AUDIO)
│   ├── SadaPlaybackService.kt       # Offline MediaSessionService + ExoPlayer + DefaultAudioSink
│   └── SadaPlaybackController.kt    # Queue, shuffle/repeat, speed, fade-out sleep timer
├── data/
│   ├── MusicLibraryRepository.kt    # Single-pass MediaStore scanner (Songs/Albums/Artists/Folders)
│   ├── ArtworkLoader.kt             # Zero-dependency bounded LruCache (MediaStore + embedded tags)
│   ├── MediaSecurity.kt             # Strict local URI allowlist & tag sanitization
│   └── LocalStore.kt                # Private local JSON persistence
├── ui/
│   ├── components/
│   │   ├── AudioParticleSculpture.kt # Transparent EGL14/GLES2 6,800-particle 3D shader engine
│   │   └── LivingBackdrop.kt         # Lifecycle-aware 30 FPS ambient gradient canvas
│   ├── theme/
│   │   ├── AlbumColorExtractor.kt    # On-device 32x32 hue-bucket cover palette extractor
│   │   └── StudioThemes.kt           # 11 built-in Living & Minimal Studio themes
│   ├── SadaApp.kt                    # Minimalist 4-tab Compose UI
│   └── OverlaysAndSheets.kt          # Drill-down Settings hub, Queue, Actions & Sort sheets
└── widget/
    └── SadaWidgets.kt               # 4×1 Capsule & 4×2 Studio Card AppWidgets
```

---

## Build from Source

Requires **JDK 21** and **Android SDK (API 36)**.

```bash
# Run unit & audio-reactivity DSP tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified R8 release APK
./gradlew assembleRelease
```

---

## License

Released under the [MIT License](LICENSE).
