# Tier 1 implementation plan (roadmap items 3–10)

**Baseline:** branch `arena/74c5f0d5-music-you` at `461307f` (= `main` `245b89d`, v1.2.4 shipped).
**Target release:** v1.3.0 (versionCode 22) — one PR, one tag, one release once all items land.
**Method per item:** pure-Kotlin logic pulled out of Android classes + JUnit tests (same pattern as
`ScrobbleRule.kt` / `DiagnosticsFormat.kt`), then UI wiring; run `build.yml` (assemble + unit tests +
lintDebug) via `workflow_dispatch`; commit per item so a regression can be bisected.

Each item below states: what is already there (so we don't rebuild it), what is missing, exact
files touched, the pure logic to test, and the acceptance check.

---

## 3. Word-sync lyrics + translation / romanisation (largest item — do first)

### What exists
- `kugou/KuGou.Lyrics.sentences: List<Pair<Long, String>>` — line-level timestamps from LRC text.
- `app/utils/SynchronizedLyrics.kt` — index calculation over `List<Pair<Long, String>>`, polled every
  50 ms from `Lyrics.kt`.
- `app/ui/screens/player/Lyrics.kt` (573 lines) — synced/unsynced rendering, per-song offset
  (`lyricsOffsetKey:<mediaId>`), provider menu, edit dialog, full-screen toggle.
- `lrclib/Lrclib.kt` — `/api/get` + `/api/search`, returns `synced` / `plain` / `instrumental`.
- `models/Lyrics.kt` (Room entity: `songId`, `fixed`, `synced`), DB version 23, schemas exported.

### What is missing (verified against https://lrclib.net/docs, Dec 2026)
- LRCLIB v1 records now include `hasWordSync` (bool) and `lyricsfile` (YAML), where
  `lines[].words[] = { text, start_ms, end_ms }` holds word-level timings. Not parsed anywhere yet.
- `SynchronizedLyrics` only knows line granularity; `Lyrics.kt` renders whole lines.
- No translation / romanisation layer at all.

### Design
1. **`lrclib` module**
   - Extend `Record` with `hasWordSync: Boolean = false`, `lyricsfile: String? = null`.
   - New `Lrclib.Lyrics` fields: `wordSynced: Boolean`, `wordLines: List<WordLine>` where
     `WordLine(startMs: Long, endMs: Long?, text: String, words: List<Word>)`,
     `Word(text: String, startMs: Long, endMs: Long?)`.
   - New `Lyricsfile.parse(yaml: String): List<WordLine>?` — a small indentation-aware scanner (no
     YAML dependency; the subset is fixed: `lines:` → `- text:` / `start_ms:` / `end_ms:` /
     `words:` → `- text:` / `start_ms:` / `end_ms:`), handles quoted and unquoted scalars, block
     scalars not needed. Returns `null` on malformed input rather than throwing.
   - Keep `syncedLyrics` line timestamps as the fallback when `lyricsfile` is absent.
2. **`app/utils/SynchronizedLyrics.kt`**
   - Add `WordSynchronizedLyrics(lines: List<WordLine>, positionProvider: () -> Long)` exposing
     `lineIndex` and, inside the current line, `wordProgress: Float` (0..1) or
     `(currentWordIndex, fraction)`. Keep the existing class for LRC-only input.
3. **`app/ui/screens/player/Lyrics.kt`**
   - When `wordLines` is non-empty, render each line as an `AnnotatedString`: already-sung words in
     the accent colour, current word highlighted, upcoming words in the dim colour; drive it from a
     50 ms tick reusing the existing `LaunchedEffect`.
   - Fallback path must remain byte-identical for tracks without word timings.
4. **Translation / romanisation**
   - New `app/utils/LyricsTranslation.kt`: batched calls to the public Google
     `translate_a/single` endpoint (no key), one request per chunk of ≤ 20 lines, `tl` per target
     language, `sl=auto`; results cached in a new Room column (see below) so a song is translated
     once. Pure part to unit test: request batching, response parsing (`[[["translated","source",
     ...]]]` nested arrays), line alignment and failure fallback (leave untranslated, no crash).
   - Per-song preference: a "translate to…" entry in the existing lyrics menu (next to the
     offset/provider entries), with language picked from the app locale + the common list
     (en/es/de/fr/it/ru/tr/hi/ja/ko/zh/pt). Romanisation uses the same endpoint with
     `tl=en` + `dt=rm`.
5. **Persistence**
   - Room `Lyrics` gains `translated: String?` and `translationLanguage: String?` → DB version 24
     with an `AutoMigration(from = 23, to = 24)` (columns nullable, no data migration needed).
     `schemas/` gets the v24 JSON on the next build.
   - Do **not** store word timings in Room (they are re-derivable from `lyricsfile` text which we
     can keep in the existing `synced` column as the raw lyricsfile when `hasWordSync`).

### Pure logic + tests
- `lrclib`: `LyricsfileParserTest` — full example from https://lrclib.net/lyricsfile (still-alive,
  word-synced), line-synced only, instrumental, quoted scalars, CRLF, malformed → `null`.
