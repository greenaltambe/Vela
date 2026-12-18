# Vela: to do

The one list of open work: things to confirm, fixes, features and ideas. Last reviewed 2026-11-30 (after release 0.8.0).

## How to keep it

- One entry per item, under the section that fits, with the next free number (`T61` is next). Numbers are never reused.
- Each entry has **What** (the problem or the idea, enough to start without asking), **Notes** (what is known, measured or decided) where there is something,
  and **Refs** (reports, tasks).
- A finished item is removed from here: the report and `CHANGELOG.md` record it. An item that is built but untested moves to "To confirm".
- Say what was measured and what is only assumed.

## Overview

| ID | Section | Item |
|---|---|---|
| T49 | Fixes | Remove private material from the git history |
| T58 | Fixes | Members-only videos not hidden in the subscription feed |
| T68 | Fixes | Row thumbnails ignore their 168 dp cap in wide windows |
| T72 | Fixes | Cast to a TV does not work |
| T73 | Fixes | Touchpad sideways swipe does not scroll rows on desktop (Linux) |
| T52 | Features | Digital wellbeing menu |
| T51 | To confirm | Android system media players: picture, Next, launcher controls |
| T60 | To confirm | NewPipeExtractor 0.27.1 and yt-dlp 2026.11.23 on Android |
| T59 | To confirm | Mark as watched reaches YouTube's history |
| T53 | To confirm | Digital wellbeing, first version (T53 to T57) on Android |
| T61 | To confirm | Desktop playback survives a failed DNS lookup |
| T62 | To confirm | Sorting for your own playlists and the Library |
| T63 | To confirm | Desktop minimise no longer grows the video first |
| T64 | To confirm | Digital wellbeing, second set: Calm Home, Focus mode, Bedtime, strictness levels |
| T65 | To confirm | List rows: the title starts at the thumbnail's top |
| T66 | To confirm | Description links: video chips, 0:00, hashtags, YouTube's look |
| T67 | To confirm | Chip backgrounds, Calm Home grid, description beside the video |
| T69 | To confirm | "Most popular" playlist sort; Shorts prefetch, keys and one Short per scroll |
| T70 | To confirm | Channel sort with members-only videos; share without time; History search |
| T71 | To confirm | Watched progress bars on every list (related, channel tabs, search row, downloads), kept current |

## Fixes

### T49 · Remove private material from the git history
- **What:** old commits still hold files that should not be public. Rewrite the history without them, force-push the branch and the tags, and check the releases and the in-app update afterwards.
- **Notes:** not started. Which files is in the report below (section 1). Hard to undo: keep a full copy of the repository first. The owner does every push.
- **Refs:** report 46.

