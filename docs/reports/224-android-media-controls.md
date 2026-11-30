# 224 Android: system media players (thumbnail, Next, launcher controls)

## 1. Summary
Fixed three faults in the system's media players. No thumbnail: Vela sent only the title. Next: hidden on purpose and never wired.
Niagara's buttons: the media library gives view-only access to apps it cannot recognise, and Android 11+ hid them from Vela.
Built and tested offline; not run on a device. The owner confirmed the music button of report 223 (T50, removed).

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests` (`:shared`: JVM 927, Android host 635) | 0 failed | running |
| `:desktopApp:test` (320) | 0 failed | running |
| `:androidApp:testDebugUnitTest` (47) | 0 failed | running |
| `:androidApp:assembleDebug`, `:androidApp:lintDebug` | passed, 0 new errors, 14 warnings | running |
| The player is given title, channel and picture; incognito only the placeholder title | passed | running (unit test) |
| Next is offered with one video loaded, is handed to the app, and the old video stays shown while the next loads | passed | running (Robolectric, real ExoPlayer) |
| Next takes the queue first, then a related video, and loads it with no page drawing; ignored when the player is on a Short | passed | running (desktop harness) |
| Pictures and buttons in quick settings, lock screen, Niagara; Next with the screen off | not tried | compile-only |
| Untrusted controllers get read-only access; trust needs the other app to be visible and an enabled notification listener | as stated | reading Media3 1.11.1 source |

## 3. Files created/changed
- Android: `playback/VelaPlaybackService.kt` (`SystemControlsPlayer` replaces `NoQueuePlayer`), `playback/PlaybackRuntime.kt`, `MainActivity.kt`, `AndroidManifest.xml` (`<queries>`)
- Shared: `ui/nav/PlaybackStart.kt` (new: `startVideo`, `skipToNext`), `player/PlaybackSession.kt`, `ui/screens/VideoScreen.kt`, `ui/player/PlayerView.kt`
- Tests: `SystemControlsPlayerTest.kt` (new), `SystemNextTest.kt` (new), `PlaybackSessionTest.kt`
- Docs: `CHANGELOG.md`, `docs/TODO.md` (T51), this report

## 4. Decisions the spec didn't dictate
- Next does what the player's own button does: the queue, else the first related video that is not a Short.
- Previous is unchanged: it starts the video over (the in-app button goes to the earlier video).
- While the next video loads (60 s at most) the controls keep the old video, so the notification is not removed in between.
- For launchers, apps with a notification listener were made visible to Vela. Control stays limited to the system and apps with notification access, instead of opening it to every app.
- Downloaded videos now pass their channel name and saved picture too.
- The page and the system's Next share one way of starting a video (`startVideo`).

## 5. Known issues / unverified assumptions
- The Niagara fix assumes its player uses notification access. If its buttons still do nothing, the next step is to allow play, pause and next to any app.
- Likely, not tested: autoplay and the queue do not move on by themselves while the app is in the background, as that is driven by the screens.
- As with the in-app queue, a video changed by Next opens the video page, also if it was minimised.
- Pause pressed while the next video is loading is overridden when it starts.
- Next does nothing in Shorts, and nothing if no related video can be fetched (no message).
- Incognito switched on during a video leaves that video's title, and now channel and picture, in the system's controls until the next load (the title did this before).
- The saved picture of a download in a custom folder was not checked.
- 31 lint baseline entries no longer match anything; not regenerated.

## 6. Manual test checklist
1. Install: `./gradlew :androidApp:installDebug`. Open Vela once and play a video.
2. Quick settings player: picture, title, channel; play, pause and Next.
3. Same on the lock screen, with the screen off for a few minutes first.
4. Press Next three times in a row, waiting for each video: the notification stays and each video plays.
5. Queue two videos, press Next: the queued ones come in order.
6. Niagara's home screen player: picture, play, pause, Next. If it fails, check that Niagara has notification access, then close and reopen both apps.
7. Open Vela again after step 4: the page shows the video that is playing, without restarting it.
8. Play a downloaded video offline: picture and channel in quick settings.
9. In incognito: the controls show "Incognito" and no picture.
