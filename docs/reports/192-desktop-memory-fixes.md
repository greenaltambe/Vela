# 192 Desktop memory: decoding settings compared, two fixes

## 1. Summary
Hardware decoding does not save memory on this machine, so it stays off. Two changes: the software decoder uses at most six threads (about 30 MB less at 1080p, 110 MB at 4K),
and on Linux freed memory is handed back after a video is closed and every five minutes. Tests pass. **In the owner's real use the playing app is not visibly lower than before** (720-814 MB against 702-789 MB); the periodic release took 54 MB off for about two minutes.

## 2. Verification
Player measurements: Vela's own player and video library inside the installed Flatpak, one process per run, Big Buck Bunny 60 fps VP9, memory added over the process before the player
(PSS, average of 10 samples over 50 s), Vela closed, no build running, no swap. The temporary test was deleted afterwards. All of it verified by running.

| 1080p60 (picture 1280x720) | Process MB | Graphics MB | CPU (% of one core) | Dropped |
|---|---|---|---|---|
| now: software, 13 threads (2 runs) | 162, 173 | 0 | 56 | 0 |
| software, 4 threads (2) | 136, 132 | 0 | 56-57 | 0 |
| software, 6 threads (1) | 142 | 0 | 56 | 0 |
| smaller back buffer, 16 MiB (2) | 178, 174 | 0 | 56-57 | 0 |
| 4 threads and small buffer (2) | 130, 128 | 0 | 56-57 | 0 |
| `vaapi-copy`, AMD (2) | 157, 150 | 88-89 | 45 | 0 |
| `auto-copy-safe`, chose `nvdec-copy`, NVIDIA (2) | 276, 279 | not visible | 39 | 0 |

At a 1920x1080 picture: now 177, 4 threads and small buffer 147, `vaapi-copy` 160 plus 88 graphics.

| 4K60 | Process MB (average; peak) | fps / dropped over about 60 s |
|---|---|---|
| now, 13 threads (2) | 582, 601; 639, 657 | 60 / 0, 1 |
| 8 threads (2) | 517, 532; 577, 584 | 60 / 2, 1 |
| 6 threads (5) | 350*, 489, 479, 489, 484; 504-540 | 41*, 60, 60, 60, 60 / 20*, 1, 1, 2, 1 |
| 4 threads (2) | 419, 466; 503, 516 | 59, 60 / 8, 1 |

\* one run at 41 fps with lower processor use than any other run, not repeated in four more; read as a stalled stream, not proven.

| Other check | Result | Verified by |
|---|---|---|
| `malloc_trim` during playback (9 runs) | 31-48 MB returned, 3-5 ms, no frame dropped in the 5 s after | running |
| `malloc_trim` after the video was closed | 40-70 MB returned in these short runs (246 MB in the owner's longer session, report 191) | running |
| `allTests test`, desktop app image, smoke test | pass (`FreeMemoryTest` 4, `MpvOptionsTest` 9) | running |
| Built app's smoke test inside the Flatpak sandbox with its libmpv | `SMOKE OK`, libmpv loaded | running |
| The changed app playing video, 6 decoder threads confirmed, at 48, 77, 107, 139, 168, 199, 228, 259, 288, 319, 350 s | 720, 733, 738, 748, 763, 774, 785, 788, 803, 760, 769 MB; 0.6.1-beta.8 at the same moments: 761, 702, 712, 727, 740, 749, 752, 774, 771, 783, 789 | running (owner's app; video and quality not controlled) |
| Five-minute release in the app | 814 to 760 MB; 781 at 380 s, 792 at 420 s | running |
| End of that run: malloc arenas / other anonymous / Java heap / files; graphics memory reported | 302 / 212 / 119 / 159 MB; 576 MB (not part of the totals) | running |
| Video closed in the app (no decoder threads), first sample, then 20, 40, 60 s later | 609, 732, 741, 742 MB (about 800 while playing; 0.6.1-beta.8 stayed at 793-809 after closing) | running |
| The rise after the first sample | Java heap committed 120 to 192 MB and about 60 MB elsewhere; cause not established (the app may have been loading a page) | partly running |
| Malloc arenas after closing / while playing | 169 / 302 MB | running |
| Stutter | not reported | not run |

## 3. Files created/changed
- New: `player-mpv/.../FreeMemory.kt`, `FreeMemoryTest.kt`
- Changed: `MpvOptions.kt` (`decoderThreads`), `MpvOptionsTest.kt`, `DesktopPlaybackRuntime.kt`, `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- Six threads rather than four: four saved about the same at 1080p but dropped 8 frames in one 4K run, and slower processors have less room.
- Never more threads than processors.
- Release 5 s after a video is closed (not when another follows) and every 5 minutes.
- Back buffer unchanged: no saving seen. Hardware decoding unchanged: more memory in total.
- No Java heap limit and no image cache limit: their effect was not measured.
- Idle Gradle and Kotlin daemons from the day's builds were stopped before measuring.

## 5. Known issues / unverified assumptions
- The comparison in the app is not controlled: the two builds may have played different videos or qualities, and this build runs on a locally made Java runtime.
- The controlled saving of the thread limit (about 30 MB at 1080p) is smaller than the swing between runs of the app.
- The graphics driver reports about 576 MB resident for the app, about the same as seen with 0.6.1-beta.8; what it consists of, and whether the system monitor counts it, is not established.
- Runs were about a minute; the back buffer may not have filled, so its limit is untested over long viewing.
- One machine, one film, VP9 only (AV1 not measured). On a slower processor 4K may drop frames sooner with six threads than with more.
- Graphics memory of the NVIDIA runs is not reported by this method.
- Windows: the thread limit applies, the release does not.

## 6. Manual test checklist
1. Close Vela, then run the built app with your data:
   `A=$PWD/desktopApp/build/compose/binaries/main/app/vela; flatpak run --command=$A/bin/vela --filesystem=$PWD/desktopApp/build:ro --env=JAVA_TOOL_OPTIONS=-Dvela.libmpv=/app/lib/libmpv.so.2 io.github.greenaltambe.Vela`
2. Play a 1080p video for five minutes, then your highest quality: no stutter. Have the memory measured.
3. Close the video: memory falls within about ten seconds.
