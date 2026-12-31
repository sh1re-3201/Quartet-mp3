# PROGRESS.md — Build & Phase Tracker

## Current Status: ALL PHASES (0–7) & REMEDIATION PHASES (1–3) COMPLETE

> **Completion Notice**: Original roadmap Phases 0–6, all 3 audit remediation phases, and Phase 7 (Folder Grouping & Folder Playback) are implemented and ready for final verification.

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

---

## Audit Remediation Phases

### Remediation Phase 1 — Playback, Data Layer, Local Album Art & Lifecycle (`DONE`)
- [x] Set `android:allowBackup="false"`, remove boilerplate backup XMLs, and add `values-v31/themes.xml` dark splash background
- [x] Add local-only Coil 3 `LocalAlbumArtFetcher.kt` (`AlbumArtRequest`, `loadThumbnail` API 29+, legacy URI + `MediaMetadataRetriever` API 26–28) and register in `App.kt`
- [x] Make `AppContainer` dependencies `by lazy` with `appScope`/`ioScope`, and bind `PlayerController` via `LifecycleStartEffect` inside `AudioPermissionGate`'s granted branch
- [x] Harden `MediaStoreDataSource` (`DURATION > 0`, 300ms debounce, `SecurityException` guard) and share `DefaultMusicRepository.observeSongs()` with generation-aware `refresh()`
- [x] Add `playlistExists()` FK guard, `id DESC` tie-breaker, and non-destructive `reorderPlaylistSongs()` in `PlaylistDao` / `PlaylistRepository`
- [x] Back `SettingsRepository` with singleton `preferencesDataStore` + `ReplaceFileCorruptionHandler`, catch `IOException` on edits, and normalize empty queue state
- [x] Harden `PlayerState`, `PlayerController` (disconnect recovery, `STATE_ENDED` replay, `shufflePlayQueue` full order, clamped `seekTo`, buffering/error state), `QueuePersistenceHelper` (sync-only `isRestoring`, `isForPlayback`, `Mutex`, `hasFlushed`, duplicate-ID safe restore), and `PlaybackService` (`STATE_IDLE` stop, null-URI rejection, `try/catch` resumption)
- [x] Upgrade Phase 1 unit tests (`DefaultPlaylistRepositoryTest`, `QueuePersistenceTest`, `QueuePersistenceHelperTest`, `DefaultSettingsRepositoryTest`, `DefaultMusicRepositoryTest`)
- [x] Verified `.\gradlew.bat assembleDebug test`, 0 `INTERNET` permissions, `allowBackup="false"`, and all `app/src/main` files <= 200 lines

### Remediation Phase 2 — UI, Drag-Reorder, Insets, Screen States & ViewModel Tests (`DONE`)
- [x] Fix `ReorderableSongList` orphaned `MutableState`/stale closures, add layout-lag swap guard, index-0 scroll anchor, edge auto-scroll, `AlbumArtRequest` wiring, and playing/paused indicator
- [x] Add `observePlaylists()` error/loading/retry handling in `LibraryViewModel` & `LibraryPlaylistsTab`, add `PlaylistViewModel.retry()` wired to `PlaylistScreen` `ErrorState`, and use `rememberSaveable` for dialog state
- [x] Fix `AddSongsDialog` `.safeDrawingPadding()`, search clear button, empty-library state, and saveable selection; add `.imePadding()` to `LibraryScreen` song list; fix disabled `PlaylistNameDialog` confirm tint
- [x] Refine `PermissionScreen` (`ContextWrapper.findActivity()`, vertical scroll, Back-dismissal & denial UX)
- [x] Update `NowPlayingViewModel` (seek before clear, reset scrub on skip/track change), `NowPlayingScreen`/`NowPlayingControls` (landscape `BoxWithConstraints`, buffering & error UI), `AppNavHost` (`Lifecycle.State.RESUMED` guards), `AlbumArt` (`AlbumArtRequest` + TalkBack fix), `MiniPlayer` (`onClickLabel`), and `SongRow`
- [x] Upgrade `FakePlaylistRepository`, `LibraryViewModelTest`, `PlaylistViewModelTest`, and `NowPlayingViewModelTest`
- [x] Verified `.\gradlew.bat assembleDebug test`, 0 `INTERNET` permissions, and all `app/src/main` files <= 200 lines

### Remediation Phase 3 — Release Config, Hygiene & Docs Cleanup (`DONE`)
- [x] Remove template gradual R8 `packageScope` from `app/build.gradle.kts` and replace WebView boilerplate in `rules.keep`
- [x] Delete stale `ExampleInstrumentedTest.kt`, remove unused `colors.xml` entries, trim trailing whitespace in `settings.gradle.kts`, and update `README.md` (`$env:LOCALAPPDATA` + `LocalAlbumArtFetcher.kt`)
- [x] Verify `.\gradlew.bat clean assembleDebug assembleRelease test`, 0 `INTERNET` permissions in debug & release manifests, and all source/doc files <= 200 lines

---

### Phase 7 — Folder Grouping & Folder Playback (`DONE`)
- [x] Extend `Song` with defaulted `folderName`/`folderPath`, add `AudioFolder.kt` pure helpers (`resolveFolderInfo`, URL-safe Base64 `encodeFolderKey`/`decodeFolderKey`, `groupSongsByFolder`, `filterFolders`, `buildFolderDetail`), and extract folder info in `MediaStoreDataSource` (API 29+ `RELATIVE_PATH` + `BUCKET_DISPLAY_NAME`; API 26–28 `DATA`)
- [x] Add default `Folders` tab (`LibraryFoldersTab.kt`, split `LibrarySongsTab.kt`) with folder/song search and `FolderSummaryRow` (cover art, parent path, count)
- [x] Add playlist-style `FolderScreen.kt` + `FolderViewModel.kt` (`Shuffle Play`, `Play`, in-folder search, scoped queue) and wire `Routes.FOLDER_DETAIL` in `AppNavHost`
- [x] Add `AudioFolderTest`, `FolderViewModelTest`, and `LibraryViewModelTest` folder coverage; update `PLANS.md`, `PROGRESS.md`, and `README.md`
