# Building ReGx

Same toolchain as Pocket Browser (see `../BUILD.md`): JDK 21, Android SDK platform android-37.1,
build-tools 36.0.0, Gradle 9.7.0 (wrapper included), AGP 9.5.3, Kotlin 2.4.21.
`local.properties` must point at the SDK.

Run these from `D:\away\tune`.

## Build

```powershell
.\gradlew.bat :app:assembleDebug
```

```powershell
.\gradlew.bat :app:assembleRelease
```

- `app/build/outputs/apk/debug/app-debug.apk`: installs as `com.regx.app.debug`, next to the release build.
- `app/build/outputs/apk/release/app-release.apk`: R8-minified, about 8.8 MB. Without a `keystore.properties`
  file it is signed with the debug key, which is fine for testing but not for distribution.
  Release signing works the same way as in Pocket Browser's BUILD.md.

## Tests

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

These cover theme JSON (round trip, partial/unknown/out-of-range input, presets keeping your layout), the queue
store, the LRC parser, the YouTube helpers (video ids, thumbnails, audio choice, cache keys), the YouTube Music
parser, and Spotify links, embed pages and song matching.

Live checks run only with `REGX_LIVE=1`:
- `YouTubeLiveCheck`: search, album, stream resolving and fetching.
- `InnerTubeLiveCheck`: YouTube Music home, a playlist, an album and artist pages, signed out.
- `YouTubeBenchmark`: resolve and first-byte timings (cold, warm, median and 90th percentile).
- `SpotifyImportTest.liveImport`: reads a public Spotify playlist and matches it on YouTube Music.

```powershell
$env:REGX_LIVE = '1'; .\gradlew.bat :app:testDebugUnitTest
```

Lint: `.\gradlew.bat :app:lintRelease` (0 errors as of 0.6.0-alpha).

## Install on a phone

Turn on USB debugging (Settings › About phone › tap *Build number* 7 times, then Developer options),
connect the phone, then run:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\release\app-release.apk
```

ReGx asks for permission to read audio files only when you open Library › Local. Downloads are kept in
the app's own storage and need no permission. On Xiaomi phones, turn off battery
optimisation for ReGx (Settings › Reliability in the app has a shortcut) so background playback isn't stopped.
