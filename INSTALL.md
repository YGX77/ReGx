# Installing ReGx

ReGx is an Android app (Android 10 or newer). It isn't on the Play Store; install the APK from GitHub.

## On your phone

1. Open the release page on GitHub (Releases › the newest one) and download `ReGx-0.7.0-alpha.apk`.
2. Open the downloaded file. If Android asks, allow your browser or file manager to **install unknown apps**
   (Settings › Apps › Special app access › Install unknown apps).
3. Tap **Install**. If you have an earlier ReGx alpha, this updates it and keeps your library, downloads and themes.
   Don't uninstall the old version first: uninstalling deletes your downloads and local playlists.
4. Google Play Protect may warn that the app is unknown, because it's signed with a development key.
   Choose **Install anyway** only if you got the APK from the official ReGx GitHub releases.

## After installing

- **Notifications:** allow them, so playback and download controls appear.
- **Xiaomi, Poco and Redmi phones:** in ReGx, open Settings › Reliability and turn off battery optimisation for
  ReGx, or MIUI/HyperOS may stop background playback.
- **Music on your phone:** Library › Local asks for permission to read audio files the first time.
- **YouTube Music account (optional):** Settings › YouTube Music account › Sign in.
- **Widget:** long-press your home screen › Widgets › ReGx.
- **Android Auto:** Android Auto only shows apps from the Play Store unless you turn on *Unknown sources* in
  Android Auto's developer settings. Open Android Auto's settings, tap *Version* 10 times to unlock developer
  settings, then turn on *Unknown sources*.

## From a computer (adb)

With USB debugging on and the phone connected:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r ReGx-0.7.0-alpha.apk
```

## Checking the file

The release notes list the APK's SHA-256. On Windows:

```powershell
Get-FileHash .\ReGx-0.7.0-alpha.apk -Algorithm SHA256
```