- `lrclib`: ranking test extended — a word-synced record must be preferred over a line-synced one
  for the same duration.
- `app`: `WordSynchronizedLyricsTest` — index/progress at boundaries (before first word, mid-word,
  exact start, past end, gap between words).
- `app`: `LyricsTranslationTest` — batching of 45 lines → 3 requests, response parse, mismatch in
  returned line count, network failure → empty result.

### Acceptance
- Karaoke-style highlight on a track with `hasWordSync = true`; line-level behaviour unchanged on a
  track with only `syncedLyrics`; translation shown under each line and cached after one fetch;
  all new logic unit tested; `build.yml` green.

---

## 4. Local-file library (MediaStore + SAF)

### What exists
- Room `Song` (id, title, artistsText, durationText, thumbnailUrl, likedAt, totalPlayTimeMs) and
  `Format` (per-song itag/mime/bitrate/contentLength/loudnessDb).
- `Song.asMediaItem` sets `uri = id` (the YouTube video id) and `mediaId = id`.
- `PlayerService.createDataSourceFactory()` resolves a network URL for any `dataSpec.key`.
- "Offline" built-in playlist = songs fully present in the ExoPlayer cache.

### What is missing
- Any notion of a song whose bytes live on the device. `dataSpec.key` is always treated as a
  YouTube id.

### Design
1. **Index** — new `LocalMedia` table (id = `content://media/external/audio/media/<id>` or SAF URI,
   title, artist, album, durationMs, mimeType, size, uri). MediaStore scan + SAF (`ACTION_OPEN_DOCUMENT_TREE`)
   for files MediaStore does not index. Extension filter: mp3, flac, opus, ogg, m4a, wav, aac.
   Persisted `READ_MEDIA_AUDIO` (API 33+) / `READ_EXTERNAL_STORAGE` (≤ 32) permission request, and
   the SAF tree grant is persisted with `takePersistableUriPermission`.
2. **Playback** — `asMediaItem` for a local song keeps `mediaId = "local:<id>"`. In
   `createDataSourceFactory` short-circuit when the key starts with `local:` → `dataSpec` keeps the
   content URI (no innertube resolve). Lyrics lookup, loudness and scrobble paths must skip
   `local:` ids (guard where `Innertube.player` / `database.lyrics` are called).
3. **UI** — a "Local files" entry in the library section, a list screen mirroring
   `LocalPlaylistSongs.kt`, play/shuffle-all, add-to-queue, and a per-song "delete from device"
   action (writes through `MediaStore.createDeleteRequest`).
4. **Tag reading** — use `MediaMetadataRetriever` for title/artist/album/duration/artwork on first
   index; no new dependency.

### Pure logic + tests
- `LocalMediaFilterTest` — extension allow-list, MIME sniff, size 0 skip, duplicate URI collapse.
- `LocalMediaIdTest` — `local:` prefix encode/decode, round trip, rejection of non-local ids.
- DB: `LocalMedia` entity + `AutoMigration(from = 24, to = 25)` (or extend the v24 migration if the
  DB bump lands in the same PR).

### Acceptance
- Pick a folder (SAF) or grant permission (MediaStore) → tracks listed with duration/artist, play
  from local bytes with network off; queue/next/shuffle work; no Innertube call is attempted for a
  `local:` id (verified by log + unit tests).

---

## 5. ReplayGain / loudness normalisation

### What exists
- `Format.loudnessDb` populated from `normalizedLoudnessDb` in both the prefetch job and the
  resolver in `createDataSourceFactory`.
- `PlayerService.maybeNormalizeVolume()`: `LoudnessEnhancer(player.audioSessionId)` with
  `setTargetGain(-((loudnessDb ?: 0f) * 100).toInt() + 500)` behind the `volumeNormalizationKey`
  switch. This is the upstream heuristic (`+5 dB` target, 100× scaling).
