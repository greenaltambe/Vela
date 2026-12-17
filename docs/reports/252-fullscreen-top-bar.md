# 252 Fullscreen top bar: title, channel, minimise

## 1. Summary
The player's top-left Back arrow is now a Minimise button (chevron down) on mobile and desktop, in fullscreen and on the page. It sends the video to the mini player. Fullscreen also shows the video title with the channel name in small text under it, between the buttons and the right edge. Minimising from fullscreen no longer rotates the phone: landscape stays landscape and portrait stays portrait.

## 2. Verification
| check | result | verified-by-running vs compile-only |
|---|---|---|
| `:shared`, `:androidApp`, `:desktopApp` compile | pass | verified-by-running |
| `ShortcutsUiTest`, `PlayerPolishTest`, `PlayerFailureUiTest`, `SwipeLevelsSettingUiTest` (desktop UI) | pass | verified-by-running |
| Title and channel layout in fullscreen | not seen | not verified |
| Android: minimise from landscape fullscreen keeps landscape | not run | compile-only |
| Full `allTests`, live tests | not run | not run |

## 3. Files created/changed
- `shared/.../ui/player/PlayerView.kt`: top row uses the chevron-down icon ("Minimise video"); fullscreen title and channel column (`player.fullscreen-title`).
- `shared/.../ui/screens/VideoScreen.kt`: `minimiseVideo` used by the page player and the fullscreen player (leaves fullscreen without turning the screen, then collapses the sheet).
- `shared/.../ui/platform/PlatformUi.kt`: `WindowControls.exitFullscreenKeepOrientation()`, default is `toggleFullscreen()` when fullscreen.
- `androidApp/.../MainActivity.kt`: overrides it with `applyFullscreen(false, byUser = false)`, which hands rotation back to the sensor instead of locking portrait.
- `docs/reports/252-fullscreen-top-bar.md`

## 4. Decisions the spec didn't dictate
- Test tag `player.back` is kept so tests and the layout stay as they were; only the icon, description and action changed.
- The small portrait player's top-left button is also Minimise (its action was already collapse), so the control means one thing everywhere.
- The title appears in fullscreen only; the page already shows it below the picture.
- The close (X) button stays.

## 5. Known issues / unverified assumptions
- Landscape minimise relies on the sensor staying landscape when the phone is held sideways with auto-rotate on. With auto-rotate off the screen may turn upright. Not tested on a device.
- While minimised in landscape the app shows its normal landscape layout with the system bars back. Expanding the mini player in landscape goes straight to fullscreen (existing behaviour).
- `DownloadLiveTest` (lines ~219, 242) and `DesktopUiLiveTest` (~152) click `player.back` expecting to navigate back; it now minimises. Live tests, not run.

## 6. Manual test checklist for the user
1. Phone, portrait: open a video, tap the chevron top-left: it minimises, the phone stays portrait.
2. Phone: turn sideways (fullscreen). Top bar shows minimise, close, then the title with the channel under it. Long titles end in an ellipsis.
3. In landscape fullscreen tap minimise: the mini player shows, the screen stays landscape. Tap the mini player: back to fullscreen.
4. Hold the phone upright, go fullscreen with the button, tap minimise: stays portrait.
5. Desktop: chevron on the page and in fullscreen minimises; there is no back arrow. Esc, Ctrl+M and Ctrl+X still work.
