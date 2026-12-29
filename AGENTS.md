# AGENTS.md — Offline Android MP3 Player (Quartet)

You are a coding agent building an offline Android MP3 player. Every CLI session MUST read `AGENTS.md`, `PLANS.md`, and `PROGRESS.md` in full before making changes.

## 1. Mandatory Working Rules

- **Phase-gated workflow**: Work on **one phase** and **one task at a time, in order**. Do not skip ahead.
- **End-of-phase stop gate**: After completing a phase:
  1. Run `.\gradlew.bat assembleDebug` (and `.\gradlew.bat test` when tests exist).
  2. Fix all build/test errors.
  3. Verify the merged manifest does **not** contain `android.permission.INTERNET`.
  4. Update `PROGRESS.md`.
  5. **STOP** and report what was done and how to test it. Wait for user approval before starting the next phase.
- **Windows host**: Always invoke `.\gradlew.bat`, never `./gradlew`.
- **No guessing versions or APIs**: Verify every dependency version against Google Maven (`dl.google.com/android/repository`) or Maven Central `maven-metadata.xml` and check official AndroidX docs. If you cannot verify, ask the user.
- **Strict dependency scope**: Do **not** add any dependency outside Section 2 of `PLANS.md` without asking the user first (for playback/UI icons, use vector drawables in `app/src/main/res/drawable/` unless the user approves an icon library).
- **Verify before claiming**: Never claim code compiles or works unless you built or tested it.
- **Small files**: Keep source and documentation files small (**aim under 200 lines**).
- **Atomic git commits**: Commit to git after each completed task. Stage specific files only (never `git add -A` blindly—untracked `.idea/` files may exist). Keep commits local unless the user asks to push.

## 2. Local Windows Environment & Commands

`JAVA_HOME` and `adb` are installed locally but not on the default Windows `PATH`. Use these exact paths in PowerShell / CMD sessions:

### PowerShell Build & Test
```powershell
$env:JAVA_HOME = "C:\Users\Anurgah\AppData\Local\Programs\Android Studio\jbr"
.\gradlew.bat assembleDebug
.\gradlew.bat test
```
*(Fallback JDKs available under `C:\Users\Anurgah\.jdks\`: `jbr-21.0.11`, `jbr-25.0.4.1`, `jbr-17.0.14`.)*

### Android SDK & ADB
- SDK path (configured in `local.properties`): `C:\Users\Anurgah\AppData\Local\Android\Sdk`
- Installed platforms: `android-34`, `android-35`, `android-37.0` (`minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`)
- ADB binary:
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

### Merged Manifest Check (No `INTERNET` Permission)
Run after any dependency or manifest change:
```powershell
Select-String -Path "app\build\intermediates\merged_manifests\debug\processDebugManifest\AndroidManifest.xml" -Pattern "INTERNET"
```
Expected output: **empty** (zero matches). Note: Coil 2/3 network artifacts can pull in network permissions if misconfigured—only use local URI loading without network fetchers, and always check the merged manifest.

## 3. Architecture & Product Invariants

- **Strictly offline**: No `INTERNET` permission. No streaming, accounts, cloud sync, ads, analytics, tag editing, or equalizer.
- **Single module, single Activity**: `:app` module, `MainActivity`, MVVM with unidirectional data flow (`UiState` via `StateFlow` up, events down).
- **Manual DI only**: One `AppContainer` class instantiated in `App : Application()`. No Hilt/Dagger/Koin.
- **Playback isolation**:
  - `ExoPlayer` lives **ONLY** inside `PlaybackService` (`MediaSessionService`).
  - UI and ViewModels **never** touch `ExoPlayer`; they interact exclusively via `PlayerController` (wrapping Media3 `MediaController`).
  - Composables hold **zero** business logic.
  - The player is the **single source of truth** for playback state.
- **MediaStore vs. Room**:
  - Audio metadata lives in Android `MediaStore` (queried on `Dispatchers.IO`, observed with `ContentObserver`). Songs are **never** copied into Room.
  - Room stores **playlists only** (`playlists` and `playlist_songs` referencing MediaStore `songId`). Missing/changed IDs after a rescan must be skipped gracefully without crashing.

## 4. Package Convention

The repository was initialized with namespace and applicationId `com.player.quartet` (app name **Quartet**). Keep `com.player.quartet` as the root package (matching the subpackage structure in `PLANS.md`: `data/`, `playback/`, `ui/`) unless the user explicitly asks to rename it to `com.example.mp3player`.

## 5. Resuming a CLI Session

1. Read `PROGRESS.md` to see the current phase, completed tasks, and any open questions.
2. Check `git status` and `git log -n 5 --oneline`.
3. If the previous phase reached its **STOP / Wait for approval** gate, confirm approval with the user before starting the next phase.