- No RMS integration, no per-track peak check, no clipping protection, no local-file gain.

### What is missing
- A principled gain computation and unit tests; clipping awareness; local files have no
  `loudnessDb` so they get no normalisation.

### Design
1. New `app/audio/ReplayGain.kt` (pure Kotlin):
   - `targetGainMb(loudnessDb: Float?, trackPeak: Float? = null, targetDb: Float = -14f): Int`
     → gain in millibels, clamped to `[-1500, +600]`, floored at `-trackPeak` headroom when a peak
     is known (prevents clipping).
   - `trackGainFromTags(trackGainDb: Float, albumGainDb: Float?, mode: Mode): Float` for local
     files read from `TXXX:REPLAYGAIN_TRACK_GAIN`/`ALBUM_GAIN`.
2. `PlayerService.maybeNormalizeVolume()` uses `ReplayGain.targetGainMb(...)`; keep the same
   `LoudnessEnhancer` mechanism (no new API dependency), and re-apply on audio-device change (the
   `AudioDeviceCallback` already exists for resume-on-connect — extend it).
3. `PlayerSettings`: add a "target loudness" selector (Off / −18 / −14 / −11 LUFS) next to the
   existing switch, persisted via a new preference key; default −14 keeps current behaviour.

### Pure logic + tests
- `ReplayGainTest` — known LUFS values, null input (→ 0), extreme quiet/loud tracks, clamp limits,
  peak-limited gain, album-vs-track mode selection.

### Acceptance
- Same audible loudness across a quiet and a loud track with the switch on; gain never exceeds the
  clamp; existing `volumeNormalizationKey` behaviour preserved at default target; tests green.

---

## 6. Per-output-device EQ presets

### What exists
- `AudioEffectsStore` (single `EqualizerState`: enabled, preset, 10 bands, bassBoost, preamp) and
  `AudioEffectsProcessor` (10-band biquad + bass shelf + preamp, applied by `applyAudioEffects()`).
- `PlayerService` already registers an `AudioDeviceCallback` (resume-on-connect) and has `handler`.
- `EqualizerSheet.kt` edits the single store.

### What is missing
- Anything keyed by output device. Switching speaker ↔ Bluetooth ↔ wired keeps the same curve.

### Design
1. `AudioEffectsStore`: add `devicePresets: Map<String, EqualizerState>` keyed by a stable device
   key (`type:name` from `AudioDeviceInfo.type` + `productName`, sanitised). Preferences:
   `equalizerDevicePreset:<key>` per device + a `equalizerPerDeviceKey` master switch.
2. `PlayerService`: in the existing `AudioDeviceCallback.onAudioDevicesAdded/Removed`, resolve the
   current output (audio manager's `getDevices(GET_DEVICES_OUTPUTS)` filtered to `isSink`, preferring
   a non-builtin device), and on change call `AudioEffectsStore.applyDevice(key)`. Device key
   resolution logic is pure → testable.
3. `EqualizerSheet`: when per-device mode is on, show a chip with the current output name and a
   "save to this device" action; otherwise behave exactly as today.
4. `PlayerSettings`: master switch "Different equalizer per audio device".

### Pure logic + tests
- `AudioDeviceKeyTest` — enum → key mapping for all sink types, unknown type fallback, sanitising
  `productName` (null, spaces, colons), preference round trip of a device map.
- `AudioEffectsStore` device-switch test — switching applies the stored curve, a new device gets
  the global curve, toggling the master switch off restores the global curve.

### Acceptance
- Save a curve on Bluetooth, switch to the speaker → speaker curve applied; switch back → the
  Bluetooth curve returns after process death; master switch off = today's behaviour; tests green.

---

## 7. Scrobbling: now-playing + persistent retry queue (re-apply, with the two defects fixed)

### What exists
- `scrobbler/Scrobbler.kt`: `test()` + `scrobble(track)` for ListenBrainz (`submit-listens`) and
  Last.fm (`track.scrobble`).
- `app/utils/Scrobbling.kt` — builds a scrobbler from preferences; `PlayerService` calls
  `Scrobbling.scrobble()` from `maybeScrobbleCurrentTrack()` (threshold via `ScrobbleRule`).

### What is missing
- `nowPlaying` (ListenBrainz `listen_type: "playing_now"`, Last.fm `track.updateNowPlaying`).
- Retry queue: a failed scrobble is dropped today (fire-and-forget in a detached coroutine).

