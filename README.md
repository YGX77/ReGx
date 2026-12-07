# ReGx

A native Android **YouTube Music** player (plus the music files on your phone) with a lyrics-first player, a Spotify-style look with its own
personality, and a **Customization Studio** where almost every visual detail can be changed.

Design: [ReGx — Music player (Figma)](https://www.figma.com/design/W5jcX945eQTgQaylxCCQ5u) (the first design; the app has since moved on).

## Features

- **YouTube Music:**
  - Search songs, albums and playlists, plus Browse-all genre pages.
  - Home: shortcuts, recently played, Quick picks (the radio of your last song), "ReGx Mix" cards, trending, your playlists and saved albums.
  - Built on [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) and YouTube Music's own web API.
- **Optional YouTube Music sign-in** (Settings › YouTube Music account):
  - Your playlists and albums appear in Library, your personal shelves in Home ("From your YouTube Music"), and private playlists open.
  - Liked songs sync both ways; songs can be added to your YouTube playlists.
  - You sign in on Google's own page; the session is kept on the phone, encrypted with an Android Keystore key, and only sent to music.youtube.com. Playback stays anonymous.
- **Downloads for offline listening:**
  - Download a song from its ⋮ menu, or a whole album or playlist with the arrow on its page.
  - Saved inside ReGx at the best quality, kept until you remove them, and played with no connection. Library › Downloaded lists them; Settings › Downloads shows the space used and has a Wi-Fi only switch.
  - "Save to phone as file" copies a downloaded song to Music/ReGx for other apps.
- **Import from Spotify:** paste a public Spotify playlist or album link (Library › + › Import from Spotify), or share it from the Spotify app to ReGx. Each song is matched on YouTube Music (title, artists and length) and saved as a ReGx playlist, optionally also to your YouTube Music account. No Spotify account or key is needed; Spotify shares up to 100 songs of a playlist this way.
- **Artist pages:** top songs, albums, singles, videos, playlists and "Fans might also like", with Play, Shuffle and artist radio. Tap an artist's name in the player, or use "Go to artist" in any song menu.
- **Crossfade** (Settings › Sound, 0–12 s): songs overlap and fade into each other.
- **Sound:** the phone's equalizer presets, bass boost and loudness boost (Settings › Sound).
- **Home-screen widget** with the cover, title and previous / play-pause / next, and **Android Auto** (browse Recently played, Liked songs, Downloads, Playlists and phone music from the car).
- **Lyrics:** a full-screen lyrics view, and long-press any line to share it as an image card.
- **Music on your phone:** Library › Local plays the audio files stored on the phone (asks for permission the first time), and search finds them alongside your downloads.
- **Fast playback:**
  - Finding a song's audio link takes a median of about 0.12–0.16 s (about 0.45 s for the first song after launch), measured from a PC over home broadband with the live benchmark (`YouTubeBenchmark`). It's faster because the metadata calls NewPipe makes aren't needed for audio, and YouTube's visitor ID is reused instead of fetched twice per song. Phone timings show in Settings › Playback diagnostics.
  - Resolving starts the moment you tap, in parallel with handing the queue to the player.
  - Songs already cached, prefetched or downloaded start straight from storage, with no YouTube request at all.
  - Seamless song changes: while a song plays, the next two are resolved and the whole next song is downloaded in the background (just its first 512 KB on Data saver), and the player buffers up to 5 minutes ahead, so it starts loading the next song before the current one ends.
  - A 512 MB audio cache, start after 1 s of buffer, and per-play timings in Settings › Playback diagnostics.
- **Reliable:**
  - Background playback through a Media3 `MediaSessionService`.
  - The queue and position are restored after a restart.
  - Expired YouTube links are refreshed automatically, with retries and backoff.
  - A shortcut to the phone's battery-optimisation settings.
- **Autoplay radio:** when the queue ends, playback continues with the song's YouTube Music mix. Start radio is also in every song menu.
- **Lyrics-first player:**
  - Synced lyrics from [LRCLIB](https://lrclib.net), with the current line filling in word by word and a glow.
  - Four player layouts, four backgrounds, three seek-bar styles.
- **Setup on first launch:** a welcome and seven pages of choices (look, accent colour, player layout and cover shape, mini player and tab labels, Home layout, sound and crossfade, motion and glass), each option drawn as a small preview in your colours and applied as you tap; then sign in, import from Spotify or open phone music. Run it again from Settings › Setup.
- **Customization Studio:** 8 categories with live previews.
  - **Appearance:** dark, OLED, AMOLED, light or custom; HEX accent; artwork colours; gradients; corner roundness.
  - **Glass & blur:** set per surface.
  - **Home:** drag to reorder sections, hide them, choose card layout and artwork size.
  - **Mini-player:** layouts, artwork, buttons, progress style, colour, size.
  - **Now Playing**, **Navigation** (reorder, hide, icons, labels, indicators), **Animations** (intensity, speed, each animation on or off) and **Typography** (6 fonts, size, weight, letter spacing).
  - **Themes:** 12 presets, including iPhone-style iOS Glass (dark and light), which change the look and keep your layout, saved themes, export/import as JSON files or pasted text, reset per section or everything.
  - **Performance mode:** turns off blur and motion.
- **Library:** liked songs, playlists, saved albums, downloads, phone music and history. Swipe a song to play it next, long-press or use ⋮ for more.

## Code map

| Package | What it does |
|---|---|
| `source/youtube` | `YouTubeMusic` (NewPipe Extractor search, playlists, stream resolving), `NewPipeDownloader`, and `InnerTube` (YouTube Music's web API: account library, home, likes, album pages) |
| `account` | `YouTubeAccount` (sign-in state, library cache, likes sync) and `CookieVault` (Keystore-encrypted session) |
| `lyrics` | `LrcLibApi` and `LrcParser` (LRC and enhanced LRC, active line, word timing) |
| `customization` | `ThemeConfig` (every Studio setting, versioned JSON), presets, `CustomizationRepository` |
| `data` | Room database (`ReGxDatabase`), `LibraryRepository`, DataStore `SettingsRepository` |
| `source/spotify` | `SpotifyReader` (public playlist/album from its embed page), `SpotifyLinks`, `TrackMatcher` (finds the same recording on YouTube Music) |
| `source/local` | `LocalSource` (music files on the phone, from MediaStore) |
| `playback` | `PlaybackService` (ExoPlayer + MediaLibrarySession for Android Auto; downloads → audio cache → YouTube), `Crossfader`, `AudioEffects`, `PlayerWidget`, `LibraryBrowser`, `YouTubeDataSource` (resolves and fetches YouTube streams the way NewPipe's player does), `Downloads` (Media3 DownloadManager and its service) and `PlayerConnection` (the MediaController exposed as a `StateFlow`) |
| `ui` | Compose screens, components, theme tokens matching the Figma variables, and a small per-tab navigator |

See [INSTALL.md](INSTALL.md) to install, [BUILD.md](BUILD.md) to build, [CHANGELOG.md](CHANGELOG.md) for what changed and [KNOWN_ISSUES.md](KNOWN_ISSUES.md) for current limits.

Bundled fonts: Inter, Geist Mono, Manrope, Outfit, Plus Jakarta Sans and Space Grotesk, all under the SIL Open Font License 1.1 (see [licenses/](licenses)).

ReGx is not affiliated with YouTube/Google or LRCLIB. YouTube Music support is unofficial,
goes against YouTube's terms of service, and may break when YouTube changes. Updating NewPipe Extractor usually fixes it.
