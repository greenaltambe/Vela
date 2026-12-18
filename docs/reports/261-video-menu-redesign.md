# 261 Video three-dot menu: roomier, expressive buttons, round handle

## 1. Summary
The video menu had a 64 dp thumbnail, a 14 sp title and 72 dp tiles pressed together. Now: a 120 dp thumbnail with medium corners, the title in titleMedium and the channel in bodyMedium with space between them, 24 dp side padding, expressive tonal buttons (Material's shape-morphing button, same as the app's other buttons) for Play next / Queue / Download / Share, 56 dp rows with more padding, and a round drag handle with 12 dp above and 10 dp below. The handle change applies to every bottom sheet.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Compile `:shared`, `:desktopApp`, `:androidApp` | pass | compile |
| Full `:shared:jvmTest :desktopApp:test` (video menu tags kept: `video.menu.playNext`, `addToQueue`, `download`, `share`, rows) | pass (BUILD SUCCESSFUL, 7m20s) | running |
| How it looks, the shape morph on a phone | not looked at | needs the owner |

## 3. Files changed
- `ui/screens/Common.kt`: header, `MenuTile` (now `FilledTonalButton` with `ButtonDefaults.shapes()`), row padding/height.
- `ui/components/VelaSheet.kt`: round handle (`CircleShape`, 40x5 dp, padding 12/10).

## 4. Decisions the spec didn't dictate
- Tiles are 84 dp tall (were 72); the menu is taller by about 40 dp, rows scroll as before.
- The shape-morphing buttons are the four quick actions; the list rows stay plain rows (a shape on every row would crowd the list).

## 5. Known issues / unverified assumptions
- Not seen on a device: the tile text colours come from the tonal button defaults.
- The new handle also changes every other bottom sheet (a few dp taller).

## 6. Manual test checklist
1. Phone portrait: open the three dots on a video with a long title: the title shows in full, with space around the picture.
2. Press and hold a quick tile: its shape changes while pressed; tap runs the action.
3. Look at any other sheet (Share, Settings): the handle is a round pill with even space above and below.
