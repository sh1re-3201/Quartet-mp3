# PLANS.md — Offline Android MP3 Player Blueprint

## 1. Product Scope

**Must Have:**
- List all typical local audio formats stored on the device (`MediaStore` `IS_MUSIC != 0` — MP3, FLAC, M4A/AAC, WAV, OGG, OPUS, etc.)
- Play, pause, next, previous, seek
- Shuffle and repeat (`off` / `one` / `all`)
- Background playback with media notification and lock-screen controls
- Pause on headphone unplug; respect audio focus (phone calls, other media apps)
- Persistent bottom mini player and full Now Playing screen
- Search songs by title or artist
- Playlists: create, rename, delete, add song, remove song, reorder songs
- Restore last playback queue and position after app restart / force stop

**Out of Scope (Forbidden):**
- Streaming, user accounts, cloud sync, ads, analytics, ID3 tag editing, equalizer
- The app must **NEVER** declare or transitively merge `android.permission.INTERNET`.

## 2. Approved Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language & Async | Kotlin, Coroutines, `Flow` / `StateFlow` |
| UI | Jetpack Compose, Material 3, Google Material Icons (`material-icons-extended`), Navigation Compose |
| Playback | AndroidX Media3 (`media3-exoplayer`, `media3-session`) |
| Audio Library Data | Android `MediaStore` (`ContentResolver` + `ContentObserver`) |
| Local Database | Room (playlists only) with KSP |
| Settings / Queue Persistence | Jetpack DataStore (Preferences) |
| Album Art | Coil (local `content://media/external/audio/albumart` URIs only; no network fetcher) |
| Dependency Injection | Manual DI via single `AppContainer` class (no Hilt) |
| Build & SDK | Gradle Kotlin DSL, `gradle/libs.versions.toml`, `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37` |
| Testing | JUnit 4, `kotlinx-coroutines-test` (builds + unit tests; device/emulator testing skipped per user preference) |

*Do not add dependencies outside this table without explicit user approval. Verify exact artifact versions from Google Maven / Maven Central metadata before adding.*

## 3. Architecture & Package Layout

Single module (`:app`), single Activity (`MainActivity`), MVVM with one-way data flow:

```text
Compose Screens
   |  events (down)              ^  UiState via StateFlow (up)
   v                             |
ViewModels
   |                             |
   v                             v
Repositories                  PlayerController (wraps MediaController)
 - MusicRepository               |
 - PlaylistRepository            |  Media3 Session IPC
 - SettingsRepository            v
   |                          PlaybackService (MediaSessionService)
   v                             |
MediaStore / Room / DataStore    v
                              ExoPlayer
```

**Package Layout** (`app/src/main/java/com/player/quartet/`):
```text
App.kt, AppContainer.kt, MainActivity.kt
data/
  model/        Song.kt, Playlist.kt, AudioFolder.kt
  media/        MediaStoreDataSource.kt
  db/           AppDatabase.kt, PlaylistDao.kt, Entities.kt
  repo/         MusicRepository.kt, PlaylistRepository.kt, SettingsRepository.kt
playback/       PlaybackService.kt, PlayerController.kt, PlayerState.kt, MediaItemMapper.kt
ui/
  theme/        Color.kt, Theme.kt, Type.kt
  nav/          AppNavHost.kt, Routes.kt
  permission/   PermissionScreen.kt
  folder/       FolderScreen.kt, FolderViewModel.kt
  library/      LibraryScreen.kt, LibraryFoldersTab.kt, LibrarySongsTab.kt, LibraryPlaylistsTab.kt, LibraryViewModel.kt
  nowplaying/   NowPlayingScreen.kt, NowPlayingViewModel.kt
  playlist/     PlaylistScreen.kt, PlaylistViewModel.kt
  components/   MiniPlayer.kt, SongRow.kt, EmptyErrorLoading.kt
```

## 4. Data Design

- **`Song` model**:
  `Song(id: Long, title: String, artist: String, album: String, albumId: Long, durationMs: Long, contentUri: Uri)`
- **MediaStore query**:
  External audio collection, `IS_MUSIC != 0`, sorted by `TITLE` ascending. Execute on `Dispatchers.IO`. Register a `ContentObserver` on `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` to auto-refresh flows. Never copy song rows into Room.
- **Room schema** (playlists only):
  - `playlists(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, createdAt INTEGER NOT NULL)`
  - `playlist_songs(playlistId INTEGER NOT NULL, position INTEGER NOT NULL, songId INTEGER NOT NULL, PRIMARY KEY(playlistId, position), UNIQUE(playlistId, songId), FOREIGN KEY(playlistId) REFERENCES playlists(id) ON DELETE CASCADE)`
  - No two identical songs are allowed in a playlist (enforced by `UNIQUE(playlistId, songId)` index/constraint and UI picker deduplication).
  - MediaStore IDs can change after device rescans; join in memory against `MusicRepository` songs and skip missing `songId` entries without crashing.
- **DataStore (Preferences)**:
  `queueSongIds`, `currentIndex`, `positionMs`, `shuffle`, `repeatMode`.

## 5. Playback Design

- **`ExoPlayer` configuration** (inside `PlaybackService` only):
  - `AudioAttributes`: `USAGE_MEDIA`, `AUDIO_CONTENT_TYPE_MUSIC`, `handleAudioFocus = true`
  - `setHandleAudioBecomingNoisy(true)` (pauses when headphones unplug)
  - `setWakeMode(C.WAKE_MODE_LOCAL)`
