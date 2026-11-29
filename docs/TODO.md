# Vela: to do

The one list of open work: things to confirm, fixes, features and ideas. Last reviewed 2026-11-29 (after report 219, uncommitted changes).

## How to keep it

- One entry per item, under the section that fits, with the next free number (`T49` is next). Numbers are never reused.
- Each entry has **What** (the problem or the idea, enough to start without asking), **Notes** (what is known, measured or decided) where there is something,
  and **Refs** (reports, tasks).
- A finished item is removed from here: the report and `CHANGELOG.md` record it. An item that is built but untested moves to "To confirm".
- Say what was measured and what is only assumed.

## Overview

| ID | Section | Item |
|---|---|---|
| T02 | To confirm | In-app update: release over release |
| T03 | To confirm | Player error screen on the phone |
| T04 | To confirm | `/` on the search results page |
| T06 | To confirm | Overflow of a full synced playlist |
| T38 | To confirm | Scheduled jobs leave the account alone in incognito |
| T21 | To confirm | The "Most hyped" group on Home |
| T24 | To confirm | Unfinished videos stay on Continue watching |
| T26 | To confirm | One "finished" rule for the shelf and resume |
| T28 | To confirm | Removals from Continue watching sync |
| T30 | To confirm | "Sync from your account" can remove channels |
| T39 | To confirm | A refused large addition keeps what YouTube took |
| T13 | To confirm | Android incognito extras |
| T40 | To confirm | Desktop: no error when something skips ahead while a video opens |
| T33 | To confirm | An installed desktop package upgrades to the next release |
| T42 | To confirm | Change what a YouTube custom feed shows |
| T31 | To confirm | A sync cut off while writing is finished on the next run |
| T32 | To confirm | Android background sync makes a safety backup |
| T44 | To confirm | Hiding Home |
| T46 | To confirm | Translucent bars on all list pages |
| T47 | To confirm | Translucent channel top bar and tabs |
| T48 | To confirm | Translucent page headers |
| T45 | To confirm | Translucent desktop top bar |

## To confirm (built, not reported as tested)

### T02 · In-app update: release over release
- **What:** when 0.7.0 is out, update the installed release app from inside itself.
- **Notes:** download and open worked on Android and desktop from test builds (owner, 2026-11-29).
- **Refs:** reports 177, 189.

### T03 · Player error screen on the phone
- **What:** on a failing video (or a simulated failure from Diagnostics), small player and fullscreen, light and dark: text and buttons readable, Back works, nothing overlaps.
- **Notes:** checked only in the desktop test harness. The playback fix in the same report was confirmed.
- **Refs:** report 174.

### T04 · `/` on the search results page
- **What:** pressing `/` on search results focuses the search field with the cursor after the query.
- **Notes:** the owner confirmed the focus (2026-11-29) and found the cursor at the start; fixed, to confirm. After clicking a result card it may need a click on blank space first.
- **Refs:** reports 128, 198.

### T06 · Overflow of a full synced playlist
- **What:** when YouTube's size limit is hit, the leftovers stay local and can be moved to another synced playlist or a new one.
- **Refs:** task `docs/archive/tasks/84-playlist-sync.md`.

### T21 · The "Most hyped" group on Home
- **What:** when YouTube sends it, it should appear as a titled row and disappear with "YouTube's groups on Home" switched off; if not, keep the Diagnostics line.
- **Notes:** this group has never been seen in a measurement.
- **Refs:** report 156.

### T24 · Unfinished videos stay on Continue watching
- **What:** a half-watched video is still there after many later ones.
- **Refs:** reports 183, 184.

### T26 · One "finished" rule for the shelf and resume
- **What:** finished is the last 10 seconds, or 90 % or more with 3 minutes or less left. A card on the shelf always resumes.
- **Refs:** reports 183, 184.

### T31 · A sync cut off while writing is finished on the next run
- **What:** nothing to see in normal use: check that Sync still behaves between two real devices, also after closing the app during a sync.
- **Notes:** tested with in-memory storage only.
- **Refs:** reports 187, 190.

