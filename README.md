<div align="center">

# Music You

**A Material You Android client for YouTube Music — streaming, synced lyrics, offline cache and a built-in DSP engine.**

[![Stars](https://img.shields.io/github/stars/Shreyas850/Music-You?style=for-the-badge&logo=github&color=facc15)](https://github.com/Shreyas850/Music-You/stargazers)
[![Forks](https://img.shields.io/github/forks/Shreyas850/Music-You?style=for-the-badge&logo=github&color=60a5fa)](https://github.com/Shreyas850/Music-You/forks)
[![Release](https://img.shields.io/github/v/release/Shreyas850/Music-You?style=for-the-badge&logo=android&color=22c55e)](https://github.com/Shreyas850/Music-You/releases/latest)
[![License](https://img.shields.io/badge/License-GPLv3-f472b6?style=for-the-badge&logo=gnu)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7f52ff?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)

[**Download the latest release**](https://github.com/Shreyas850/Music-You/releases/latest) · [Report a bug](../../issues/new?template=bug_report.yml) · [Request a feature](../../issues/new?template=feature_request.yml) · [Contribute](CONTRIBUTING.md)

</div>

![Repository preview](./screenshots/repository_preview.jpg)

---

## ✨ Why Music You

Music You streams from YouTube Music without ads or trackers, stores a per-song offline cache, and
now ships the audio tooling that used to be missing from the ViMusic family. Everything is local,
everything is open source, and no account is required.

| | Feature | What it does |
|---|---|---|
| 🎚️ | **Built-in 10-band equalizer** | Parametric biquad engine running inside ExoPlayer's audio pipeline, 16 presets, ±12 dB per band, bass-boost shelf and pre-amp. The system equalizer is still one tap away. |
| 🎛️ | **Playback speed & pitch** | 0.5×–2.5× speed and 0.75×–1.50× pitch via ExoPlayer's Sonic processor, with a live indicator on the player. |
| 🌗 | **Crossfade & gapless** | Configurable 2–12 s fade-out → advance → fade-in with pre-resolved, pre-buffered next track so the handover is instant. |
| 🎤 | **Multi-provider synced lyrics** | LRCLIB + KuGou + YouTube Music with automatic fallback, a per-song ±ms offset, provider switcher and lyric editing. |
| 🎨 | **Artwork-driven Material You** | The palette of the playing cover tints the whole app, plus a breathing glow backdrop on the player. |
| 📥 | **Playlist import** | Import a public Spotify playlist by link or paste any `Artist - Title` list; every track is matched against YouTube Music (duration-aware). |
| 📻 | **Scrobbling** | ListenBrainz and Last.fm scrobbling, submitted when a track finishes. |
| ⏱️ | **Sleep timer** | Fixed timers **and** “stop after this track”. |
| 💾 | **Offline cache** | Full-track caching into a configurable disk cache — no login, no DRM. |
| 🔍 | **Search & discovery** | Songs, albums, artists, videos, playlists, quick picks (trending / last played / random) and YouTube radio. |
| 📚 | **Library** | Bookmarks for songs, artists, albums and playlists; local playlists with reorder, swipe actions and undo. |
| 🔉 | **Loudness normalisation** | Track loudness read from YouTube Music metadata, applied with `LoudnessEnhancer`. |
| 🚗 | **Android Auto & media session** | Full media session integration, notification actions, invincible foreground service. |
| 🌍 | **7 languages** | English, German, Spanish, French, Italian, Russian, Turkish. |

<details>
<summary><b>Everything else</b></summary>

- YTM streaming via the InnerTube `VISION_OS` client with a Piped fallback
- Room database (v23) with manual migrations for library, queue, lyrics, formats and history
- Persistent queue that resumes exactly where playback stopped
- Album / artist / playlist screens with “Fans might also like” radio
- Track loop and queue loop
- Editable quick picks source
- Skip-silence, invincible service, cache size controls, thumbnail-in-lockscreen toggle
- Statistics for nerds: codec, itag, bitrate, size, cached %, loudness and live DSP state

</details>

## 🖼️ Screenshots

<div align="center">
    <img src="./screenshots/screenshot_player.png" alt="Player" width="30%">
    <img src="./screenshots/screenshot_home.png" alt="Home" width="30%">
    <img src="./screenshots/screenshot_artist.png" alt="Artist" width="30%">
    <img src="./screenshots/screenshot_songs.png" alt="Songs" width="30%">
    <img src="./screenshots/screenshot_artists.png" alt="Artists" width="30%">
    <img src="./screenshots/screenshot_albums.png" alt="Albums" width="30%">
</div>

## 📲 Installation

[<img src="https://github.com/machiav3lli/oandbackupx/blob/034b226cea5c1b30eb4f6a6f313e4dadcbb0ece4/badge_github.png" alt="Get it on GitHub" height="80">](https://github.com/Shreyas850/music-you/releases/latest)

Requires Android 6.0 (API 23) or newer. Pick the APK matching your device ABI (`arm64-v8a` for almost
all modern phones) or the universal build.

## 🆕 What's new in 1.2.4

- **Stability** — fixed crash on missing playlist/thumbnail and a non-terminating pagination
  loop when a continuation request fails; playlist sync no longer blocks the UI
- **Correctness** — pagination now appends (Search, Album, Artist, Playlist lists), search history
  no longer duplicates entries
- **Lyrics** — LRCLIB results are ranked by duration tolerance, so the right match wins
- **About** — diagnostics report is built off the main thread; fork update check compares
  versions properly (new `:github` `Version` helper)
- **Strings** — all 6 locales back in sync with the base strings
- **Build** — no more `bin/` output committed in the repository

<details>
<summary>1.2.0 feature summary</summary>

- **Audio engine** — 10-band graphic equalizer with 16 presets, bass boost, pre-amp, sheet UI and
  live chips on the player
- **Playback** — crossfade (2–12 s), playback speed and pitch, next-track prefetch with background
  cache warming
- **Lyrics** — LRCLIB provider (new `:lrclib` module) chained with KuGou and YouTube Music, per-song
  offset, provider switching
- **Discovery & import** — Spotify playlist import and text-list import (new `:spotifyimport` module)
- **Identity** — artwork-driven Material You palette and player glow backdrop
- **Scrobbling** — ListenBrainz + Last.fm (new `:scrobbler` module)
- **Sleep timer** — “stop after this track”
- **Packaging** — CI workflow, issue templates, contributing guide, refreshed README
- **Localisation** — all 71 new strings translated into de, es, fr, it, ru and tr

</details>

## 🗺️ Roadmap

| Priority | Item |
|---|---|
| Next | Word-by-word synced lyrics (LRCLIB word-sync data) and translations / romanisation |
| Next | Local-file library (MP3/FLAC/Opus) with tag editing and folder browsing |
| Planned | Chromecast, Wear OS and Android TV / Automotive builds |
| Planned | SponsorBlock, Last.fm “now playing” updates |
| Exploring | True overlapping crossfade (dual-player) and USB-DAC bit-perfect output |
| Exploring | AI-assisted playlist generation |

See [docs/TREND-REPORT-2026.md](docs/TREND-REPORT-2026.md) for the competitive analysis behind this
roadmap.

## 🧱 Building

Requirements: JDK 17+, Android SDK Platform 37, Android SDK Build-Tools.

```bash
git clone https://github.com/Shreyas850/Music-You.git
cd Music-You
./gradlew assembleDebug          # debug APK → app/build/outputs/apk/debug
./gradlew assembleRelease        # signed release APK (configure signing first)
./gradlew bundleRelease          # Play Store AAB
```

Optional: create `local.properties` with `sdk.dir=/path/to/Android/Sdk`.

The repository is a multi-module Gradle build:

| Module | Purpose |
|---|---|
| `:app` | Compose UI, database, services, screens |
| `:innertube` | YouTube Music InnerTube client (search, next, player, lyrics, related) |
| `:kugou` | KuGou synced-lyrics provider |
| `:lrclib` | LRCLIB lyrics provider (new) |
| `:spotifyimport` | Spotify embed playlist reader and track-list parser (new) |
| `:scrobbler` | ListenBrainz and Last.fm clients (new) |
| `:github` | Release feed for the About screen |
| `:ktor-client-brotli` | Brotli content-encoding plugin for Ktor |

## 🤝 Contributing

Contributions are welcome! Read [CONTRIBUTING.md](CONTRIBUTING.md) first — it explains the module
layout, the code style, how migrations are handled, and how to run the checks CI runs.

- 🐛 [Bug report](../../issues/new?template=bug_report.yml)
- 💡 [Feature request](../../issues/new?template=feature_request.yml)
- 🌍 [Translation](../../issues/new?template=translation.yml)

## 🌟 Inspiration

- [ViMusic](https://github.com/vfsfitvnm/ViMusic)
- [RiMusic](https://github.com/fast4x/RiMusic)
- [ViTune](https://github.com/25huizengek1/ViTune)
- [InnerTune](https://github.com/z-huang/InnerTune)
- [SimpMusic](https://github.com/maxrave-dev/SimpMusic)
- [Harmonoid](https://github.com/harmonoid/harmonoid)
- [Metrolist](https://github.com/mostafaalagamy/Metrolist)

## 📄 License

Music You is licensed under the [GNU General Public License v3.0](LICENSE).
