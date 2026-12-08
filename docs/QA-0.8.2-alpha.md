# Visual QA checklist: 0.8.2-alpha

No screen of 0.8.2-alpha has been rendered yet. Check each item on a real phone (Poco X5 Pro, Android 14)
and note pass / fail with a screenshot for every fail. Don't promote this build to stable until every section
passes on a real device.

Before you start: install over 0.8.1-alpha (don't uninstall), open ReGx, play any song.

## 0. Install and launch
- [ ] The APK installs over 0.8.1-alpha without "App not installed".
- [ ] ReGx opens to Home without crashing. Your library, downloads and theme are still there.
- [ ] Settings › Setup and about shows **ReGx 0.8.2-alpha**.

## 1. Home and Quick picks
- [ ] Shortcut grid: Liked songs first, then your playlists and saved albums (YouTube Music playlists if signed in).
      No phone folders ("WhatsApp Audio") and no recently played channels.
- [ ] Shortcut titles: long names cut with "…", never overlapping the cover.
- [ ] Section titles have plain-text links on the right ("History", "Play all"), not pills.
- [ ] Quick picks: the subtitle reads "Based on …" under the title, in normal grey text (not capitals).
- [ ] Quick picks covers line up with the left edge of the "Quick picks" title.
- [ ] Swipe Quick picks sideways: it settles on a whole page every time; a slice of the next page shows on the right.
- [ ] Only five sections appear, then **Show more**; Show more reveals the rest; Show less hides them again.
- [ ] The playing song shows the moving bars on its cover in Recently played and Quick picks.
- [ ] Turn on airplane mode: the "You're offline" card appears with Play downloads / Phone music.

## 2. Library and empty states
- [ ] Top: "Your Library" with no logo bubble; filter chips Playlists, Albums, Downloaded, Local.
- [ ] Tapping a selected chip again (or Back) returns to everything.
- [ ] The 2×2 grid: Liked Songs in solid accent; Downloads, On this phone and History in a soft tint.
- [ ] With no playlists: "No playlists yet", a one-line explanation, **New playlist** and **Import from Spotify**.
      Both buttons open the right screen.
- [ ] Signed out with an empty library: one-line sign-in note; it disappears once you have a playlist.
- [ ] Downloaded tab: progress bars while downloading; "waiting for Wi-Fi" when Wi-Fi only is on and you're on data.
- [ ] Local tab: asks for permission once; Rescan works; songs show the phone icon.
- [ ] List and grid views; Recents and Alphabetical sorting.

## 3. Now Playing
- [ ] Opens from the mini player; swipe down closes it.
- [ ] The top label reads "Playing from …", "Playing offline" (downloaded song) or "Playing from your phone".
- [ ] Tapping the artist name opens the artist page.
- [ ] Lyrics: synced lines highlight word by word; the expand button opens full-screen lyrics; Back closes it.
- [ ] Long-press a lyric line: the share sheet opens with an image card.
- [ ] "Next" appears beside the queue button only in the last 20 seconds of a song, and opens the queue.
- [ ] ⋯ menu: Go to artist, Go to album, Start radio, Add to playlist, Download, and one "Sleep timer" entry
      that opens a picker (15 / 30 / 45 / 60 min, Turn off).
- [ ] Seek bar, play/pause, previous/next, shuffle and repeat all respond.
- [ ] Each player layout (Studio › Now Playing): Lyrics first, Classic, Immersive, Minimal.

## 4. Search results
- [ ] Browse all: flat-colour genre tiles, bold title, a small complete icon in the corner (not cropped).
- [ ] Type a search: results appear; "Downloaded & on this phone" matches come first when you have them.
- [ ] Recent searches line reads in normal case (not capitals).
- [ ] Song rows: title, artist, duration; the ⋯ button is easy to hit.
- [ ] No results / no connection: a clear message with Retry.

## 5. Album and playlist pages
- [ ] Header: cover, title, artist, a metadata line in normal case ("Playlist · 24 songs · 1:32:10").
- [ ] Title and header colour stay readable on a very bright cover and on a very dark one.
- [ ] Download-all arrow: progress ring while downloading, filled badge when done, confirm before removing.
- [ ] Save heart, shuffle and play work.
- [ ] Artist page: photo header, Top songs, albums/singles shelves, "Fans might also like" opens other artists.
- [ ] Spotify import: progress "Finding songs… n of N", ticks and dashes per song, Save playlist opens it.

## 6. Settings and Studio
- [ ] Settings: Studio banner (flat colour), then five categories with one-line summaries.
- [ ] Each category opens its own page; Back returns to the list.
- [ ] Section titles are plain semibold text (not accent capitals).
- [ ] Playback and sound: crossfade slider, equalizer, "Bass and loudness boost" button opens the sliders.
- [ ] Studio categories show the essentials; "Show all options" reveals the rest; "Show fewer options" hides them.
- [ ] Studio group titles are plain semibold text; colour hex codes still in the monospaced font.
- [ ] Themes page: Save current, Import and a ⋯ menu (Paste theme code, Export, Copy as code).
- [ ] Run setup: all pages swipe; options apply as you tap; Back from Sign in / Spotify / Phone music returns to the setup.

## 7. Dark and light themes
Check sections 1 to 6 quickly in **ReGx** (dark), **iOS Glass**, **iOS Glass Light** and **Paper** (light).
- [ ] Dim text (durations, track numbers, hints) is readable in each.
- [ ] Status-bar icons are visible on every screen, including the player on light themes.
- [ ] iOS Glass: glass only on the tab bar and mini player; cards stay solid; a light rim on the glass edge.
- [ ] No leftover blue-to-purple gradients anywhere.

## 8. Accessibility and font scaling
- [ ] Phone Settings › Display › Font size at the largest: titles, song rows, mini player and tab bar still fit;
      text is cut with "…" rather than overlapping.
- [ ] Display size at the largest: the same screens still work.
- [ ] TalkBack on: the tab bar, mini player buttons, ⋯ on a song ("More options for *song*"), like, play/pause and
      the download arrow are all announced with a name.
- [ ] Every button you tap is comfortable to hit with a thumb (nothing smaller than the ⋯ button).
- [ ] Phone Settings › Accessibility › Remove animations on: the app still works, nothing stuck mid-animation.
- [ ] The playing song is marked by both colour and the moving bars (not colour alone).