### T32 · Android background sync makes a safety backup
- **What:** on the phone, a large change arriving while the app is closed leaves a "Before a large sync change" backup.
- **Notes:** compile-only.
- **Refs:** reports 187, 190.

### T38 · Scheduled jobs leave the account alone in incognito
- **What:** in incognito, account activity shows nothing from scheduled jobs.
- **Notes:** only the playlist run is tested. A desktop incognito tab does not pause the app's jobs.
- **Refs:** reports 196, 197.

### T28 · Removals from Continue watching sync
- **What:** remove a video on one device, sync both: gone on the other; Undo travels too.
- **Notes:** tested with a local folder. Backups do not carry removals.
- **Refs:** report 199.

### T30 · "Sync from your account" can remove channels
- **What:** with "Also remove unfollowed channels" on, a channel unfollowed on YouTube goes at the next sync, after a backup. Off, nothing goes.
- **Notes:** tested with a fake account only; try it with a test channel first.
- **Refs:** report 199.

### T39 · A refused large addition keeps what YouTube took
- **What:** adding videos to a synced playlist still works, with none missing or doubled on youtube.com.
- **Notes:** the fault and the fix were run against a fake account only.
- **Refs:** report 200.

### T13 · Android incognito extras
- **What:** the "Vela (incognito)" share entry, no picture in recent apps, and the keyboard asked not to learn.
- **Notes:** tested only in a simulated Android.
- **Refs:** report 203.

### T40 · Desktop: no error when something skips ahead while a video opens
- **What:** "command seek failed (-12)" no longer appears, e.g. on a video with a SponsorBlock segment at the start.
- **Notes:** reproduced and fixed with the real libmpv 0.41 on a local file; present in 0.6.1-beta.8. Flatpak's older mpv not tested.
- **Refs:** report 204.

### T33 · An installed desktop package upgrades to the next release
- **What:** with 0.7.0 released, an installed .rpm (and .deb, .msi) updates from 0.6.1-beta.9, without forcing it.
- **Notes:** versions are now plain numbers, 0.x.y being beta; the local .rpm is `vela-0.7.0-1`. .deb and .msi untested.
- **Refs:** reports 189, 208.

### T42 · Change what a YouTube custom feed shows
- **What:** an open custom feed > "Edit" > "Change what it shows": edit the description, Update; check the videos and youtube.com.
- **Notes:** the requests ran on the test account, the screen only against a fake. YouTube may rename the feed.
- **Refs:** report 210.

### T44 · Hiding Home
- **What:** with "Home" off in Customize > Navigation bar: Vela starts on Subscriptions, Back and shortcuts never reach Home, and the switch arrives through Sync.
- **Notes:** tested in the desktop harness and with a local sync folder; Android compile-only. Home shelves and custom feeds are out of reach while hidden.
- **Refs:** report 215.

### T46 · Translucent bars on all list pages
- **What:** with "Translucent bars" on, every list page shows through the bars and its last row can still be reached; scrolling stays smooth on the phone.
- **Notes:** tested in the desktop harness only; blur cost not measured.
- **Refs:** report 216.

### T47 · Translucent channel top bar and tabs
- **What:** on a channel with "Translucent bars" on, the tabs join the bar in one blurred strip without a jump; pull to refresh and coming back to a scrolled channel still work.
- **Notes:** tested in the desktop harness only. A drag starting on the pinned tabs does not scroll the page.
- **Refs:** report 217.

### T48 · Translucent page headers
- **What:** with "Translucent bars" on, History, playlists, Downloads, Search and Settings pages blur under their headers; headings and collapsing titles behave; scrolling stays smooth.
- **Notes:** tested in the desktop harness only.
- **Refs:** report 218.

### T45 · Translucent desktop top bar
- **What:** on desktop with "Translucent bars" on, Home, Explore, Subscriptions and Library scroll under the window's top bar; clicks on the bar never open a video behind it.
- **Notes:** tested in the desktop harness only, not in the real window. A click on the Search header's empty parts opened the video behind it before this fix.
- **Refs:** report 219.
