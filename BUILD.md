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
- `app/build/outputs/apk/release/app-release.apk`: R8-minified, about 8.5 MB. Without a `keystore.properties`
  file it is signed with the debug key, which is fine for testing but not for distribution.
  Release signing works the same way as in Pocket Browser's BUILD.md.

## Tests

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

These cover theme JSON (round trip, partial/unknown/out-of-range input, presets), the queue store, the LRC parser (timestamps, enhanced word timings, active line) and the
YouTube helpers (video ids, thumbnails, audio choice).

`InnerTubeLiveCheck` checks the YouTube Music API parser against the real site (home, a playlist, an album), signed out.
`YouTubeLiveCheck` talks to the real YouTube (search, album, stream resolving and fetching) and only runs when asked:

```powershell
$env:REGX_LIVE = '1'; .\gradlew.bat :app:testDebugUnitTest --tests com.regx.YouTubeLiveCheck
```

## Install on a phone

Turn on USB debugging (Settings › About phone › tap *Build number* 7 times, then Developer options),
connect the phone, then run:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\release\app-release.apk
```

ReGx asks for permission to read audio files only when you open Library › Local. Downloads are kept in
the app's own storage and need no permission. On Xiaomi phones, turn off battery
optimisation for ReGx (Settings › Reliability in the app has a shortcut) so background playback isn't stopped.
