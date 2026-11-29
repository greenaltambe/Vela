# Vela: to do

The one list of open work: things to confirm, fixes, features and ideas. Last reviewed 2026-11-29 (after report 197, uncommitted changes).

## How to keep it

- One entry per item, under the section that fits, with the next free number (`T39` is next). Numbers are never reused.
- Each entry has **What** (the problem or the idea, enough to start without asking), **Notes** (what is known, measured or decided) where there is something,
  and **Refs** (reports, tasks).
- A finished item is removed from here: the report and `CHANGELOG.md` record it. An item that is built but untested moves to "To confirm".
- Say what was measured and what is only assumed.

## Overview

| ID | Section | Item |
|---|---|---|
| T01 | Next | Release 0.6.1-beta.8 |
| T02 | To confirm | In-app update: release over release |
| T03 | To confirm | Player error screen on the phone |
| T04 | To confirm | `/` on the search results page |
| T05 | To confirm | Undo toast after adding to a playlist |
| T06 | To confirm | Overflow of a full synced playlist |
| T07 | To confirm | Colour emoji on Linux |
| T15 | To confirm | Incognito Home hides the usual viewing |
| T20 | To confirm | A blocked channel's Shorts leave Home |
| T35 | To confirm | A waiting playlist change is sent once |
| T36 | To confirm | A deleted playlist stays deleted |
| T37 | To confirm | Cut-off streams are passed over |
| T38 | To confirm | Scheduled jobs leave the account alone in incognito |
| T16 | To confirm | YouTube links in comments, posts and About open inside Vela |
| T17 | To confirm | "Show selected only" in the group editor |
| T18 | To confirm | Channel search in the group editor ignores accents |
| T21 | To confirm | The "Most hyped" group on Home |
| T22 | To confirm | A link's timestamp on a newly opened video |
| T23 | To confirm | Shorts and short videos off Continue watching |
| T24 | To confirm | Unfinished videos stay on Continue watching |
| T25 | To confirm | Blocked channels off Continue watching |
| T26 | To confirm | One "finished" rule for the shelf and resume |
| T27 | To confirm | A removed video stays removed after a restart |
| T29 | To confirm | Subscribing and unsubscribing reach YouTube |
| T31 | To confirm | A sync cut off while writing is finished on the next run |
| T32 | To confirm | Android background sync makes a safety backup |
| T34 | To confirm | Lower memory use of the desktop app |
| T33 | Fix | Desktop packages of different betas have the same package version |
| T28 | Feature | Sync removals from Continue watching |
| T30 | Feature | "Sync from your account" can also remove channels |
| T08 | Investigate | Playlist sync with YouTube |
| T09 | Investigate | Lifetime of Home chip tokens |
| T10 | Investigate | PO tokens |
| T11 | Feature | Local rule feeds |
| T12 | Feature | Create, rename and delete YouTube custom feeds |
| T13 | Feature | Incognito extras |
| T14 | Feature | Prank mode |
| T19 | Small | Explore: Home chips for Live and Music when signed in |

## Next

### T01 · Release 0.6.1-beta.8
- **What:** the version and `CHANGELOG.md` are prepared (not yet committed or tagged): incognito, in-app updates, channel search in groups, description links and icons, Continue watching, progress colour, subscriptions reaching YouTube, and the playback and error-screen fixes.
- **Notes:** the owner commits, tags and pushes (`docs/RELEASING.md`). Copies up to 0.6.1-beta.7 have no update check, so the first update offered in-app will be the release after this one.
  The APK must be signed with the same key as before.
- **Refs:** reports 171, 174-180, 184, 186, 188.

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
- **What:** pressing `/` on search results should focus the search field, as on other screens.
- **Notes:** known limit: after clicking a result card it may need a click on blank space first.
- **Refs:** report 128.

### T05 · Undo toast after adding to a playlist
- **What:** adding a video to a local playlist, or removing it, shows a message with Undo, on desktop and Android.
- **Refs:** report 128.

### T06 · Overflow of a full synced playlist
- **What:** when YouTube's size limit is hit, the leftovers stay local and can be moved to another synced playlist or a new one.
- **Refs:** task `docs/tasks/84-playlist-sync.md`.

### T21 · The "Most hyped" group on Home
- **What:** when YouTube sends it, it should appear as a titled row and disappear with "YouTube's groups on Home" switched off; if not, keep the Diagnostics line.
- **Notes:** this group has never been seen in a measurement.
- **Refs:** report 156.

### T22 · A link's timestamp on a newly opened video
- **What:** `...&t=300` on a video not already playing should start at 5:00, on the phone and on desktop.
- **Notes:** tested with a fake player only.
- **Refs:** reports 183, 184.

### T23 · Shorts and short videos off Continue watching
- **What:** after watching Shorts, none is on the shelf. Videos of 3 minutes or less are left off.
- **Refs:** reports 183, 184.

### T24 · Unfinished videos stay on Continue watching
- **What:** a half-watched video is still there after many later ones.
- **Refs:** reports 183, 184.

### T25 · Blocked channels off Continue watching
- **What:** blocking a channel removes its cards; "Not interested" and "Hide channel from Home" apply too.
- **Refs:** reports 183, 184.

### T26 · One "finished" rule for the shelf and resume
- **What:** finished is the last 10 seconds, or 90 % or more with 3 minutes or less left. A card on the shelf always resumes.
- **Refs:** reports 183, 184.

### T27 · A removed video stays removed after a restart
- **What:** remove the restored mini player's video from Continue watching, then close the player: it stays removed.
- **Notes:** tested with a fake player only.
- **Refs:** reports 183, 184.

### T29 · Subscribing and unsubscribing reach YouTube
- **What:** signed in, check all four places against YouTube, and that a change waiting for the hourly limit is sent after a restart.
- **Notes:** tested with a fake account only.
- **Refs:** reports 185, 186.

