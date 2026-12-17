# 255 Compact sheets and an animated fullscreen side panel

## 1. Summary
Menus are shorter and denser: a slim drag handle, a one-line header (title, then the value or video name), 48 dp rows with the current value at the row end, no per-row entrance animation. Quality, Sleep timer, Volume boost, Playback speed and Caption style use chip grids (all options visible at once); Share is one row of three 72 dp tiles; Save to has "New playlist" as its first row; the video's three-dot menu has a row of four tiles (Play next, Queue, Download, Share) above compact rows. In fullscreen the description/comments panel now opens and closes with a transition and the picture resizes with it; the swipe-to-dismiss drives the same value.

## 2. Verification
| check | result | verified-by-running vs compile-only |
|---|---|---|
| `:shared`, `:desktopApp`, `:androidApp` compile | pass | verified-by-running |
| All desktop `*UiTest` classes, `PlayerPolishTest`, `SettingItemTest` | pass | verified-by-running (desktop) |
| New `CompactSheetsUiTest` (400x800 window): Share sheet 228 dp, tiles 72 dp; Save sheet 236 dp, rows 48 dp, "New playlist" first | pass | verified-by-running (desktop, bottom-sheet layout) |
| Quality/Speed/Sleep/Caption style/Settings/video-menu heights | not measured | not verified |
| Side panel animation smoothness (video resizes every frame) | not seen | not verified |
| Debug APK installed and opened | yes | compile-only for behaviour |

Before/after heights were not measured for the old layout; the old numbers in the plan (~550 dp Quality, ~420 dp Speed) are from reading the code.

## 3. Files created/changed
- `shared/.../ui/components/VelaSheet.kt`: slim drag handle.
- `shared/.../ui/player/PlayerControls.kt`: `PlayerMenuSheet` one-line header; `PlayerMenuRow` rewritten as a 48 dp selectable row with a `value` slot (the `index` parameter is kept and ignored); chips without entrance animation and 48 dp high; Speed without the large readout, 5 chip columns, 48 dp step buttons.
- `shared/.../ui/player/PlayerView.kt`: Quality, Sleep timer and Volume boost as chips; Settings menu shows values at the row end; Caption style preview 64 dp with 4-column Size chips.
- `shared/.../ui/screens/ShortsMenus.kt`: speed shown in the header.
- `shared/.../ui/screens/ShareSheet.kt`, `SaveSheet.kt`, `Common.kt`: as above.
- `shared/.../ui/screens/VideoScreen.kt`: `panelProgress` animation, layout-time width, drag drives the progress.
- `desktopApp/src/test/.../CompactSheetsUiTest.kt` (new), `docs/reports/255-compact-sheets.md`.

## 4. Decisions the spec didn't dictate
- Test tags are unchanged, except Quality and Sleep options are now chips with tags `player.quality.<height|auto>` and `player.sleep.<label>`, not `player.menu.row`.
- Stats for nerds stays a row under the Quality chips.
- Switching between description and comments while the panel is open swaps instantly (no cross-fade).
- The panel keeps its last content while closing so it does not go blank mid-animation.

## 5. Known issues / unverified assumptions
- Resizing the video every frame may stutter on a slow phone. If it does, the fallback is to scale the picture instead of resizing it.
- Sleep timer chips use 3 columns so "End of video" fits; at large font sizes labels do not wrap (`softWrap = false` in the shared chip) and may be cut off.
- The Audio track and Captions menus are still lists (labels can be long); Search filters and the feed/group sheets only gained the shell changes.
- The video menu's header title is one line now; long titles are cut.
- The compact list row keeps Material's selected colour but is no longer a `SegmentedListItem` (no pressed-shape morph).

## 6. Manual test checklist for the user
1. Portrait: open Settings from the player. Rows are tighter, values (720p, 1x, Off) sit at the right.
2. Quality: all resolutions are visible as chips without scrolling. Pick one: it applies and closes.
3. Playback speed: the value is in the header; slider with - and +, chips below. Sleep timer and Volume boost likewise.
4. Caption style: Size and Background are one row of chips each, the preview is small, the creator-style switch below.
5. Share: three tiles in a row. Save to: "New playlist" is the first row.
6. Three-dot menu on a video card: four tiles on top, compact rows below.
7. Fullscreen landscape: tap the title: the panel slides in and the video shrinks smoothly. Tap again: reverse. Drag the panel slowly: the video follows. Check it stays smooth.
8. TalkBack: rows read "Quality, 720p"; chips read selected state. Largest font size: nothing unreachable.