### Design (differs from the removed attempt in two ways — both were bugs)
1. `Scrobbler` interface gains `suspend fun nowPlaying(track: ScrobbleTrack): Result<Unit>`;
   implemented for both providers. Sent once when a session actually starts playing.
2. New `app/utils/ScrobbleQueue.kt`: pure `ScrobbleQueueFormat` (encode/decode list of
   `ScrobbleTrack` with escaped fields, record/field separators, cap 100) and `ScrobbleQueuePolicy`
   (`MAX_ATTEMPTS = 5`, `trim`). New `ScrobbleQueueStore`: `pending()`, `enqueue()`, `flush()`.
   **Flush must be a filter-and-keep pass** (a `MutableList` of survivors built from the existing
   queue; never rebuild the queue from only this round's failures — the removed attempt did that and
   silently dropped listens), **and the attempt counter is per queue position, reset on any
   success**.
3. `Scrobbling.scrobble()` enqueues on failure; `flushPending()` runs on service start and after
   each successful scrobble. `ScrobblingSettings` shows the pending count with "Send now" /
   "Discard".
4. Tests: `ScrobbleQueueTest` (format round-trip, escaping, cap, trim, policy) plus a store-level
   test that a mixed success/failure queue keeps exactly the failures.

### Acceptance
- Playing a track fires a now-playing request (verify via provider dashboard / stubbed client),
  a scrobble while offline lands in the queue and is submitted on next launch, a permanently
  rejected listen is dropped after 5 attempts without blocking newer ones; tests green.

---

## 8. True overlapping crossfade (dual player)

### What exists
- Single `ExoPlayer`; `beginCrossfade()` fades the one player out for the first half, then
  `seekToNext()` and fades it back in — a gap, not an overlap. `AudioEffectsProcessor` can do both
  fades; the crossfade duration comes from `AudioEffectsStore.tuning.crossfadeMs`.

### What is missing
- A second player instance to overlap with.

### Design
1. Second `ExoPlayer` built with the same renders/media-source factories in `PlayerService`
   (`crossfadePlayer`), kept idle until needed; it shares the `SimpleCache` and the ring buffer.
2. Flow: within `crossfadeMs` of the end, prepare the next item on `crossfadePlayer`, start it at
   volume 0 while `player` fades out over `crossfadeMs`, then swap: promote `crossfadePlayer` to be
   the active player, move the queue position, release the old one's active item. Because both
   players now interleave audio, use `player.volume` (or a short volume ramp) per player rather
   than the single `AudioEffectsProcessor` fade.
3. Risk control: audio focus is shared; `onAudioFocusChange`, `mediaSession`, notifications,
   `PlaybackStatsListener` and `playbackState` all currently read `player` — the swap must keep
   them pointing at whichever player is active (`private var activePlayer: ExoPlayer`), and the
   external surface (binder, media session) must not notice the swap. This is the riskiest item:
   gate it behind its own preference key (`crossfadeDualPlayerKey`, default on) so a regression can
   be turned off, and keep the existing single-player path intact when the crossfade duration is 0.
4. Pure logic: `CrossfadePlanner.kt` — given (position, duration, crossfadeMs) return
   `Start(leadMs)` / `None`, and `VolumeRamp.kt` — equal-power ramp samples for N steps; both unit
   tested.

### Acceptance
- With a 4 s crossfade the next track's first seconds are audible while the previous tail fades
  (measurable with a log line), gapless at the boundary, no double audio after the swap, and
  disabling the preference restores today's behaviour.

---

## 9. Playlist import review + export

### What exists
- `PlaylistImport.import(Source, onProgress)` matches every track by `Innertube.searchPage` +
  closest duration (`parseDurationSeconds`), inserts songs and a playlist in one transaction, and
  only reports `ImportResult(playlistId, matched, total)`.
- `ImportPlaylistScreen.kt` — Spotify URL or pasted list, one progress line, a toast at the end.
- No way to see *which* tracks did not match, and no export.

### What is missing
- Review step, unmatched list, and export (`.m3u8` + JSON).

### Design
1. `PlaylistImport` gains `plan(source): Result<ImportPlan>` where
   `ImportPlan(tracks: List<PlannedTrack>)`, `PlannedTrack(source: Track, match: Match?)`,
   `Match(mediaId, title, artist, durationText, score)`. `apply(plan)` writes the playlist. Keeps
   `import()` as `plan()` + `apply()` so the current call sites keep working.
