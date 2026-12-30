# PROGRESS.md — Build & Phase Tracker

## Current Status: ALL PHASES (0–6) COMPLETE

> **Completion Notice**: Quartet is feature-complete across Phases 0–6, passing `clean assembleDebug test` with zero warnings and zero `INTERNET` permissions in the merged manifest.

---

## Phase 0 — Environment Check & Project Docs (`DONE`)

### Tool Check Summary (2026-12-30)
- **JDK**: Installed, **not on default `PATH`** (`JAVA_HOME` unset globally).
  - Active build JDK: `C:\Users\Anurgah\AppData\Local\Programs\Android Studio\jbr` (OpenJDK / JBR 25.0.4).
  - Additional JDKs found in `C:\Users\Anurgah\.jdks\`: `jbr-21.0.11`, `jbr-25.0.4.1`, `jbr-17.0.14`, `openjdk-26.0.2.1`.
- **Android SDK**: Found at `C:\Users\Anurgah\AppData\Local\Android\Sdk` (configured in `local.properties`).
  - Platforms installed: `android-34`, `android-35`, `android-37.0`
  - Build-Tools installed: `33.0.1`, `35.0.0`, `36.0.0`
  - Emulator & system-images directories present.
- **ADB**: Installed at `C:\Users\Anurgah\AppData\Local\Android\Sdk\platform-tools\adb.exe` (v1.0.41 / 37.0.1), **not on default `PATH`**.
  - Attached devices at check time: `0` (`adb devices` empty — attach a phone or start an emulator for Phase 1 acceptance testing).
- **Gradle & Baseline Project**:
  - Wrapper `.\gradlew.bat` (Gradle `9.6.0`), AGP `9.5.3`, Kotlin `2.2.10`, Compose BOM `2026.02.01`.
  - Namespace / `applicationId`: `com.player.quartet`, `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`.
  - `.\gradlew.bat assembleDebug`: **BUILD SUCCESSFUL**.
  - Merged debug manifest check: **0 `INTERNET` permissions**.

### Completed Tasks
- [x] Check JDK, Android SDK, `adb`, and report missing environment variables / attached devices
- [x] Verify baseline `.\gradlew.bat assembleDebug` succeeds and merged manifest has no `INTERNET` permission
- [x] Create `AGENTS.md` (working rules, Windows CLI commands, architecture invariants)
- [x] Create `PLANS.md` (scope, tech stack, data/playback design, Phases 0–6 acceptance criteria)
- [x] Create `PROGRESS.md` (phase tracker and CLI session handoff state)

---

## Confirmed Product Decisions

1. **Root package & app name**: Keep `com.player.quartet`; display name `Quartet`.
2. **UI / playback icons**: Official Google Material Icons via `androidx.compose.material:material-icons-extended` (Compose BOM-managed).
3. **Audio formats**: Support all typical local audio formats via `MediaStore` (`IS_MUSIC != 0` — MP3, FLAC, M4A/AAC, WAV, OGG, OPUS, etc.).
4. **Playlists**: No two identical songs allowed in a playlist; drag-and-drop handles for reordering (Phase 4).
5. **Theme**: Always-dark Spotify color scheme (`#121212` / `#181818` / `#282828`) with pastel purple (`#C4B5FD`) replacing Spotify green; ignores device light/dark settings and dynamic wallpaper colors.
6. **Verification**: Device/emulator testing skipped per user preference; verify via `.\gradlew.bat assembleDebug`, `.\gradlew.bat test`, and merged manifest `INTERNET` check.

---

## Upcoming Phases

