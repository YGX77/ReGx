# Known issues (0.9.0-alpha)

## Testing
- **0.9.0's redesign of Home, Settings and Library has never been rendered.** It was built from the reference design
  and checked with tests and lint only; spacing, sizes and colours may differ from the reference until it is compared
  on a phone.
- **Not tested on a phone or emulator.** This release was checked with 47 automated tests (including live
  checks against YouTube, YouTube Music and Spotify), Android lint (0 errors), and an inspection of the release
  APK (manifest, permissions, signature, code shrinking). The app itself hasn't been run since alpha 5's features
  were added. Playback, downloads, offline mode, the widget, Android Auto, crossfade and the equalizer need checking
  on a real device.
- **The setup pages (0.7.0), the iOS Glass themes and the calmer layouts (0.8.0) have never been seen on a screen.** Their drawings and layout were built and
  compiled but not viewed, so spacing or sizes may be off on some phones.
- **YouTube Music sign-in has never been tried with a real account.** Google may refuse the in-app sign-in with
  "This browser or app may not be secure".

## Playback
- YouTube Music support is unofficial (NewPipe Extractor and YouTube Music's web API) and can break when YouTube
  changes. YouTube may also rate-limit or ask for a captcha.
- **Crossfade:** at the hand-over the main player jumps to where the incoming song is, which can be audible as a
  short stutter on a slow connection. The position shown also jumps by the fade length. Crossfade is off for
  repeat-one and for songs shorter than three times the fade.
- **Loudness boost** adds the same gain to every song; it doesn't even out volume between songs. YouTube's
  per-song loudness value isn't available through NewPipe Extractor.
- **Equalizer:** presets come from the phone and some phones offer none. Phone-wide effects (Dolby, MIUI sound)
  may override ReGx's.
- Switching between Best and Data saver in the middle of a song applies from the next song.
- Speed figures in the changelog were measured on a PC. Real phone timings are in Settings › Playback diagnostics.

## Downloads
- Downloads live in ReGx's own storage and are deleted if you uninstall ReGx (updating keeps them).
- "Save to phone as file" writes the audio exactly as YouTube serves it (M4A or WebM/Opus), without embedded
  cover art or tags. Some players show the file name instead of the title.

## Spotify import
- Only public playlists and albums. Without an account, Spotify shares the **first 100 songs** of a playlist.
- It relies on Spotify's public embed page, which can change without notice.
- A song may not be found, or rarely a different recording may be picked. Unmatched songs are listed as not found.

## Android Auto and widget
- Android Auto hides sideloaded apps unless *Unknown sources* is on in Android Auto's developer settings.
  Voice search hasn't been tried in a car.
- After ReGx is closed, the widget shows "ReGx · Tap to open" until playback starts again; its play button
  continues the saved queue.

## Other
- The APK is signed with a development (debug) key: fine for testing, and it updates earlier alphas, but it isn't a
  distribution key, so Play Protect may warn.
- ReGx appears in the share sheet for any text. Sharing anything other than a Spotify playlist or album link just
  opens ReGx with a short note.
- Lyrics come from LRCLIB and aren't available for every song.
