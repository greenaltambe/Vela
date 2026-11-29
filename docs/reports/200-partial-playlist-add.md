# 200 A refused large addition keeps what YouTube took (T39)

## 1. Summary
When YouTube refused part of an addition to a synced playlist, Vela removed every added video, including those already on YouTube. It now removes only what was not taken, and the message says how many of each.
Reproduced on the old code with a fake account; fixed. Offline tests, the Android build and lint pass.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Two new tests on the old `PlaylistService.kt`, without their message assertion | both fail: accepted videos missing here (50 of 60 case; 1 of 3 case) | running (fake account) |
| `PlaylistServiceTest` on the fixed code | 21 tests, 0 failures | running |
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` | 2327 tests, 0 failures | running |
| A real account refusing part of an addition | not run | not run |

## 3. Files created/changed
- `shared/.../auth/PlaylistService.kt`, `shared/.../auth/PlaylistServiceTest.kt`
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- The result still counts as failed; the message reads "N added; M could not be: reason".
- When videos go one at a time, each accepted one is recorded at once, so a later refusal, a full playlist or the hourly limit leaves it alone.

## 5. Known issues / unverified assumptions
- That the old code could send an accepted video a second time after the hourly limit is from reading; the test shows the fixed code does not.
- A batch that YouTube refuses is assumed to have added none of its videos.

## 6. Manual test checklist
1. Add a few videos to a synced playlist, then check youtube.com: all there, none doubled. (A partial refusal cannot be forced by hand.)
