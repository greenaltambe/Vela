# 223 Android: music button in the picture-in-picture window

## 1. Summary
The picture-in-picture (PiP) window has a second button, a music note from the chosen icon theme.
It closes the window and keeps playing in the background. A paused video starts playing.
Built and unit-tested; not run on a device.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `:androidApp:assembleDebug` | passed | running |
| `:androidApp:testDebugUnitTest` | 46 tests, 0 failed | running |
| `:shared:jvmTest` | 926 tests, 0 failed | running |
| `:androidApp:lintDebug` | 0 new errors; 14 warnings, one in the new `IconBitmap.kt` (suggests the KTX `createBitmap`) | running |
| The note draws in all four themes and four Phosphor weights, seven different pictures, corner clear | passed | running (Robolectric, native graphics) |
| Button closes the window, sound goes on, notification works | not tried | compile-only |
| Android's handling of `moveTaskToBack` on a PiP window | the PiP removal code stops the activity and puts the task behind home, without removing it from recents | reading Android 14 source |

## 3. Files created/changed
- Android: `MainActivity.kt`, `IconBitmap.kt` (new)
- Shared: `ui/theme/AppIcons.kt` (`AppIconSet.shape`)
- Test: `androidApp/src/test/.../IconBitmapTest.kt` (new)
- Docs: `CHANGELOG.md`, `docs/TODO.md` (T50), this report

## 4. Decisions the spec didn't dictate
- The icon is the existing `AUDIO_TRACK` slot (a music note in every theme). Label: "Play in background".
- The button comes after play/pause.
- Play/pause keeps Android's system icons, so only the new button follows the theme.
- Auto-entering PiP is switched off from the press until Vela is on screen again.
- A theme change reaches the button at the next playback state change or on entering PiP.
- PiP calls are now skipped below Android 8: the earlier code called them without a check (recorded in the lint baseline), which would fail on Android 7.

## 5. Known issues / unverified assumptions
- In the Android source read, the step from `moveTaskToBack` to the PiP removal was seen only in a doc comment, not in the code. Phone makers' builds and other Android versions were not checked.
- The video is probably still downloaded while in the background, as the player is unchanged. Not measured. "Audio only" remains a separate setting.
- 22 lint baseline entries no longer match anything (7 of them the PiP `NewApi` ones); the baseline was not regenerated.
- Desktop tests were not run; the only shared change adds one method.

## 6. Manual test checklist
1. Install: `./gradlew :androidApp:installDebug`.
2. Play a video, go to the home screen, tap the small window: play/pause and a music note show.
3. Tap the note: the window closes and the sound goes on.
4. Lock the screen for a few minutes: the sound still goes on.
5. Use the notification to pause and play, then tap it: Vela opens on the video with picture.
6. Leave the app again while playing: the small window appears again.
7. Pause in the small window, tap the note: playback starts and the window closes.
8. Repeat step 2 with each icon theme (Customize > Icons), and one other Phosphor weight.
9. Open a YouTube link shared from another app, then repeat steps 2-3.