### Phase 1 — Permission Flow & Song Library (`DONE`)
- [x] Add verified Coroutines / ViewModel Compose / Material Icons Extended dependencies in `libs.versions.toml`
- [x] Apply always-dark Spotify + pastel purple theme and capitalize `app_name` to `Quartet`
- [x] Declare `READ_MEDIA_AUDIO` and `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) in `AndroidManifest.xml`
- [x] Create `Song` model (`data/model/Song.kt`)
- [x] Implement `MediaStoreDataSource` (`Dispatchers.IO` query `IS_MUSIC != 0` sorted by title + `ContentObserver` flow)
- [x] Implement `MusicRepository` (`data/repo/MusicRepository.kt`)
- [x] Create `App.kt` and `AppContainer.kt` (manual DI) and register `android:name=".App"` in `AndroidManifest.xml`
- [x] Build `PermissionScreen` (rationale + permanent denial "Open App Settings" button)
- [x] Build initial `LibraryScreen` & `LibraryViewModel` song list (handling loading, empty, error states)
- [x] Build, verify no `INTERNET` permission, run unit tests (`.\gradlew.bat test`), update `PROGRESS.md`, and **STOP**

### Phase 2 — Background Playback & Mini Player (`DONE`)
- [x] Add verified Media3 (`media3-exoplayer`, `media3-session`) and Coil dependencies (ensure zero `INTERNET` permission in merged manifest)
- [x] Declare `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, and `PlaybackService` in `AndroidManifest.xml`
- [x] Implement `MediaItemMapper` and `PlayerState`
- [x] Implement `PlaybackService` (`ExoPlayer` audio focus, becoming noisy, wake mode, `onAddMediaItems` / `onSetMediaItems` URI rebuild, `onTaskRemoved`, clean `onDestroy`)
- [x] Implement `PlayerController` (async `MediaController`, `Player.Listener`, ~500 ms position polling only while playing & UI visible)
- [x] Wire tap-to-play in `LibraryScreen` and add persistent bottom `MiniPlayer` with local Coil `AlbumArt`
- [x] Build, run unit tests (`.\gradlew.bat test`), verify zero `INTERNET` permission, update `PROGRESS.md`, and **STOP**

### Phase 3 — Now Playing, Transport Modes & Search (`DONE`)
- [x] Add verified `navigation-compose` (`2.10.2`) dependency
- [x] Wire `AppNavHost` (`Library` <-> `NowPlaying`)
- [x] Build `NowPlayingScreen`, `NowPlayingControls` & `NowPlayingViewModel` (album art, seek bar, play/pause/next/prev, shuffle, repeat `off`/`one`/`all`)
- [x] Implement search by title or artist in `LibraryScreen` / `LibraryViewModel`
- [x] Build, run unit tests (`.\gradlew.bat test`), verify zero `INTERNET` permission, update `PROGRESS.md`, and **STOP**

### Phase 4 — Room & Playlists (`DONE`)
- [x] Add verified Room (`2.8.5`) + KSP (`2.3.16`) plugin & dependencies
- [x] Implement `Entities.kt`, `PlaylistDao.kt`, `AppDatabase.kt`, `Playlist.kt`, and `PlaylistRepository.kt` (no duplicates; skip missing MediaStore IDs safely)
- [x] Add `shufflePlayQueue` to `PlayerController` and prominent **Shuffle Play** + **Play** buttons on `PlaylistScreen`
- [x] Build Playlists tab in `LibraryScreen` (create, rename, delete) and `PlaylistScreen` / `PlaylistViewModel` (list, add unique songs, remove, drag-and-drop reorder)
- [x] Build, run unit tests (`.\gradlew.bat test`), verify zero `INTERNET` permission, update `PROGRESS.md`, and **STOP**

### Phase 5 — Save & Restore Queue (`DONE`)
- [x] Add verified `datastore-preferences` (`1.2.1`) dependency
- [x] Implement `SettingsRepository` (`queueSongIds`, `currentIndex`, `positionMs`, `shuffle`, `repeatMode`)
- [x] Persist playback state changes and implement restore + Media3 `onPlaybackResumption` (restored paused at last song & position)
- [x] Build, run unit tests (`.\gradlew.bat test`), verify zero `INTERNET` permission, update `PROGRESS.md`, and **STOP**

### Phase 6 — Tests, Dark Theme, App Icon & README (`DONE`)
- [x] `kotlinx-coroutines-test` configured (added in Phase 1)
- [x] Expand unit test coverage (`MediaItemMapper`, `SettingsRepository`, `QueuePersistenceHelper`, ViewModels)
- [x] Finalize dark launch theme, typography, Media3 3-arg `onPlaybackResumption`, custom vector app icon, and `README.md`
- [x] Run `.\gradlew.bat clean assembleDebug test`, verify zero `INTERNET` permission, update `PROGRESS.md`, and **STOP**
