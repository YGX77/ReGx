# ReGx

A native Android music player for **the music on your phone**, **YouTube Music**, and the **Internet Archive's**
free audio collections (live concerts, netlabels, 78 rpm records and more), with a lyrics-first player.

Design: [ReGx — Music player (Figma)](https://www.figma.com/design/W5jcX945eQTgQaylxCCQ5u)

## Features

- **Three sources:**
  - Local files, read through MediaStore.
  - YouTube Music via [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor): songs, albums, playlists and a trending shelf. Streams are resolved only when playback starts, then cached. It can be turned off in Settings.
  - archive.org: search, browsable shelves, and any audio item.
- **Background playback:** Media3 / ExoPlayer in a `MediaSessionService`: media notification, lock screen, headset controls, audio focus.
- **Streaming cache:** a 512 MB disk cache, so replaying Archive tracks doesn't download them again.
- **Lyrics-first player:** synced lyrics from [LRCLIB](https://lrclib.net), shown in big bold type over the blurred cover.
  - The current line fills in word by word, using enhanced-LRC word timings when available and interpolated otherwise.
  - Lines further from the current one fade and blur. Tap a line to jump to it.
  - Falls back to a large cover when a song has no synced lyrics.
- **Library:** liked songs, playlists (create, rename, delete, add, remove), saved albums, history.
- **Queue:** play next, add to queue, shuffle, repeat one/all, sleep timer.
- **Gestures:**
  - Mini player: swipe left or right to skip, swipe up to open the player.
  - Player: swipe down to close, swipe the header sideways to skip.
  - Track rows: swipe right to play next, long-press for more options.
- **Look:** dark by default (light/system in Settings), Inter + Geist Mono, a #6d6fe3 accent, and a frosted bottom bar (Haze).

## Code map

| Package | What it does |
|---|---|
| `source/archive` | `ArchiveApi` (OkHttp) and `ArchiveParser` (pure parsing of search and metadata JSON, picking one audio file per track) |
| `source/local` | `LocalSource`, which reads MediaStore |
| `source/youtube` | `YouTubeMusic` (NewPipe Extractor search, playlists, stream resolving) and `NewPipeDownloader` |
| `lyrics` | `LrcLibApi` and `LrcParser` (LRC and enhanced LRC, active line, word timing) |
| `data` | Room database (`ReGxDatabase`), `LibraryRepository`, DataStore `SettingsRepository` |
| `playback` | `PlaybackService` (ExoPlayer + MediaSession + cache), `YouTubeDataSource` (fetches YouTube streams the way NewPipe's player does) and `PlayerConnection` (the MediaController exposed as a `StateFlow`) |
| `ui` | Compose screens, components, theme tokens matching the Figma variables, and a small per-tab navigator |

See [BUILD.md](BUILD.md) to build and install.

Bundled fonts: Inter and Geist Mono, both under the SIL Open Font License 1.1 (see [licenses/](licenses)).

ReGx is not affiliated with YouTube/Google, the Internet Archive or LRCLIB. YouTube Music support is unofficial,
goes against YouTube's terms of service, and may break when YouTube changes. Updating NewPipe Extractor usually fixes it.
