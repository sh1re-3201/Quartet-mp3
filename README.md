# Quartet

**Quartet** is a strictly offline Android local music player built with Kotlin, Jetpack Compose, Material 3, AndroidX Media3, Room, and Jetpack DataStore. It uses an always-dark Spotify-inspired palette (`#121212` / `#181818` / `#282828`) with a pastel-purple accent (`#C4B5FD`) and declares **zero** `INTERNET` permissions.

## Features

- **Automatic Device Audio Discovery**: Queries Android `MediaStore` (`IS_MUSIC != 0`) on `Dispatchers.IO` to find all typical audio formats (MP3, FLAC, M4A/AAC, WAV, OGG, OPUS, etc.), skipping ringtones/alarms and auto-refreshing via `ContentObserver`.
- **Background Playback**: Runs `ExoPlayer` strictly inside `PlaybackService` (`MediaSessionService`) with media notification and lock-screen controls, audio focus handling, wake lock, and automatic pause on headphone unplug.
- **Persistent Mini Player & Now Playing Screen**: Docked `MiniPlayer` with local album art (`Coil 3` + custom local `LocalAlbumArtFetcher` using `ContentResolver.loadThumbnail` on API 29+ and legacy/embedded fallback on API 26–28) and full `NowPlayingScreen` featuring non-jumping seek scrubbing, buffering/error status, landscape layout, shuffle, and repeat (`off` -> `all` -> `one`).
- **Folder Grouping & Folder Playback**: Default **Folders** tab groups device songs by folder (API 29+ `RELATIVE_PATH` / API 26–28 `DATA`) with cover art, parent path subtitles, search by folder/path/song/artist, and a playlist-style **Folder Detail** screen (`Shuffle Play`, `Play`, in-folder search).
- **Instant Search**: Case-insensitive search by song title or artist across Folders, Songs, and Folder Detail.
- **Playlists (Room)**: Create, rename, and delete playlists; searchable multi-select song picker (**no duplicates allowed**, enforced via `UNIQUE(playlistId, songId)`); remove songs; drag-and-drop handle reordering; and one-tap **Shuffle Play**.
- **Queue Persistence & Resumption (DataStore)**: Saves queue order, current track index, seek position, shuffle, and repeat mode. After app restart or force stop, the last state is restored **paused** (skipping deleted MediaStore tracks gracefully) and exposed via Media3 `onPlaybackResumption`.
- **Strictly Offline**: No accounts, streaming, ads, analytics, tag editing, equalizer, or `android.permission.INTERNET`.

## Architecture

Single-module (`:app`), single-Activity (`MainActivity`) MVVM architecture with manual DI (`AppContainer`) and unidirectional data flow (`StateFlow` up, events down):

```text
app/src/main/java/com/player/quartet/
  App.kt, AppContainer.kt, MainActivity.kt
  data/
    model/       Song.kt, Playlist.kt, AudioFolder.kt
    media/       MediaStoreDataSource.kt, LocalAlbumArtFetcher.kt
    db/          AppDatabase.kt, Entities.kt, PlaylistDao.kt
    repo/        MusicRepository.kt, PlaylistRepository.kt, SettingsRepository.kt
  playback/      PlaybackService.kt, PlayerController.kt, PlayerState.kt,
                 MediaItemMapper.kt, QueuePersistenceHelper.kt
  ui/
    theme/       Color.kt, Theme.kt, Type.kt
    nav/         Routes.kt, AppNavHost.kt
    permission/  PermissionScreen.kt
    folder/      FolderScreen.kt, FolderViewModel.kt
    library/     LibraryScreen.kt, LibraryFoldersTab.kt, LibrarySongsTab.kt,
                 LibraryPlaylistsTab.kt, LibraryViewModel.kt
    nowplaying/  NowPlayingScreen.kt, NowPlayingControls.kt, NowPlayingViewModel.kt
    playlist/    PlaylistScreen.kt, PlaylistViewModel.kt, AddSongsDialog.kt,
                 ReorderableSongList.kt
    components/  AlbumArt.kt, MiniPlayer.kt, SongRow.kt, EmptyErrorLoading.kt
```

## Key Libraries

| Layer | Dependency |
| :--- | :--- |
| UI & Navigation | Jetpack Compose (BOM `2026.02.01`), Material 3, `material-icons-extended`, `navigation-compose:2.10.2` |
| Playback | `media3-exoplayer:1.11.2`, `media3-session:1.11.2` |
| Album Art | `coil-compose:3.3.0` (local URIs only; no network fetcher) |
| Database | `room-runtime:2.8.5`, `room-ktx:2.8.5` with KSP `2.3.16` |
| Persistence | `datastore-preferences:1.2.1` |
| Async & Testing | `kotlinx-coroutines-android:1.11.0`, `kotlinx-coroutines-test:1.11.0`, JUnit 4 |

## Build, Test & Verify (Windows PowerShell)

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\Programs\Android Studio\jbr"

# Clean build and run unit tests
.\gradlew.bat clean assembleDebug test

# Confirm merged manifest contains zero INTERNET permissions (expected: empty)
Select-String -Path "app\build\intermediates\merged_manifests\debug\processDebugManifest\AndroidManifest.xml" -Pattern "INTERNET"

# Optional: install debug APK to an attached device or emulator
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

## SDK & Requirements

- `minSdk = 26` (Android 8.0)
- `compileSdk = 37`, `targetSdk = 37`
- Audio permissions: `READ_MEDIA_AUDIO` (Android 13+) or `READ_EXTERNAL_STORAGE` (Android 8.0–12L)
- Package / `applicationId`: `com.player.quartet`
