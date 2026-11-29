# 190 Sync survives being cut off; background safety backup; shorter start animation

## 1. Summary
An interrupted sync is now finished on the next run instead of being read as local changes (T31). Android's background sync makes the same safety backup as the app (T32).
The start-up animation is about half as long. Not tried on real devices.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (Sync changes) | pass; lint no new errors | running |
| Cut during additions, during a large deletion, twice in a row; newer edit elsewhere wins; change made after the cut is kept; cut after publishing does not re-date a change (6 tests in `SyncEngineTest`) | pass | running (in-memory storage) |
| `SyncServiceTest` (15) | pass | running |
| Background safety backup | not run | compile-only for Android |
| Start animation timings (`StartupSplashTest`, 3 tests); shared and Android compile | pass | running; compile-only for Android |
| How the shorter animation looks | not seen | not run |

## 3. Files created/changed
- Sync: `sync/SyncEngine.kt`, `backup/AutoBackups.kt` (`beforeSync`), `AppServices.kt`, `playback/SyncWorker.kt`, `SyncEngineTest.kt`
- Animation: `ui/look/StartupSplash.kt`, `StartupSplashTest.kt`
- Docs: `CHANGELOG.md`, `docs/TODO.md`, reports 189 and 190

## 4. Decisions the spec didn't dictate
- The sync state is saved right after publishing, and again with a list of what is about to be written (each item with its old value).
- On the next run an item still at its old value is written; one that differs was changed here since and counts as a local change.
- Items of an account that is signed out wait until it is back.
- Animation: ready app about 1.1 s (was about 2.1 s), slow load about 2.3 s at most (was about 3.6 s). Same drawing.

## 5. Known issues / unverified assumptions
- If something added by an interrupted sync is removed by hand before the next sync, it comes back: it looks the same as not yet written.
- A cut inside the writing of one item (such as a subscription without its notification level yet) still reads as a local change.
- A broken file left by a cut upload to an Android folder is handled as before (skipped, then rewritten).

## 6. Manual test checklist
1. Start the app a few times on both platforms: the animation is short and not abrupt.
2. Two devices with Sync: change things on one, close the other while it syncs, reopen: both end equal.
3. Phone: change 30 or more items on another device, leave the app closed over 30 minutes: Backups lists a "Before a large sync change" copy.