### T31 · A sync cut off while writing is finished on the next run
- **What:** nothing to see in normal use: check that Sync still behaves between two real devices, also after closing the app during a sync.
- **Notes:** tested with in-memory storage only.
- **Refs:** reports 187, 190.

### T32 · Android background sync makes a safety backup
- **What:** on the phone, a large change arriving while the app is closed leaves a "Before a large sync change" backup.
- **Notes:** compile-only.
- **Refs:** reports 187, 190.

### T34 · Lower memory use of the desktop app
- **What:** play videos in the changed app (report 192, checklist): no stutter, and memory lower than the 700-800 MB measured in 0.6.1-beta.8.
- **Notes:** six decoder threads and memory release are in; hardware decoding used more memory. In real use the playing app was not visibly lower (about 800 MB after seven minutes). After closing a video it fell to 609 MB, then settled at about 740 (0.6.1-beta.8 stayed at about 800). Unexplained: native memory (about 500 MB) and what the graphics driver reports; image cache and Java heap limit not measured.
- **Refs:** reports 191, 192.

### T07 · Colour emoji on Linux
- **What:** in the running app, emoji in titles, comments, community posts and live chat are in colour.
- **Notes:** checked by rendering inside the Flatpak, not in the app window. Windows not looked at.
- **Refs:** report 193.

### T16 · YouTube links in comments, posts and About open inside Vela
- **What:** tap such links in a comment, a post and About; a link with a time to the open video seeks it.
- **Notes:** only comment links are covered by a test.
- **Refs:** reports 180, 194.

### T17 · "Show selected only" in the group editor
- **What:** try it on the phone and on desktop.
- **Refs:** report 194.

### T18 · Channel search in the group editor ignores accents
- **What:** typing a name without its accent finds the channel.
- **Refs:** report 194.

### T15 · Incognito Home hides the usual viewing
- **What:** incognito Home shows the card, no personal shelves; they return afterwards.
- **Refs:** report 195.

### T20 · A blocked channel's Shorts leave Home
- **What:** block a channel of a Short in a Home row: it goes.
- **Notes:** only the channel's newest Shorts are known.
- **Refs:** report 195.

### T35 · A waiting playlist change is sent once
- **What:** with the hourly limit used up, add to a synced playlist: each video appears once on YouTube.
- **Refs:** reports 196, 197.

### T36 · A deleted playlist stays deleted
- **What:** delete a synced playlist while limited, then sync: it stays gone.
- **Refs:** reports 196, 197.

### T37 · Cut-off streams are passed over
- **What:** videos play to the end; none stops after about a minute.
- **Notes:** the check is one request at the end of a file. Which videos are cut off varies.
- **Refs:** reports 196, 197.

### T38 · Scheduled jobs leave the account alone in incognito
- **What:** in incognito, account activity shows nothing from scheduled jobs.
- **Notes:** only the playlist run is tested. A desktop incognito tab does not pause the app's jobs.
- **Refs:** reports 196, 197.

## Fixes

### T33 · Desktop packages of different betas have the same package version
- **What:** every `0.6.1-beta.N` builds `vela-0.6.1-1`, so an installed .rpm does not update to the next beta; the in-app update downloads the file and the system calls it already installed.
- **Notes:** `rpm` refused a same-version package in a throwaway database. Expected for .deb and .msi too, not tested. Likely fix: pass the beta number as `--linux-app-release`; the .msi needs its own answer.
  Left for later (owner, 2026-11-29): the versioning will be redone, with simpler numbers, at the move to a full release after the open issues are fixed. The new number must be higher than 0.6.1, or Android and the in-app update will not take it.
- **Refs:** report 189.

## Investigations

### T08 · Playlist sync with YouTube
- **What:** find out whether sync still misbehaves: reproduce and measure first, then decide what to fix. No scope is defined.
- **Notes:** two faults found, reproduced and fixed (T35, T36). Not yet looked at: partly sent large additions, and a just-added video missing from the next read.
- **Refs:** task 84; reports 164-168, 196.

### T09 · Lifetime of Home chip tokens
- **What:** follow a chip's token after 10 and 30 minutes and record whether it still works.
- **Notes:** unmeasured. Today a refused token makes Home fetch fresh chips and retry once.

### T10 · PO tokens
- **What:** decide whether Vela needs proof-of-origin tokens, and how it would get them.
- **Notes:** investigated (report 196): for some videos the direct clients need one beyond the start of a stream (handled, T37); the account source uses HLS and the embedded client, which the yt-dlp guide says need none for now. Suggested: do not build tokens yet.
- **Refs:** reports 65, 174, 196.

## Features

### T30 · "Sync from your account" can also remove channels
- **What:** a channel unsubscribed on YouTube stays in Vela. Add a setting, off by default, to remove such channels when syncing.
- **Notes:** removing also loses the channel's notification level and group membership; an empty or partial answer from YouTube must never remove anything.
- **Refs:** reports 185, 186.

### T28 · Sync removals from Continue watching
- **What:** watch history syncs between devices, removals do not, so a video removed on one device stays on the others.
- **Notes:** left out on purpose in report 121. Needs a sync record for removals; backups do not carry them either.
- **Refs:** reports 121, 183.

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

## Small and undecided

### T19 · Explore: Home chips for Live and Music when signed in
- **What:** use YouTube's own chips of the same name for better results. Signed out must keep working as now.
- **Notes:** YouTube has no Trending page; the music and movies kiosks answered 403 (2026-11-24). Read 2026-11-29: Explore searches "Music" and uses the live list; signed in it could use the Home chips of those names instead, at the cost of account requests from Explore (to decide).