2. `ImportPlaylistScreen`: after `plan()`, show a review list — matched items with their YouTube
   match (title/artist/duration) and unmatched items greyed out — with "Import N matched tracks",
   a per-item skip toggle, and a "copy unmatched report" action.
3. Export: new `app/utils/PlaylistExport.kt` — pure `toM3u8(songs)` (EXTM3U headers, `#EXTINF:duration,artist - title`) and `toJson(songs)`; surfaced from the playlist overflow menu ("Export as .m3u8 / .json") writing through `ACTION_CREATE_DOCUMENT`.
4. Tests: `ImportPlanTest` — one match, no match, duplicate match collapse, plan→apply ordering;
   `PlaylistExportTest` — m3u8 shape, escaping of commas/# in titles, JSON round trip.

### Acceptance
- A 30-track list shows matched vs unmatched before anything is written; skipping one item leaves
  it out of the created playlist; export produces a file another player can open; tests green.

---

## 10. SponsorBlock + queue search

### What exists
- Queue screen supports drag reorder (`ReorderableItem` + `player.moveMediaItem`) and swipe-to-remove.
  No search/filter.
- No SponsorBlock anywhere.

### Design
1. **Queue search** (small, do first): a filter text field in `Queue.kt` that filters `windows` by
   title/artist while keeping the real indices for move/remove (`visibleWindows.map(::index)`).
   Pure helper `QueueFilter.filter(windows, query)` unit tested (case-insensitive, diacritics,
   empty query = all, no match).
2. **SponsorBlock**: new `sponsorblock` JVM module (Ktor, same shape as `lrclib`):
   `GET https://sponsor.ajay.app/api/skipSegments/{videoID}?categories=sponsor,selfpromo,intro,outro,music_offtopic`
   → `List<Segment(category, startMs, endMs, uuid)>`. Cache in memory per track.
   `PlayerService` watches `currentPosition`; on entering a segment of an enabled category, seek to
   `endMs` (remember last-skipped uuid per play to avoid loops when the user seeks back). Settings:
   a "SponsorBlock" section with per-category switches (default: sponsor + selfpromo + intro/outro
   off) persisted in preferences. Guard: never skip when the track is shorter than the segment
   margin, and never during a crossfade.
   Pure logic: `SponsorBlockSegments.kt` — category filtering, merge overlapping segments, "should
   skip" decision (`seekTo(position, uuid, segments, enabled)`), unit tested.
3. Tests: `QueueFilterTest`, `SponsorBlockSegmentTest` (parse payload, overlapping segments merged,
   loop guard, disabled category ignored).

### Acceptance
- Typing in the queue filters live without breaking reorder; playing a track with a sponsor segment
  skips it exactly once; turning the category off restores full playback; tests green.

---

## Order of work (one commit each)

| # | Item | Effort | Risk |
|---|---|---|---|
| 1 | 10a Queue search | small | low |
| 2 | 7 Scrobbling queue (re-apply, fixed) | medium | low |
| 3 | 5 ReplayGain | medium | low |
| 4 | 6 Per-device EQ | medium | medium |
| 5 | 9 Import review/export | medium | low |
| 6 | 3 Word-sync lyrics + translation | large | medium |
| 7 | 10b SponsorBlock | medium | medium |
| 8 | 4 Local library | large | high |
| 9 | 8 Dual-player crossfade | large | high |

Then: versionCode 22 / versionName 1.3.0, `docs/release-notes/1.3.0.md`, PR → merge → tag `v1.3.0`
→ release run → verify asset (same patch-release recipe as 1.2.x).

## Cross-cutting rules

- Every new pure-Kotlin helper goes next to its consumer and gets a JUnit test in the module's
  `src/test` (the `app` module can only test Android-free code, so keep Android calls behind thin
  wrappers).
- New Room columns/tables need an `AutoMigration` + a version bump; schema JSON is generated by the
  build — check `app/schemas/` is updated in the same commit.
- New user-visible strings: add to `values/strings.xml` **and** all six locale files (`de es fr it
  ru tr`) so the locale gap does not grow.
- Lint runs with `abortOnError = true`; `androidx.annotation.OptIn(UnstableApi::class)` is required
  for every new Media3 `UnstableApi` usage.
- CI check per commit: `gh workflow run build.yml --ref arena/74c5f0d5-music-you` → wait → inspect
  the single “Lint errors (N)” annotation if it fails.
- Do not re-add anything from the removed `b0d754d` verbatim: that commit’s `flush()` was lossy and
  its `PlaylistImportTest.unknown durations sort last` was tautological — rewrite both.