- **`AndroidManifest.xml` entries**:
  - Permissions: `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (`android:maxSdkVersion="32"`), `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`
  - Service: `PlaybackService` with `android:exported="true"`, `android:foregroundServiceType="mediaPlayback"`, and intent-filter action `androidx.media3.session.MediaSessionService`
- **`PlaybackService` lifecycle & session callbacks**:
  - Override `onGetSession`; release both `MediaSession` and `ExoPlayer` in `onDestroy`.
  - In `onTaskRemoved`, stop the service if nothing is currently playing (`!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED`).
  - `MediaItem` instances sent across IPC from a `MediaController` strip `localConfiguration.uri`. Implement `MediaSession.Callback.onAddMediaItems` (and `onSetMediaItems` / playback resumption in Phase 5) to rebuild the `ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId.toLong())` URI from `mediaId`.
- **`PlayerController`**:
  - Connects `MediaController.Builder` asynchronously (`ListenableFuture`), releasing cleanly on teardown.
  - Exposes `StateFlow<PlayerState>(currentSong, isPlaying, positionMs, durationMs, shuffle, repeatMode, queue)`.
  - Observes state changes via `Player.Listener`.
  - Polls `player.currentPosition` every ~500 ms **only** while `isPlaying == true` AND UI is visible (lifecycle `STARTED`).

## 6. Screens & UI States

**Theme**: Always-dark Spotify color scheme (`#121212` / `#181818` / `#282828`) with pastel purple (`#C4B5FD`) replacing Spotify green. Ignores device light/dark settings and dynamic wallpaper colors.

Every screen must handle **loading**, **empty**, and **error** states cleanly:
1. **Permission**: Explains why local audio storage access is needed; handles permanent denial with an "Open App Settings" button (`ACTION_APPLICATION_DETAILS_SETTINGS`).
2. **Library**: Three tabs (`Folders` default, `Songs`, `Playlists`), search bars (folders/songs by name, path, title, or artist), persistent bottom `MiniPlayer` when a track is loaded.
3. **Folder Detail**: Playlist-style view of songs inside a device folder, showing folder path, track count, **Shuffle Play** / **Play** buttons, and in-folder search.
4. **Now Playing**: Album art (with fallback vector placeholder), title, artist, interactive seek bar + timestamps, previous / play-pause / next transport, shuffle toggle, repeat cycle (`off` -> `all` -> `one`).
5. **Playlist Detail**: Song list for a playlist, one-tap **Shuffle Play** and **Play** header actions, add songs picker (duplicates disallowed), remove song, reorder songs via drag-and-drop handles, rename/delete actions.

## 7. Implementation Phases & Acceptance Criteria

- **Phase 0 — Environment & Docs**
  Check tools (JDK, Android SDK, `adb`). Report missing items. Create `PROGRESS.md`, `PLANS.md`, `AGENTS.md`.
  *DONE*: `.\gradlew.bat assembleDebug` succeeds.
- **Phase 1 — Permissions & Song Library**
  Permission flow, `MediaStoreDataSource`, `MusicRepository`, `App` + `AppContainer`, basic song list UI.
  *DONE*: Songs on a real phone/device appear; permission denial does not crash and offers Settings link.
- **Phase 2 — Background Playback & Mini Player**
  `PlaybackService`, `MediaItemMapper`, `PlayerState`, `PlayerController`, tap song to play queue, bottom `MiniPlayer`.
  *DONE*: Audio keeps playing with screen off; system notification/lock-screen controls work; unplugging headphones pauses playback.
- **Phase 3 — Now Playing, Transport Modes & Search**
  Full `NowPlayingScreen`, Navigation Compose wiring, interactive seek bar, shuffle, repeat (`off`/`one`/`all`), search by title/artist.
  *DONE*: App UI and system media notification stay strictly in sync across all controls.
- **Phase 4 — Room & Playlists**
  Room setup with KSP, `PlaylistDao`, `PlaylistRepository`, Playlists tab + `PlaylistScreen` (create, rename, delete, add, remove, reorder).
  *DONE*: Playlists survive app restart; deleted/missing audio files are skipped without crashing.
- **Phase 5 — Queue Persistence & Resumption**
  DataStore `SettingsRepository`, save/restore queue + current index + position + shuffle/repeat, Media3 `onPlaybackResumption`.
  *DONE*: After force stop and reopen, the last song, queue, and seek position are restored in a paused state.
- **Phase 6 — Tests, Polish & Release Readiness**
  Unit tests (`MediaItemMapper`, repositories, ViewModels with fakes), dark theme polish, custom app icon, `README.md`.
  *DONE*: `.\gradlew.bat test` and `.\gradlew.bat assembleDebug` both succeed with zero errors.
- **Phase 7 — Folder Grouping & Folder Playback**
  Cross-API `MediaStore` folder extraction (`RELATIVE_PATH` API 29+, `DATA` API 26–28), default `Folders` tab on `LibraryScreen` with search, and playlist-style `FolderScreen` (`Shuffle Play`, `Play`, in-folder search, scoped queue).
  *DONE*: `.\gradlew.bat assembleDebug test` succeeds with zero `INTERNET` permissions and all files <= 200 lines.
