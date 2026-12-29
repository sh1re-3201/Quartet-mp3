# PROGRESS.md — Build & Phase Tracker

## Current Status: Phase 0 COMPLETE (Waiting for User Approval to Start Phase 1)

> **CLI Agent Handoff Notice**: Phase 0 is complete and verified. Do **NOT** start Phase 1 automatically until the user approves proceeding (and confirms any preferences under "Open Items Before Phase 1" below).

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

## Open Items to Confirm Before Starting Phase 1

1. **Root package name**: Keep existing `com.player.quartet` (default documented in `AGENTS.md` and `PLANS.md`), or refactor to `com.example.mp3player`?
2. **UI / playback icons**: Use custom Material vector drawables in `app/src/main/res/drawable/` (zero extra dependencies — default), or add `androidx.compose.material:material-icons-extended`?
3. **Test device**: Connect an Android phone via USB debugging (or boot an AVD emulator) with sample `.mp3` files for Phase 1 verification.

---

## Upcoming Phases

### Phase 1 — Permission Flow & Song Library (`PENDING`)
- [ ] Add verified Coroutines / ViewModel Compose dependencies (if not yet in `libs.versions.toml`) after checking Google Maven / Maven Central metadata
- [ ] Declare `READ_MEDIA_AUDIO` and `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) in `AndroidManifest.xml`
- [ ] Create `Song` model (`data/model/Song.kt`)
- [ ] Implement `MediaStoreDataSource` (`Dispatchers.IO` query `IS_MUSIC != 0` sorted by title + `ContentObserver` flow)
- [ ] Implement `MusicRepository` (`data/repo/MusicRepository.kt`)
- [ ] Create `App.kt` and `AppContainer.kt` (manual DI) and register `android:name=".App"` in `AndroidManifest.xml`
- [ ] Build `PermissionScreen` (rationale + permanent denial "Open App Settings" button)
- [ ] Build initial `LibraryScreen` & `LibraryViewModel` song list (handling loading, empty, error states)
- [ ] Build, verify no `INTERNET` permission, test on device, update `PROGRESS.md`, and **STOP**

### Phase 2 — Background Playback & Mini Player (`PENDING`)
- [ ] Add verified Media3 (`media3-exoplayer`, `media3-session`) and Coil dependencies (ensure zero `INTERNET` permission in merged manifest)
- [ ] Declare `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, and `PlaybackService` in `AndroidManifest.xml`
- [ ] Implement `MediaItemMapper` and `PlayerState`
- [ ] Implement `PlaybackService` (`ExoPlayer` audio focus, becoming noisy, wake mode, `onAddMediaItems` URI rebuild, `onTaskRemoved`, clean `onDestroy`)
- [ ] Implement `PlayerController` (async `MediaController`, `Player.Listener`, ~500 ms position polling only while playing & UI visible)
- [ ] Wire tap-to-play in `LibraryScreen` and add persistent bottom `MiniPlayer`
- [ ] Build, verify background/lock-screen/headphone-unplug behavior, update `PROGRESS.md`, and **STOP**

### Phase 3 — Now Playing, Transport Modes & Search (`PENDING`)
- [ ] Add verified `navigation-compose` dependency
- [ ] Wire `AppNavHost` (`Library` <-> `NowPlaying`)
- [ ] Build `NowPlayingScreen` & `NowPlayingViewModel` (album art, seek bar, play/pause/next/prev, shuffle, repeat `off`/`one`/`all`)
- [ ] Implement search by title or artist in `LibraryScreen` / `LibraryViewModel`
- [ ] Build, verify UI <-> notification state sync, update `PROGRESS.md`, and **STOP**

### Phase 4 — Room & Playlists (`PENDING`)
- [ ] Add verified Room + KSP plugin & dependencies
- [ ] Implement `Entities.kt`, `PlaylistDao.kt`, `AppDatabase.kt`, `Playlist.kt`, and `PlaylistRepository.kt` (skip missing MediaStore IDs safely)
- [ ] Build Playlists tab in `LibraryScreen` (create, rename, delete) and `PlaylistScreen` / `PlaylistViewModel` (list, add, remove, reorder)
- [ ] Build, verify playlist survival across restarts & missing-file handling, update `PROGRESS.md`, and **STOP**

### Phase 5 — Save & Restore Queue (`PENDING`)
- [ ] Add verified `datastore-preferences` dependency
- [ ] Implement `SettingsRepository` (`queueSongIds`, `currentIndex`, `positionMs`, `shuffle`, `repeatMode`)
- [ ] Persist playback state changes and implement restore + Media3 `onPlaybackResumption` (restored paused at last song & position)
- [ ] Build, verify force-stop & reopen behavior, update `PROGRESS.md`, and **STOP**

### Phase 6 — Tests, Dark Theme, App Icon & README (`PENDING`)
- [ ] Add verified `kotlinx-coroutines-test` dependency
- [ ] Write unit tests for `MediaItemMapper`, repositories, and ViewModels using fakes
- [ ] Finalize dark theme, custom vector app icon, and `README.md`
- [ ] Run `.\gradlew.bat test` and `.\gradlew.bat assembleDebug`, update `PROGRESS.md`, and **STOP**
