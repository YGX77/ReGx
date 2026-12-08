# Changelog

## 0.9.0-alpha: redesign of Home, Settings and Library
- **New default look, ReGx Cinema:** deep purple-black backgrounds, a violet accent (#8B5CF6) and rounder corners.
  Installs from earlier versions switch to it once (your layout choices are kept); the old look is the
  "ReGx Classic" preset in Studio › Themes.
- **Home:** the ReGx wordmark with Search and Settings; a greeting card that continues where you left off; "Your music"
  as tall poster cards (Liked Songs, your playlists, saved albums, mixes) with song counts; Recently played as
  square cards with "See all"; Quick picks as a vertical list with Play all and an add-to-queue button on each song.
- **Settings:** a back arrow, title and search (filters every setting); the Studio banner; compact rows in three
  groups: Account and playback (account, playback and sound, downloads, reliability, setup and about),
  Appearance (theme, accent colour and font size, each opening the right Studio page) and Other (clear cache, with
  the space it frees).
- **Library:** title and +; category chips; a search field and a sort and view menu (recently added or A–Z, grid or
  list); Liked Songs, Downloads, On this phone and History as four equal tiles with counts; every playlist and album
  in a two-column grid with a count heading. Search also filters the Downloaded and Local tabs.
- **Mini player:** a floating card with previous, play/pause and next, and an accent progress line.
- **Tab bar:** labels on every tab; the selected tab sits in a tinted capsule with its label.
- "See all" links have a chevron.

## 0.8.2-alpha
- **Labels without the template look:** small metadata ("Playlist · 24 songs", "Recent searches", "Next") is
  sentence case in the UI font instead of forced capitals in a monospaced face. Mono stays only for durations and
  colour codes. Settings and Studio section titles are plain semibold text instead of accent capitals.
- **Readable dim text:** the dimmest grey now meets the 4.5:1 small-text contrast minimum (dark 3.9:1 → 5.7:1,
  light 2.7:1 → 5.0:1). Affects durations, track numbers and hints.
- The ⋯ button on song rows is 44 dp (was 36 dp) and says which song it's for to screen readers.
- **Quick picks** snap to whole pages: covers line up with the section title and a slice of the next page peeks in,
  instead of stopping wherever the swipe ended.
- Section subtitles ("Based on …") are a quiet line under the title instead of a monospaced capitals eyebrow.
- **Empty Library** says what will appear there and offers New playlist and Import from Spotify.
- New installs show the selected tab's label in the tab bar (existing settings are kept).
- **Home shortcuts show your online playlists:** Liked songs, then your YouTube Music playlists (when signed in),
  your ReGx playlists, saved albums and your YouTube Music albums. Mixes of artists you play fill any space left.
  Recently played albums, channels and phone folders (like "WhatsApp Audio") no longer appear there.

## 0.8.1-alpha
- **Less generic look:** no more blue-to-purple gradients. Placeholder tiles and the Studio banner are flat colour,
  and only Liked Songs uses the solid accent; Downloads, On this phone and History use a soft tint.
- The ReGx logo bubble no longer sits next to the Home and Library titles (the Studio is first in Settings).
- Section actions ("History", "Play all") are plain text links instead of tinted pills.
- Browse-all genre tiles are one flat colour with a small icon, instead of gradients with large cropped icons.
- Shorter sign-in note in Library.

## 0.8.0-alpha (alpha 8)
- **iOS Glass and iOS Glass Light themes:** iPhone-style, built to Apple's Liquid Glass rules. Frosted glass is
  only on the tab bar and the floating capsule mini player (content stays solid), with a regular blur, no tint,
  and a light rim. The song's artwork colours the background, system blue marks only the selected tab and
  primary actions, tab labels are always shown, corners are large and covers are squircles, and type is set tight
  with no monospaced metadata.
- **Light rim** option for glass (Studio › Glass): the edge catches light along the top.
- Presets now also set the cover shape.
- **Calmer UI** (less on screen at once; the rest is one tap away):
  - Settings is a short list of categories (account, playback and sound, downloads, reliability, setup and
    about), each with a one-line summary, opening its own page. Bass and loudness boost sit behind a button.
  - Customization Studio categories show the essentials first; "Show all options" reveals the fine-tuning.
    Theme actions are two buttons plus a ⋯ menu instead of five buttons.
  - Home shows five sections, then "Show more"; your YouTube Music shelves are limited to three.
  - Library's pinned collections are a compact 2×2 grid; the sign-in nudge only shows when the library is empty.
  - Song menus are grouped (play · keep · go to) with dividers.
  - Now Playing: "Next" appears only in the last 20 seconds of a song; the four sleep-timer menu entries are one
    entry with a picker; the full-screen lyrics button is quieter.
- **Fixed:** opening sign-in, Spotify import or phone music from the setup's last page, then pressing Back, went
  to Home. It now returns to the setup.

## 0.7.0-alpha (alpha 7)
- **Setup pages:** on first launch (and from Settings › Setup), a welcome and seven pages of visual choices:
  theme preset, accent colour, player layout and cover shape, mini player and tab labels, Home layout and greeting,
  audio quality, crossfade and autoplay, animations, glass and performance mode. Each option is a small drawing in
  your colours, and choices apply as you tap. The last page offers YouTube Music sign-in, Spotify import and phone
  music. Updating from an earlier alpha shows the setup once, starting from your current settings.

## 0.6.0-alpha (alpha 6)

Compared with alpha 5. Version numbers start here: `versionName` 0.6.0-alpha, `versionCode` 6
(alpha 1 to 5 were all 0.1.0 / 1). It installs over alpha 5 and keeps your library, downloads and themes.

### New
- **Import from Spotify:** paste a public Spotify playlist or album link (Library › + › Import from Spotify),
  or share it from the Spotify app to ReGx. Each song is matched on YouTube Music by title, artists and length,
  and live, remix and sped-up versions are rejected. The result is saved as a ReGx playlist and, if you're
  signed in, optionally to your YouTube Music account too. No Spotify account or key is needed; Spotify only
  shares the first 100 songs of a playlist this way.
- **Artist pages:** top songs, albums, singles, videos, playlists and "Fans might also like", with Play, Shuffle
  and artist radio. Open one from "Go to artist" in any song menu, or tap the artist's name in the player.
- **Crossfade:** 0–12 s, in Settings › Sound. Songs overlap with an equal-power fade.
- **Sound:** the phone's equalizer presets, bass boost and loudness boost (Settings › Sound).
- **Home-screen widget:** cover, title, artist and previous / play-pause / next. Play continues your saved queue
  even when ReGx isn't running.
- **Android Auto:** browse Recently played, Liked songs, Downloads, Playlists and On this phone from the car,
  plus voice search ("play … on ReGx", also from Google Assistant).
- **Lyrics:** a full-screen view (the expand button on the lyrics), and long-press any line to share it as an
  image card.
- **Downloads:** a "Download on Wi-Fi only" switch (Library shows "waiting for Wi-Fi"), and "Save to phone as
  file", which copies a downloaded song to Music/ReGx for other apps.
- **Themes:** two new presets, Ocean and Rosé (10 in all).

### Fixed
- **Presets wiped your layout:** they now change only the look (colours, glass, fonts, player and bar styles).
  Your Home sections, tabs, mini-player buttons, player layout, lyrics size and animations stay as they are.
- **Glass tint stayed indigo** after you changed the accent colour. It now follows the accent; you can still pick
  your own tint in Studio › Glass.
- **Text over artwork colours was hard to read:** the background gradient and album headers are now toned down,
  so a bright cover on a dark theme, or a dark cover on the light theme, no longer hides the text.
- **Status-bar icons were invisible** on the light theme while the (always dark) player was open.

### Fixed during the release audit
- **Possible crash:** pressing play on the widget, a headset or the system media controls while ReGx wasn't
  running could crash the playback service. Playback resumption is now handled: it continues the saved queue.
- **Privacy:** any app on the phone could browse your library (history, likes) through the new Android Auto
  support. Browsing is now limited to ReGx, the system and the car and assistant apps.
- **Queue replaced:** after browsing a folder in Android Auto, tapping a single song in ReGx could replace the
  queue with that whole folder.
- **Crossfade:** pausing at the moment of the hand-over could leave the incoming song playing while the main
  player was silent. Its timer no longer wakes the phone when crossfade is off or nothing is playing, and the
  hand-over gives up after 4 s if the main player can't catch up.
- **Diagnostics:** crossfade's hidden player no longer adds false entries to Playback diagnostics.
- Lint errors in the new Android Auto and widget code (missing Media3 opt-in, wrong error constants, missing
  voice-search intent filter). Lint now reports 0 errors.
- Sharing text that isn't a Spotify link to ReGx now says what ReGx can import.

### Speed (measured, not estimated)
Live benchmark (`YouTubeBenchmark`), run 3 times from a Windows PC over home broadband, 16 songs per run:
- Finding a song's audio link: median 124–162 ms, 90th percentile 158–213 ms, best case about 100 ms.
- First song after launch (cold start): 428–465 ms.
- First byte of audio after that: median 53–285 ms, 90th percentile 396–879 ms (varies with the network).

These are PC numbers. On a phone, check Settings › Playback diagnostics. Earlier notes said "about 0.1 s"; that
was the best case, not the typical one.

## alpha 5
Downloads for offline listening, phone music (Library › Local), faster starts (visitor ID reuse, resolving at
tap time, cached and downloaded songs need no YouTube request), seamless song changes (whole next song preloaded,
5-minute buffer), separate cache keys for Best and Data saver, Library, Home and Now Playing layout pass.

## alpha 4
Optional YouTube Music sign-in (library, personal Home shelves, two-way likes, add to your YouTube playlists);
artwork shape setting fixed everywhere.

## alpha 3
Spotify-style redesign and the Customization Studio.

## alpha 2
YouTube Music only; playback timings and faster resolving; prefetching; queue restore.

## alpha
First build: phone files and the Internet Archive, lyrics-first player, Room library.
