# 204 Desktop: "command seek failed" while a video was opening (T40)

## 1. Summary
A seek sent while mpv was still opening a file was refused (error -12), and Vela showed that as a fatal playback error, though the video went on loading behind it.
Reproduced with the real libmpv and fixed: such a seek is now held until the file is open, and a refused seek is never an error.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `LiveMpvEarlySeekTest` before the fix: 10 loads, seek to 30 s at once | 10 of 10 ended with `command seek failed: error running command (-12)`; mpv played on from 0.3 s | running (system libmpv 0.41.0, local silent file) |
| The same after the fix | 10 of 10 landed at 30.2-30.3 s, no error | running |
| Held seek sent once, last one wins; not carried to the next video; refused seek leaves playback as it was | pass | running (`MpvPlayerControllerTest`, fake mpv) |
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` | 2335 tests, 0 failures | running |
| The reported video in the desktop app | not run | not run |

## 3. Files created/changed
- `player-mpv`: `MpvPlayerController.kt`, `MpvPlayerControllerTest.kt`, `LiveMpvEarlySeekTest.kt` (new)
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- A seek mpv refuses is dropped silently and the shown position returns to the real one.
- The same applies to the restart-from-the-beginning seek at the end of a video.

## 5. Known issues / unverified assumptions
- That SponsorBlock sent the seek in the screenshot is inferred from its "Skipped" notice; any early seek (a key press) did the same.
- The released 0.6.1-beta.8 has the fault.
- The older mpv 0.37 in the Flatpak was not tested.
- Android uses another player and was not examined.

## 6. Manual test checklist (desktop, a new build)
1. Open "Structs in Rust" (Let's Get Rusty) with SponsorBlock skipping on: it plays and skips, with no error.
2. Open any video and press the right arrow several times while it is still loading: it starts further on.
