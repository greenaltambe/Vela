# 237 · Desktop: minimising made the video grow first (T63)

## 1. Summary
In a window at least 1000 dp wide, the open video page has two columns: the picture is in the left column (1.6 of 2.6 of the width), with related videos on the right.
The minimise morph only knew the one-column layout, whose open picture is the whole page width. At the first frame of minimising (progress below 0.99), the page
switched to that layout, so the picture jumped to the window's width (it looked like fullscreen) and then shrank into the mini player. Phones never reach 1000 dp,
which is why mobile was fine. The morph now starts and ends at the two-column picture position, and the related column stays beside it, fading with the details.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Two-column window (1400×1000): the picture never grows as the sheet goes 1.0 → 0.98 → 0.9 → 0.6 → 0.3; the related column is still there at 0.98 | passes | run (`MinimiseMorphUiTest`) |
| The same test without the fix | fails: the picture went from 726 px to 1158 px wide at 0.98 | run (fix briefly undone) |
| Ctrl+M, the player, wellbeing UI tests | 31 of 31 pass | run (`ShortcutsUiTest`, `PlayerPolishTest`, `WellbeingUiTest` and the new test) |
| Full desktop UI suite, Android unit tests | `:desktopApp:test` 329 of 329, `:androidApp:testDebugUnitTest` 47 of 47 pass | run |
| How it looks frame by frame on a real desktop | not run | owner to check |
| Android | not run | compile-only (narrow layouts unchanged) |

## 3. Files created/changed
- `shared/src/commonMain/kotlin/.../ui/screens/VideoScreen.kt`: in the morph, the picture's open size is the left column when the window is two-column; the details pane is that column's width with the related videos and panels in a right column.
- `desktopApp/src/test/kotlin/.../ui/MinimiseMorphUiTest.kt` (new).
- `CHANGELOG.md`, `docs/TODO.md` (T63).

## 4. Decisions the spec didn't dictate
- The morph copies the open layout's geometry (left column 1.6 of 2.6, picture 16:9 under the top inset; right column full height) rather than switching layouts at a different moment. Any other switch point would still show a jump.
- The related column fades and slides with the details (same alpha and offset), so the two columns leave together.

## 5. Known issues / unverified assumptions
- The column width is computed as in the open layout's `Row` weights; a rounding difference of one pixel between the two is possible and not visible.
- A window resized across 1000 dp in the middle of the morph switches layouts on the next frame.

## 6. Manual test checklist
1. Desktop, wide window, video page open (not fullscreen): Ctrl+M. The video shrinks straight into the mini player without growing first.
2. The same by swiping (dragging) the page down.
3. From the mini player, Ctrl+M again: the page opens smoothly to the two columns.
4. Narrow the window below about 1000 dp and repeat 1 to 3: unchanged, as before.
5. Android: minimise and reopen a video, which should be as before.
