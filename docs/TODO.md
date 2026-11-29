# Vela: to do

The one list of open work: things to confirm, fixes, features and ideas. Last reviewed 2026-11-29 (after report 201, uncommitted changes).

## How to keep it

- One entry per item, under the section that fits, with the next free number (`T40` is next). Numbers are never reused.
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
| T31 | To confirm | A sync cut off while writing is finished on the next run |
| T32 | To confirm | Android background sync makes a safety backup |
| T33 | Fix | Desktop packages of different betas have the same package version |
| T08 | Investigate | Playlist sync with YouTube |
| T11 | Feature | Local rule feeds |
| T12 | Feature | Create, rename and delete YouTube custom feeds |
| T13 | Feature | Incognito extras |
| T14 | Feature | Prank mode |

## To confirm (built, not reported as tested)

### T02 · In-app update: release over release
- **What:** when the next release is out, update the installed release app from inside itself.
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
- **Refs:** task `docs/tasks/84-playlist-sync.md`.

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

## Fixes

### T33 · Desktop packages of different betas have the same package version
- **What:** every `0.6.1-beta.N` builds `vela-0.6.1-1`, so an installed .rpm does not update to the next beta; the in-app update downloads the file and the system calls it already installed.
- **Notes:** `rpm` refused a same-version package in a throwaway database. Expected for .deb and .msi too, not tested. Likely fix: pass the beta number as `--linux-app-release`; the .msi needs its own answer.
  Left for later (owner, 2026-11-29): the versioning will be redone, with simpler numbers, at the move to a full release after the open issues are fixed. The new number must be higher than 0.6.1, or Android and the in-app update will not take it.
- **Refs:** report 189.

## Investigations

### T08 · Playlist sync with YouTube
- **What:** find out whether sync still misbehaves: reproduce and measure first, then decide what to fix. No scope is defined.
- **Notes:** two faults found, reproduced and fixed (T35, T36); partly sent large additions were fixed (T39). Still open: whether YouTube's list can lag behind a just-added video, which would take it out here until a later sync (possible from the code, never seen).
- **Refs:** task 84; reports 164-168, 196.

## Features

### T11 · Local rule feeds
- **What:** a named feed made of rules, shown as a chip on Home: search words, channels to include or exclude, duration range, live only, age range, hide watched. Create, edit, reorder and delete in a sheet, with "+" at the end of the chip row.
- **Notes:** results come from search, subscriptions and history: local, private, works signed out, but without YouTube's ranking. Open: where they are stored, whether backup and sync carry them, how many fit in the row.
  Later idea: turn a sentence into rules, first by keyword extraction; a language model only as an opt-in, off by default, saying that the text leaves the device.

### T12 · Create, rename and delete YouTube custom feeds
- **What:** manage YouTube's custom feeds inside Vela. Existing ones already show as Home chips.
- **Notes:** measured 2026-11-24: Rename is a form submit with `params`, Delete a `/youtubei/v1/feedback` call with a token; neither was tested (they change the account).
  The request that creates a feed is not in the Home response; finding it means reading the web client's script or capturing the mobile app. Parked by the owner.

### T13 · Incognito extras
- **What:** hide incognito screens from Android's recent-apps view; ask the keyboard not to learn; open a shared YouTube link in incognito.
- **Refs:** reports 170, 171.

### T14 · Prank mode
- **What:** harmless, obviously-a-joke tricks on one's own Vela install: a video swapped for the famous song (per video, channel or "1 in N"), joke titles and thumbnails, flipped controls, a delayed trigger, a shareable "prank Look".
- **Notes:** rules: local only, off by default, behind a hidden settings section, always undone in one tap; never touches accounts or the network; no fake system dialogs or errors, no data loss, never blocks leaving.
  Open: which ideas are fun without being annoying.

