# 184 Continue watching: remove from history, fixes, progress colour

## 1. Summary
A Continue watching card's "..." menu now has "Remove from watch history" (with Undo). T22-T27 from report 183 are fixed.
Watched progress in History, playlists, the mini player and the floating player now uses the seek colour (red in Classic) instead of the theme's main colour.
Offline tests pass; nothing was tried in the running app or on a phone.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `./gradlew allTests test` (second full run) | every module's tests ran and passed; `desktopApp` did not compile (a wrong call in a new test) | running |
| `./gradlew :desktopApp:test` after correcting the test | 276 tests, 0 failures | running |
| Android app | compiles; its unit tests pass (42) | compile-only for anything Android-runtime |
| Menu item removes every watch of the video (`ContinueWatchingUiTest`) | pass | running (desktop test harness, fake player) |
| Undo restores the rows with their ids, and a removal from Continue watching (`LibraryRepositoriesTest`) | pass | running |
| T22: seek before the first load sets the start, once only | pass | running (fake player) |
| T23, T26: up to 3 minutes off the shelf; shared finished rule | pass | running |
| T24: unfinished video stays after 300 later ones; latest watch decides | pass | running |
| T25: blocking a channel removes its card | pass | running (desktop test harness) |
| T27: loaded paused and never played writes nothing; closing a paused video writes nothing new | pass | running (fake player) |
| History row progress in Classic is `SeekRed`; screenshot looked at | pass | running (desktop test harness) |
| Mini player and floating player colour | changed, not tested | compile-only |

## 3. Files created/changed
- New: `shared/.../data/ResumeRule.kt`, `desktopApp/.../ui/ContinueWatchingUiTest.kt`
- History: `sqldelight/.../WatchHistory.sq` (queries `latestPerVideo`, `selectForVideo`, `restore`; no schema change), `data/LibraryRepositories.kt`
- Player: `player/PlaybackSession.kt`
- UI: `ui/screens/Common.kt`, `HomeScreen.kt`, `DownloadsScreen.kt`, `ui/components/MediaRow.kt`, `ui/player/PlayerSheet.kt`, `FloatingPip.kt`
- Tests: `PlaybackSessionTest.kt`, `LibraryRepositoriesTest.kt`
- Docs: `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- "Right click button" was the card's "..." menu (confirmed by the owner). No mouse right-click handling was added.
- Removal from history is immediate, with Undo, and covers every watch of that video on this device.
- Finished = within 10 s of the end, or 90 % or more with 3 minutes or less left. Used by both the shelf and resume. A 10 minute video left at 95 % now starts over (it resumed before).
- Not started = under 5 s (the shelf took 3 s before).
- Shorts are kept off by length (3 minutes or less) instead of a new database column: it also covers existing and synced history. Cost: ordinary videos that short never show.
- Blocked channels and words, and "Not interested" / "Hide channel from Home", apply to the shelf.
- History is written only once a video has played; an unchanged position is not written again.
- A timestamp asked for before the first load is kept by the player, so the video page did not change.
- Download progress keeps the theme's main colour: it is not watched progress.
- T28 (sync removals) was not done: a new feature.

## 5. Known issues / unverified assumptions
- Real players (Android, desktop) were not run.
- Seeking in a paused video that was never played in this session is not saved.
- "Remove from watch history" on the video now playing: if it had already been written in this session, further watching is not recorded until it is opened again. History's own delete does the same.
- The shelf now reads the latest watch of every video in the history; speed on a very long history was not measured.
- Removal from history reaching other devices through Sync, and Undo with Sync on, were not tested.
- Live streams on the shelf: still not checked.

## 6. Manual test checklist
1. Continue watching card "..." -> "Remove from watch history": the card goes and History no longer lists it; Undo brings both back.
2. Open a link with `&t=300` to a video not playing: it starts at 5:00. Repeat on desktop and on the phone.
3. Leave a video half way in the mini player, restart, remove it from Continue watching, close the mini player: it stays removed.
4. Watch a few Shorts: none appears on Home. A half-watched long video is still there afterwards.
5. "Block <channel>" on a card: the card goes.
6. Leave a 1 hour video at 91 % (over 5 minutes left): on the shelf and resumes. Leave it at 97 %: not on the shelf, starts over.
7. Classic scheme, light and dark: progress is red in History, a playlist, Watch later, the mini player and the floating player.
