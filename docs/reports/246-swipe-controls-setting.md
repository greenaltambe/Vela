# 246 · Settings switches for the fullscreen brightness and volume swipes

## 1. Summary
- Two new switches, **Swipe for brightness** and **Swipe for volume**, under Settings → Playback & quality → *Playing*, right after
  "Double-tap seek" and "Hold for fast playback" (the other player gestures). Both are on by default, so nothing changes until you switch one off.
- Each side is independent: off both, either one, or neither.
- A side that is off acts like the middle of the picture: the swipe is left to the page, so a swipe down there leaves fullscreen,
  and taps, double-tap seek, hold for fast playback and pinch-to-zoom work as before. With both off, the swipe handler is not installed.
- The swipes only exist on Android (desktop has no `PlayerLevels`), so both descriptions say "Android only.", like Volume boost.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Both on by default: an upward swipe on the left raises brightness, on the right raises volume | pass | run (`SwipeLevelsSettingUiTest`, desktop Compose UI test with a fake `PlayerLevels` and a fullscreen window) |
| Brightness off: brightness and "use system brightness" untouched, volume still changes | pass | run (same) |
| Volume off: volume untouched, brightness still changes | pass | run (same) |
| Both off: nothing changes; an upward swipe never leaves fullscreen | pass | run (same) |
| Brightness off: a swipe down on the left side leaves fullscreen (like the middle) | pass | run (same) |
| The new tests catch the bug: the setting checks removed from `PlayerView` temporarily | 4 of 5 fail (`expected 0.5 but was 0.94375` and similar); "both on" passes as it should; source restored | run |
| Placement: page "playback", section "Playing", right after `playback.holdSpeed`, both default on; no setting orphaned | pass | run (`SettingsPagesTest`) |
| All suites: shared jvm 985, shared Android host 687, desktop 361, androidApp 47 (Android main compiles) | all pass | run |
| Real swipes on a phone | not run | compile-only (the agent cannot run the Android app) |

## 3. Files created/changed
**Settings**
- `shared/.../core/settings/Settings.kt`: `swipeBrightness` (`playback.swipeBrightness`) and `swipeVolume` (`playback.swipeVolume`), booleans, default `true`, added to `all` after `holdSpeed`.
- `shared/.../core/settings/SettingCopy.kt`: their titles and one-line descriptions.
- `shared/.../core/settings/SettingsPages.kt`: both in the "Playing" section.

**Player**
- `shared/.../ui/player/PlayerView.kt`: parameters `swipeBrightness` / `swipeVolume` (default `true`). A side that is off does not count as an edge zone. With both off, the modifier is not added. They are pointer-input keys, so a change takes effect without leaving the player.
- `shared/.../ui/screens/VideoScreen.kt`: reads both settings and passes them to the fullscreen player and the page player.

**Release 0.8.4**
- `version.properties`: `VERSION_NAME=0.8.4`. `CHANGELOG.md`: `[0.8.4]` section and compare links. `./gradlew -p buildSrc test` passes (run with the Gradle-provisioned JDK 21; the system `java-25-openjdk` has no `javac`, so buildSrc's test toolchain could not compile with it).

**Tests**
- `desktopApp/src/test/.../ui/SwipeLevelsSettingUiTest.kt` (new, 5 tests).
- `shared/src/commonTest/.../core/SettingsPagesTest.kt`: one test for placement and defaults.

## 4. Decisions the spec didn't dictate
- **Two switches, not one four-way choice.** "Enable or disable either or both" maps directly to two on/off switches. Each can be found in search by its own words ("brightness", "volume", "swipe", "gesture").
- **Placement:** "Playback & quality" → *Playing*, next to the other gesture settings (double-tap seek, hold for fast playback). The page's summary line is unchanged.
- **Scope:** `playback.*` with `GLOBAL` scope, so it is synced and backed up with the other playback settings. It is not a `device.*` setting. On a desktop the switches are stored but have no effect.
- **A side that is off acts like the middle,** rather than blocking the swipe. This keeps the existing swipe-down-to-leave-fullscreen gesture working over the whole picture.
- **Still shown on desktop** with "Android only.", the same as Volume boost. No per-platform hiding exists in the settings registry.

## 5. Known issues / unverified assumptions
- Not checked on a device. The gesture code path is shared and tested on desktop with a fake `PlayerLevels`. The Android `PlayerLevels` (`MainActivity`) is unchanged.
- `VideoScreen` reads the two settings on recomposition, the same way as `seekStepSeconds` / `holdSpeed`. Changing them in Settings and returning to the video picks them up. The video page does not watch the settings revision for these values.
- Test note: with the fullscreen controls showing, the controls layer receives the touch instead of the picture. The tests let the controls hide (3 s) before swiping. This was already true and is unchanged.

## 6. Manual test checklist
1. Settings → Playback & quality: under *Playing*, after "Hold for fast playback", there are "Swipe for brightness" and "Swipe for volume", both on.
2. Play a video in fullscreen: swiping up or down on the left changes brightness, and on the right changes volume (as before).
3. Switch off "Swipe for brightness". In fullscreen, swipe up on the left: brightness does not change and no brightness pill appears. The right side still changes volume.
4. Still with brightness off: swipe down on the left. The player leaves fullscreen, as it does from the middle.
5. Switch brightness back on and volume off. Repeat steps 3 and 4 on the right side.
6. Switch both off. Swipes up on either side do nothing. A swipe down anywhere leaves fullscreen. A tap shows the controls, a double-tap seeks, a hold plays fast, and a pinch zooms.
7. Switch both on again. Everything is back to step 2.
8. Search Settings for "swipe": both switches are listed.
