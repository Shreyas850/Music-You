# Contributing to Music You

Thanks for wanting to make Music You better! This guide explains how the project is organised and
what a good pull request looks like.

## Getting started

1. Install **JDK 17**, **Android Studio** (or the Android SDK with Platform 37 and Build-Tools) and a
   recent **Gradle** wrapper (the repo has `./gradlew`).
2. Fork and clone the repository:

   ```bash
   git clone https://github.com/<you>/Music-You.git
   cd Music-You
   git remote add upstream https://github.com/Shreyas850/Music-You.git
   ```

3. Create a branch: `git checkout -b feature/my-feature`.
4. Build: `./gradlew assembleDebug`.
5. Optional: add `local.properties` with `sdk.dir=/path/to/Android/Sdk` if Gradle cannot find the SDK.

## Project layout

| Path | Contents |
|---|---|
| `app/src/main/kotlin/com/github/musicyou/audio` | DSP: `AudioEffectsProcessor` (biquad EQ, bass boost, fades) and `AudioEffectsStore` (state + prefs) |
| `app/src/main/kotlin/com/github/musicyou/service` | `PlayerService` (ExoPlayer, cache, media session, crossfade, prefetch, scrobbling) |
| `app/src/main/kotlin/com/github/musicyou/database` | Room database (`MusicDatabase`, `DatabaseDao`), manual migrations |
| `app/src/main/kotlin/com/github/musicyou/models` | Room entities and plain models |
| `app/src/main/kotlin/com/github/musicyou/enums` | Enums shown in settings and pickers |
| `app/src/main/kotlin/com/github/musicyou/ui/screens` | Compose screens, grouped by feature |
| `app/src/main/kotlin/com/github/musicyou/ui/components` | Reusable composables (menus, dialogs, scaffolds, seek bar) |
| `app/src/main/kotlin/com/github/musicyou/ui/styling` | Theme, colours, dimensions, artwork-driven palette |
| `app/src/main/kotlin/com/github/musicyou/utils` | Preferences, player helpers, lyric sync, playlist import, scrobbling helpers |
| `innertube/`, `kugou/`, `lrclib/`, `spotifyimport/`, `scrobbler/`, `github/` | Pure Kotlin/JVM network modules (Ktor) |
| `ktor-client-brotli/` | Ktor Brotli content-encoding plugin |

## Code style

- Kotlin official style, 4-space indentation, trailing commas in multi-line argument lists.
- Composables in `PascalCase`, functions in `camelCase`, preference keys as `const val xxxKey = "xxx"`.
- Prefer small, focused composables in their own files once a file grows past ~300 lines.
- Never hard-code user-facing text: add a string to `app/src/main/res/values/strings.xml` and
  reference it with `stringResource(id = R.string.…)`.
- Keep new dependencies to a minimum and add them through `gradle/libs.versions.toml`.
- Do not add a dependency on Google Play Services — Music You is usable without it.

## Database changes

The database is at **version 23**. Any change to an entity must:

1. Bump `@Database(version = …)`.
2. Add a `Migration` (or `AutoMigration`) to `MusicDatabase` and test it against an existing database.
3. Export the new schema JSON into `app/schemas/com.github.musicyou.database.DatabaseInitializer/`.

Pull requests without a migration will not be merged.

## Translations

Strings live in `app/src/main/res/values-<locale>/strings.xml`. The app currently ships `de`, `es`,
`fr`, `it`, `ru` and `tr`; add a new folder and the locale in `res/xml/locales_config.xml` to add a
language. Keep placeholders (`%s`, `%1$d`, …) identical to the English source and escape `&` as
`&amp;`.

## Pull requests

- Keep PRs focused: one feature or fix per PR.
- Describe **what** changed and **why**, and how you verified it (device, Android version, steps).
- Make sure `./gradlew assembleDebug` passes. CI runs the same check on every push and PR.
- Update `README.md` if you add a user-facing feature, and add a line to the "What's new" section
  for the release you are targeting.

## Reporting bugs and requesting features

Use the issue templates. For bugs include the app version (Settings → About), device, Android
version, steps to reproduce and logs or screenshots. For features explain the problem first, then
the proposed solution.

## License

By contributing you agree that your contributions are licensed under the
[GNU General Public License v3.0](LICENSE).
