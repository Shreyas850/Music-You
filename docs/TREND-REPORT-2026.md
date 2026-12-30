# Open-source music apps on GitHub — trend report & Music You gap analysis

_Research snapshot: December 2026. Star counts are approximate and move daily._

## 1. What "number one" means

A repository cannot realistically take the #1 trending slot on GitHub overall: the weekly
all-languages trending page is dominated by AI-agent and developer-tooling repositories. The
reachable, and more useful, target is **#1 among open-source music apps** — the leaderboard that
appears on `github.com/topics/music`, `github.com/topics/android-music-player` and the monthly
Kotlin trending page.

Three signals define that leaderboard:

1. **Stars on the `music` / `android-music-player` topics.** The current leaders are Spotube
   (~52k), Pears/pear-desktop (~34k), YesPlayMusic (~34k), Navidrome (~26k), Nuclear (~19k),
   AlgerMusicPlayer (~18.5k), Koel (~17k), InnerTune-class clients (~16.6k) and SimpMusic (~15k).
2. **Monthly velocity on Kotlin trending.** Music clients are consistently the #2 hottest Kotlin
   category: BitChord has been adding ~2k stars per month, an unnamed YT Music client added ~900,
   YumaPlayer ~540. The category is *growing*, not saturated.
3. **Momentum recognition.** Projects such as PixelMusic reached #1 on Trendshift and the Play Store
   charts through shipping the "pro player" feature set, not through a single flagship feature.

## 2. What the winners ship

Features that appear again and again across the top-ranked open-source music players:

| Area | Table stakes in 2026 | Who has it |
|---|---|---|
| Audio DSP | 10-band or parametric EQ, bass boost, presets, pre-amp, ReplayGain / loudness normalisation | PixelMusic, YumaPlayer, BitChord, appy-music, RetroMusicPlayer, Musify |
| Transitions | Gapless playback and a 0–15 s crossfade, optional "automix" | PixelMusic, YumaPlayer, BlackHole |
| Lyrics | 3+ providers (LRCLIB, KuGou, SimpMusic, Unison, YouLyPlus), ms offset, translation, word-sync | SimpMusic, PixelMusic, Gramophone |
| Discovery | Radio / autoplay, mood & genre mixes, AI playlist generation (2026 trend) | SimpMusic, appy-music |
| Import / export | Spotify, Apple Music and YouTube playlist import; M3U / JSON export | Spotube, InnerTune forks |
| Integrations | Last.fm / ListenBrainz scrobbling, Discord RPC, SponsorBlock, Android Auto / TV / Wear, Chromecast | several |
| Library | Local files, Hi-Res / lossless support, folder browsing, tag editing, USB-DAC output | RetroMusicPlayer, YumaPlayer, PixelMusic |
| Look & feel | Material You + artwork-derived dynamic colour, animated / "live" player backdrop, multiple themes | PixelMusic, YumaPlayer, Spotube |
| Packaging | CI, issue templates, contributing guide, fastlane metadata, screenshots, translations | the leaders all have this |

## 3. Where Music You stood before 1.2.0

Music You already had a strong core: ad-free YTM streaming, per-song offline cache, a 5-tab Material
You UI, persistent queue, sleep timer, radio refill, YT playlist import and KuGou synced lyrics.

Against the table above it was missing, in order of impact:

1. **Any built-in audio processing** — no EQ, no bass boost, no presets. Only an intent to the
   system equalizer, which most users do not have installed.
2. **Playback tuning** — no crossfade, no playback-speed control.
3. **Lyrics breadth** — only two providers, no offset and no way to switch provider.
4. **Import beyond YouTube** — Spotify import (the most requested migration path) was absent.
5. **Scrobbling** — no Last.fm / ListenBrainz.
6. **Visual identity** — Material You only; no artwork-driven palette.
7. **Sleep timer** — no "stop after this track".
8. **Packaging** — README was a plain list, there was no CI, no issue templates, no contributing
   guide, the version in the build file lagged the published release, and 70 strings were
   untranslated.

## 4. What 1.2.0 changed

| Gap | Shipped in 1.2.0 |
|---|---|
| No EQ | `audio/AudioEffectsProcessor` — a real-time 10-band peaking biquad EQ with a 120 Hz low-shelf bass boost and pre-amp, running inside ExoPlayer's audio pipeline, driven by `AudioEffectsStore` and a Compose equalizer sheet with 16 presets, plus a live chip on the player and a readout in Stats for nerds |
| No speed control | `PlaybackParameters(speed, pitch)` with a speed/pitch dialog, live chip and per-session persistence |
| No crossfade | `PlayerService` crossfade state machine: PCM fade-out inside the processor → `seekToNext()` at the midpoint → fade-in, with a prefetch job that resolves and cache-warms the next track's URL ahead of time |
| Lyrics breadth | New `:lrclib` module; lyrics chain LRCLIB → KuGou → YouTube Music with a provider switcher and a per-song ±100 ms offset persisted per media id |
| Import | New `:spotifyimport` module (public embed page parsing + `Artist - Title` parser) and an Import screen reachable from Library, with duration-aware matching over YT Music search |
| Scrobbling | New `:scrobbler` module (ListenBrainz token flow, Last.fm session flow) wired into `PlayerService.onPlaybackStatsReady` with a 30 s / half-track rule |
| Visual identity | `ui/styling/AlbumArtTheme` — Palette extraction from the current artwork feeds a full Material 3 scheme, with a breathing glow backdrop on the player |
| Sleep timer | "Stop after this track" button in the sleep timer dialog |
| Packaging | Badged README with feature matrix, roadmap and build docs; CI workflow; issue/PR templates; `CONTRIBUTING.md`; all new strings translated to de/es/fr/it/ru/tr; version 1.2.0 (versionCode 17) |

## 5. What would move the needle next

1. **Word-sync lyrics + translation** — LRCLIB exposes `hasWordSync`; adding karaoke-style highlight
   plus translation/romanisation is the clearest differentiator left.
2. **Local-file library** — the biggest single gap versus RetroMusicPlayer / YumaPlayer; a MediaStore
   or SAF scan plus the existing Room schema would unlock Hi-Res and USB-DAC users.
3. **True overlapping crossfade** — a second ExoPlayer instance aligned to the main one for real
   overlap rather than fade-out/fade-in.
4. **Platform surfaces** — Chromecast, Wear OS, Android TV/Automotive builds (the manifest already
   advertises automotive support).
5. **Discord RPC / re-export** — reconnect with the social and export expectations of the category.
6. **Fastlane metadata and F-Droid submission** — the distribution channels the leaders use.

## 6. Sources

- GitHub topic pages: `github.com/topics/music`, `github.com/topics/android-music-player` (Dec 2026)
- GitHub Kotlin monthly trending: `github.com/trending?l=kotlin&since=monthly` (Dec 2026)
- LRCLIB API docs: `https://lrclib.net/docs`
- Media3 1.10.1 sources: `AudioProcessor`, `BaseAudioProcessor`, `DefaultAudioSink`, `CacheDataSource`
- Competitor repositories and Play Store listings: PixelMusic, YumaPlayer, BitChord, appy-music,
  SimpMusic, Spotube, RetroMusicPlayer, Musify, Harmonoid, InnerTune
