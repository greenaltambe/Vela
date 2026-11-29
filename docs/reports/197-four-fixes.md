# 197 Direct-client streams, playlist outbox, deleted playlists, incognito jobs (T35-T38)

## 1. Summary
Streams from the iPhone and Android clients are used only if the end of a file can be fetched; otherwise the next source is tried.
A waiting playlist change is no longer sent twice, a deleted playlist no longer comes back, and scheduled jobs leave the account alone in incognito. Offline tests, the Android build and lint pass.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (second run) | 2321 tests, 0 failures. The first run found a compile error and a wrong count in one new test | running |
| T37: a 403 at the end refuses the streams, 206 accepts, no answer lets them through (`AltClientTest`) | pass | running (fake network) |
| T37 live, signed out: both clients on a normal and a 19 s video / on a music video | accepted, end of file 206 / refused with the new reason | running (`LiveAltClientTest`) |
| T35: two services draining at once send once | pass | running (fake account) |
| T36: deleted while limited, then synced twice | stays deleted here and on the fake YouTube | running (same) |
| T38: the scheduled playlist run does nothing in incognito and sends afterwards | pass | running (same) |
| T38: history read, background downloads and feed check in incognito | changed, no test | compile-only |
| Android jobs on a device; real YouTube account; playback in the app | not run | not run |

## 3. Files created/changed
- T37: `AltClient.kt`, `AltClientTest.kt`, `LiveAltClientTest.kt`
- T35, T36: `PlaylistService.kt`, `PlaylistServiceTest.kt`
- T38: `PlaylistService.kt`, `AccountHistoryService.kt`, `AppServices.kt`, `FallbackChain.kt`, `DesktopWiring.kt`, `main.kt`, `PlaybackRuntime.kt`, `PlaylistSyncWorker.kt`, `AccountHistoryWorker.kt`
- `CHANGELOG.md`, `docs/TODO.md`, report 196 (correction)

## 4. Decisions the spec didn't dictate
- T37 asks for the last 1 KB of one file (an audio file first): one extra request per use of this source. Only a 403 refuses.
- The refusal counts as "unplayable", so the source stays in use for details and channel pages.
- T35: one lock for all playlist services in the process.
- T36: a deletion still being retried hides the playlist from the read; one given up after three refusals shows it again.
- T38: the jobs are paused (not only the changelog changed). The account source is also skipped for background requests while incognito is on.

## 5. Known issues / unverified assumptions
- Which videos these clients cut off varies; it was seen on some of the videos tried, not all.
- With fewer usable direct clients, a failing first source now leaves more work to yt-dlp (slower), and on Android signed out possibly nothing.
- A playlist already brought back by T36 stays; delete it again.
- A desktop incognito tab does not pause the app's scheduled jobs; only the app-wide switch does.

## 6. Manual test checklist
1. Play several videos on both platforms; none stops after about a minute.
2. Set "Account writes per hour" to 1, add a video to a synced playlist twice in a row, wait for the limit: on YouTube each is there once.
3. With the limit used up, delete a synced playlist, sync: it stays gone; later it is gone on YouTube.
4. Incognito on: Settings > Accounts > account activity shows no requests from scheduled jobs.