### T58 · Members-only videos not hidden in the subscription feed
- **What:** with "Hide members-only videos" on, members-only videos still show in Home's "New from subscriptions" shelf and on the Subscriptions page (owner's report). Make the setting hold everywhere.
- **Notes:** verified by reading the code (2026-12-05), not measured live. The filter itself runs on every Home list (main feed, YouTube's groups, every shelf), so the step is not skipped. The cause is the data: the subscription feed (`FeedService.refresh` → `recentUploads`) comes from the channel RSS feed (`NewPipeExtractor.kt:397`), which carries no members-only mark, so `isMembersOnly` is always false there. The `FeedItem` cache table has no column for it either, so even the Videos-tab fallback (which does set it) loses the flag on reload. Possible fixes: a flag column in `FeedItem` plus marking the RSS entries from the channel's Videos tab or an innertube lookup; check first that the RSS feed really lists members-only uploads (assumed, not measured). "Because you watched", "Channels" and "Interests" use related, channel and search lists that do carry the flag; YouTube's own groups use the innertube badge check, worth a look with a real members-only video while here.
- **Refs:** `feed/FeedSteps.kt` (HideMembersOnly), `feed/FeedService.kt`, `home/HomeSources.kt`, `FeedItem.sq`.

### T68 · Row thumbnails ignore their 168 dp cap in wide windows
- **What:** a horizontal video row (channel Videos tab, search, channel playlists, Related in a narrow window) is meant to have a thumbnail of 36 % of the row, at most 168 dp. In a wide window the thumbnail grows to about 36 % of the window (owner's screenshots of 2026-12-05).
- **Notes:** cause read in the code: `Components.kt` applies `fillMaxWidth(0.36f)` before `widthIn(max = 168.dp)`, so the cap cannot shrink the fixed width (the skeleton in `States.kt` has the same order). The fix is one modifier, but it changes every list on desktop: decide the size first (YouTube's desktop search uses about 360 px thumbnails).
- **Refs:** report 240.

### T72 · Cast to a TV does not work
- **What:** casting from the player (`:cast-dlna`) does not work with the owner's TV. Find out why: is the TV discovered, does it accept the stream URL, what does SetAVTransportURI answer.
- **Notes:** not investigated. The Cast row is now in the player's Settings menu only (report 259).
- **Refs:** `cast-dlna/`, `ui/player/CastSheet`.

### T73 · Touchpad sideways swipe does not scroll rows on desktop (Linux)
- **What:** a two-finger sideways swipe over a Home shelf or the Subscriptions strip does nothing; a vertical one scrolls the page (which is right).
- **Notes:** measured 2026-12-18 on the owner's machine: the app receives only vertical scroll events (`Offset(0, +-1)`, Shift never held), no horizontal ones, so the handler in `HScrollRow.kt` (report 258) never sees a sideways delta. Likely XWayland / the AWT toolkit dropping the horizontal axis. Next: try the Wayland toolkit (`-Dawt.toolkit.name=WLToolkit`, needs a JBR that has it), look at `libinput debug-events`. A temporary `SCROLLDBG` println is still in `HScrollRow.kt`: remove it when this is solved.
- **Refs:** report 258.

## Features

### T52 · Digital wellbeing menu
- **What:** one menu in Settings with all wellbeing options.
- **Notes:** the first version (W1, W2, W3, W7, W15, report 234, T53) and the second set (W4, W6, W14 and the strictness levels W12, report 238, T64) are built. Left, by `docs/WELLBEING.md`: "Later, after living with the first two": W9 to W11, W13, W16, W17. Open: whether a limit counts across synced devices (today each device counts its own).
- **Refs:** reports 226, 227, 228, 234, 238.

## To confirm (built, not reported as tested)

### T51 · Android system media players: picture, Next, launcher controls
- **What:** quick settings, lock screen and a launcher's player (Niagara) show the picture and channel; play, pause and next work, also with the screen off and several times in a row.
- **Notes:** tested in simulated Android and the desktop harness only. The launcher fix rests on reading the media library's source.
- **Refs:** report 224.

### T60 · NewPipeExtractor 0.27.1 and yt-dlp 2026.11.23 on Android
- **What:** on Android, videos, Shorts, search and channels still load and play; the app installs yt-dlp 2026.11.23 by itself; an age-restricted video plays signed in.
- **Notes:** desktop measured: offline and live tests pass, the real yt-dlp install works. Android is compile-only; the library is now Java 17 bytecode.
- **Refs:** report 232.

### T59 · Mark as watched reaches YouTube's history
- **What:** signed in, "Mark as watched" puts the video in the account's history on youtube.com; with Undo nothing reaches it.
- **Notes:** the pings are tested against a fake server only. If YouTube ignores a viewing that "lasts" a moment, the ping needs another shape. Lists on screen update on their next filtering.
- **Refs:** report 233.

### T53 · Digital wellbeing, first version (T53 to T57) on Android
- **What:** the Digital wellbeing page, Hide related, Hide comments, Stop after N videos (also with the screen off) and Watch statistics work on Android.
- **Notes:** desktop UI tests pass; the question after N videos is tested as logic only. With the screen off, whether the queue step runs at all is unknown.
- **Refs:** report 234.

### T61 · Desktop playback survives a failed DNS lookup
- **What:** on desktop, videos stopped with "Other: Video: chunk request failed: rr…googlevideo.com" after buffering or mid-video. The proxy now retries a failed request (1, 3, 8 s) instead of ending playback.
- **Notes:** the cause was a single failed name lookup (the router's DNS timed out 24 times in 2,675 lookups). Tested against a local server that drops requests; a real DNS miss is not reproduced. Needs a new Flatpak build to reach the installed app.
- **Refs:** report 235.

### T62 · Sorting for your own playlists and the Library
- **What:** a sort chip on a library playlist (playlist order, recently/oldest added, title, channel, shortest, longest, not watched first), kept per playlist; a sort chip on the Library's playlist list (oldest/newest first, A to Z, most videos, last video added), kept as a setting.
- **Notes:** display only: stored positions, YouTube and LAN sync are unchanged. YouTube playlists opened from channels or links are not sortable (YouTube has its own sorts there). Desktop tested; Android compile-only.
- **Refs:** report 236.

### T63 · Desktop minimise no longer grows the video first
- **What:** in a wide window, Ctrl+M or swiping down on the video page made the video jump to the window's width, then shrink into the mini player. It now shrinks from the left column.
- **Notes:** desktop tested (sizes measured during the morph); phones never used the two-column layout. Opening from the mini player in a wide window uses the same path.
- **Refs:** report 237.

### T64 · Digital wellbeing, second set: Calm Home, Focus mode, Bedtime, strictness levels
- **What:** Settings > Digital wellbeing has Calm Home, Focus mode (switch or hours), Bedtime (hours, how strict, Focus mode, a sleep timer) and Remind / Delay / Lock for the break reminder and the Shorts limit. Delay pauses and makes you wait (1, 2, 4, 8, 16 min); Lock stops until the break, the day or the night is over. Loosening a Delay or Lock applies tomorrow.
- **Notes:** desktop tested (16 unit tests, 6 UI tests). Android is compile-only: background counting, the pause with the screen off and its notification are untested. Limits count per device.
- **Refs:** report 238.

### T65 · List rows: the title starts at the thumbnail's top
- **What:** in rows with the thumbnail on the left (channel videos, playlists, related, search, history, downloads), the title and details now start level with the thumbnail's top edge instead of being centred beside it, as on YouTube.
- **Notes:** desktop measured (the title was 107 dp below the thumbnail's top in a wide window; now 0). Android compile-only.
- **Refs:** report 238 (section 4).

### T66 · Description links: video chips, 0:00, hashtags, YouTube's look
- **What:** in a description, a link to another video (YouTube's chip) opens that video instead of seeking the current one to 0:00; "0:00" seeks instead of reopening the video; hashtags open Vela's search; links are YouTube's blue without underline, and videos, channels and social profiles are chips. Comments, posts and a channel's About use the same handling (no chips there).
- **Notes:** measured on 26 real descriptions; desktop UI tested. Not done: Snapchat and Tumblr icons, channel pictures in chips, the panels under a description (info cards, people, products, music).
- **Refs:** report 239.

### T71 · Watched progress bars on every list
- **What:** the red watched bar shows on related videos, channel tabs and shelves, the search "From <channel>" row, post attachments and finished downloads; lists kept in the back stack update when the player writes the history.
- **Notes:** desktop tested, each case also against the old code. Shorts shelves still show none (as on YouTube). Android compile-only.
- **Refs:** report 243.

### T70 · Channel sort with members-only videos; share without time; History search
- **What:** a channel with members chips shows Latest / Popular / Oldest beside Members only / Public, chosen independently; the share sheet's "Start at" starts off; History's search button scrolls to the field and focuses it.
- **Notes:** measured on one members channel (Linus Tech Tips). Android compile-only.
- **Refs:** report 242.

### T69 · "Most popular" playlist sort; Shorts prefetch, keys and one Short per scroll
- **What:** your playlists sort by views; the next Shorts' streams are looked up ahead; Shorts keys (Space/K, M, arrows, J/L); a wheel or touchpad gesture moves one Short.
- **Notes:** lookup measured at about 1.3 s per Short; the player's own start is not prefetched. Scroll thresholds not tuned on real hardware. Android compile-only.
- **Refs:** report 241.

### T67 · Chip backgrounds, Calm Home grid, description beside the video
- **What:** each description chip has one rounded background in the right place (none behind hashtags); Calm Home's subscription videos are a grid; with related hidden, a wide video page shows the description in the right column.
- **Notes:** desktop tested, the chip placement also against the old code. Android compile-only (phones have no right column).
- **Refs:** report 240.
