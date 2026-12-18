# 258 Touchpad sideways scrolling for every horizontal row

## 1. Summary
On desktop every sideways row (Home shelves, channel shelves, Subscriptions channel strip, chip rows, action pill rows) now scrolls with a two-finger sideways touchpad swipe (also shift + wheel). A vertical wheel or vertical swipe never moves a row, so the page scrolls even with the pointer over it. Mouse drag still works. Arrows at the row ends are unchanged.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `SideScrollUiTest`: horizontal wheel event moves a row; vertical wheel leaves it at the same place | pass | running (synthetic mouse events) |
| Full `:shared:jvmTest :desktopApp:test`, Android compile | pass (BUILD SUCCESSFUL, 7m38s) | running |
| A real touchpad on Linux (Flatpak) | not tested | needs the owner |

## 3. Files created/changed
- `ui/components/HScrollRow.kt`: new `Modifier.sideScrollByPointer` (drag + sideways/shift wheel), used by `HScrollRow` (LazyRow, used by carousels, ChipRow, shelves) and `HScrollableRow`; their own scrolling is switched off on desktop (`userScrollEnabled = false`, `horizontalScroll(enabled = false)`) so nothing else reacts to the wheel.
- New `desktopApp/src/test/.../SideScrollUiTest.kt`.

## 4. Decisions the spec didn't dictate
- A scroll counts as sideways if |dx| > |dy|, or Shift is held (some systems report a touchpad's sideways swipe as a vertical wheel plus Shift).
- Desktop rows no longer snap or fling on their own scrolling; they move by the amount of the wheel/drag (previous handler already did this).

## 5. Known issues / unverified assumptions
- Why the old handler did not react to the touchpad is not proven: the cause could be the row's native scrolling consuming or ignoring the event, or the platform reporting the swipe as Shift + vertical. The new code covers both but only a real touchpad confirms it.
- The debug screen's pill row is left as it was.

## 6. Manual test checklist
1. Home (desktop): two-finger swipe left/right over a shelf: it scrolls. Swipe up/down over the same shelf: the page scrolls, the shelf stays.
2. Subscriptions page: same on the channel strip at the top.
3. Channel page shelves and the chip rows (Home filter chips): same.
4. Mouse wheel over a row scrolls the page; shift + wheel scrolls the row; dragging with the mouse still scrolls it.
