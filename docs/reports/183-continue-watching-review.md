# 183 Continue watching: how it works, checked before the release

## 1. Summary
The shelf is built from this device's watch history only, and removal (report 121) works as designed in the existing code and tests.
Five problems found: a removed video comes back after a restart once the restored mini player is closed or replaced (T27, reported by the owner as an annoyance), a link's timestamp is lost on a newly opened video (T22), Shorts enter the shelf (T23), 100 newer history rows push an unfinished video out (T24), and blocked channels stay on it (T25). The shelf's limits also differ from the resume limits (T26).
No app code was changed.

### How it works
- **Writing** (`player/PlaybackSession.kt`): one `WatchHistory` row per playback session, written once something has played, then updated every 15 s while playing and on pause, end, error and stop. Nothing is written while incognito. Shorts use the same session.
- **Shelf** (`HistoryLibrary.continueWatching`, `data/LibraryRepositories.kt:115`): takes the newest 100 rows of the active account, keeps the latest row per video, drops removed ones, keeps position >= 3 s (or >= 2 %) and under 90 %, shows at most 10, newest first. With unknown duration only the 3 s rule applies.
- **Removal**: `ContinueDismissed` stores the video's latest watch time; a newer watch brings the video back. History is untouched.
- **Home** (`ui/screens/HomeScreen.kt:274`): always the first shelf, hidden while a filter or chip is active, switchable and without the 3-video minimum. Re-read when the page or the playing video changes. "See all" opens History.
- **Card**: thumbnail from the video id, progress bar, "x left"; channel name only for subscribed channels.
- **Resume** (`PlaybackSession.resumePosition`): the video's latest row; starts from 0 if under 5 s or within 10 s of the end.
- **Moving between devices**: history goes through Sync and backups; removals do not. YouTube's account history is not used for the shelf or for resume.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Link timestamp (`start`, then `seekTo(300000)` before streams answer), nothing saved | calls `seek@300000, load@0`; ends at 0 s | running (temporary test, fake player and extractor) |
| Same, 90 s saved | ends at 90 s, not 300 s | running (same) |
| 2 h video at 30 min, then 99 newer rows of other videos | still on the shelf | running (temporary test, real database) |
| Same with 100 newer rows | shelf empty | running (same) |
| 100 newer rows of one other video | only that video on the shelf | running (same) |
| 30 s video left at 5 s | on the shelf | running (same) |
| 4 s of 10 min; 3 s of 1 h; 34 s of 40 s | on the shelf, resumes from 0 | shelf by running; resume figure from a copy of the rule in the test |
| 91 % of 1 h; 95 % of 3 h (9 min left) | not on the shelf, resumes at the saved position | same |
| Blocked channel, hidden channel, title keywords not applied to the shelf | `ContinueBlock` passes history rows straight to the carousel | code reading |
| Video removed, then loaded paused as after a restart | off the shelf | running (temporary test, fake player, real database) |
| Then the player closed, or another video played | back on the shelf, with a second history row | running (same) |
| History is in Sync (`SyncKind.HISTORY`, on unless switched off); removals are not | no sync record for `ContinueDismissed` | code reading |
| Shorts have nothing marking them in the history | no such column in `WatchHistory` | code reading |

The temporary tests were deleted after the run. The full test suite was not run.

## 3. Files created/changed
- New: `docs/reports/183-continue-watching-review.md`
- Changed: `docs/TODO.md` (T22-T28 added)

## 4. Decisions the spec didn't dictate
- Review only: nothing fixed until the owner chooses.
- Suggested before 0.6.1-beta.8: T22, because the unreleased "YouTube links in a description open inside Vela" sends timestamped links through this path (they went to the system before, as report 180 changed). T23-T26 can follow. T27 and T28 were added after the owner's follow-up question.

## 5. Known issues / unverified assumptions
- T27: the app itself was not restarted. That the restored mini player loads the video paused is from `VideoScreen` and `PlayerSheet` (read). Closing a paused mini player after a removal without any restart should do the same (read, not run).
- Sync between two devices was not run.
- T22: the real players were not run. Android's `load` passes the start position to `setMediaSource` (read), so it replaces the earlier seek; the desktop player was not checked. Downloaded files load before the seek and should keep the timestamp (read, not run).
- Live streams: not checked whether they appear with a meaningless "x left" or resume at an old point in the live window.
- The video in the mini player can be up to 15 s behind on the shelf, and is missing until its first write.
- A video finished on another device or in the YouTube app stays on the shelf.
- A card opened from the shelf for an unsubscribed channel starts with no channel name, so system media controls may show none (read, not run).
- Removing an account leaves its `ContinueDismissed` rows (`auth/Accounts.kt`, `remove`); nothing reads them.

## 6. Manual test checklist
1. On a video never watched, open a link with `&t=300` (shared to Vela, or from a description). Expected by this review: starts at 0:00, should be 5:00.
2. Watch a few Shorts for 5 s each, go to Home: they are in Continue watching.
3. Leave a long video half way, swipe through 100 or more Shorts, go to Home: the long video is gone.
4. On a Continue watching card choose "Block <channel>" (offered only if the card has a channel): the card stays.
5. Leave a long video at about 92 %: not on the shelf; open it from History: it resumes there.
6. Leave a video half way, keep it in the mini player, restart, remove it from Continue watching, then close the mini player: it comes back.
7. With Sync set up on two devices, remove a video on one: it stays on the other.
