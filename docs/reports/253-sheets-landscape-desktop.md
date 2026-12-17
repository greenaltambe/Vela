# 253 Sheets: side panel in landscape and on desktop

## 1. Summary
Every sheet goes through `VelaSheet`. In a window wider than tall (phone in landscape or fullscreen, any desktop window) it is now a side panel on the end edge: full height, 320-400 dp wide, video still visible on the left, with a Close button. In a taller window it is the same bottom sheet as before. Player submenus (Quality, Speed, Caption style, Audio, Boost, Sleep timer; Shorts Captions/Style/Speed) show a Back arrow in the panel to return to the menu they came from. Fixed 320/420 dp list caps now follow the window height.

**Follow-up (desktop):** the full-height side panel put the menu far from the mouse. On desktop (a window that provides `WindowControls`) a sheet is now a 360 dp card (up to 80% of the window height) that opens next to where the pointer last pressed: above the click when it was in the lower half, below it otherwise, kept inside the window. The side panel stays for the phone in landscape. Esc, a click outside, or Close dismiss the card. Files: `VelaSheet.kt` (`AnchoredCard`, `SheetAnchor`, `trackSheetAnchor`), `AppShell.kt` (tracks presses), `SheetLayoutUiTest.kt` (new desktop test). A menu opened with the keyboard alone opens at the last click, or centred if there was none.

## 2. Verification
| check | result | verified-by-running vs compile-only |
|---|---|---|
| `:shared`, `:desktopApp`, `:androidApp` compile | pass | verified-by-running |
| New `SheetLayoutUiTest`: 1280x720 gives a 320-400 dp panel on the right edge, full height, Close dismisses; 400x1200 keeps the bottom sheet with no Close | pass | verified-by-running (desktop) |
| Existing sheet/menu UI tests (Share, Settings items, Shortcuts, Local/YouTube feeds, Groups, Minimise morph, Comment links, Player polish/failure, Swipe levels, Account actions) | pass | verified-by-running (desktop) |
| Debug APK installed on the phone | installed, not opened | compile-only for behaviour |
| Desktop card next to the click (`desktopMenuOpensNextToTheClick`); all `*UiTest` classes | pass | verified-by-running (desktop) |
| Where the card lands relative to the real button, with the real player | not seen | not verified |
| Panel on a real phone in fullscreen (system bars, cutout, IME) | not seen | not verified |
| Screen reader, 200% font, keyboard Tab/Up/Down order | not tested | not verified |

## 3. Files created/changed
- `shared/.../ui/components/VelaSheet.kt`: bottom sheet or end panel by window shape; `LocalSheetPanel`, `sheetListMaxHeight()`; panel is a `Dialog` with its own scrim, `paneTitle`, Close button (`sheet.close`), safe-drawing and IME padding, slide-in (fade only with Reduce motion).
- `shared/.../ui/player/PlayerControls.kt`: `PlayerMenuSheet(onBack = ...)`, Back arrow (`sheet.back`) and room for Close in the panel; `PlayerMenuRow` has no entrance animation in the panel.
- `shared/.../ui/player/PlayerView.kt`: `menuFrom` remembers the menu a submenu was opened from; Back returns there.
- `shared/.../ui/screens/ShortsMenus.kt`: submenus use Back instead of acting as dismiss.
- `shared/.../ui/settings/SettingItem.kt`, `ui/screens/DownloadRulesScreen.kt`, `ui/screens/SubscriptionGroupsUi.kt`: list caps via `sheetListMaxHeight`.
- `desktopApp/src/test/.../SheetLayoutUiTest.kt` (new), `docs/reports/253-sheets-landscape-desktop.md`.

## 4. Decisions the spec didn't dictate
- The rule is window shape (width > height), not device type, so a narrow tall desktop window gets the bottom sheet.
- Portrait is unchanged (no Close button; drag handle and scrim as before).
- The panel scrim and panel use tap gestures, not `clickable`, so screen readers do not see one giant button.
- Row height stays at Material's default, not 48 dp compact; the panel is full height and scrolls.

## 5. Known issues / unverified assumptions
- Android draws the panel in a dialog window. In immersive fullscreen the system bars may flash or the panel may not reach the screen edge. Not seen on a device.
- No explicit initial focus or focus return to the opening button, and no custom Up/Down row navigation: only Compose's default Tab order and Esc/Back to close. The plan asked for more; not done.
- Chip column counts and the Common.kt video menu header were not changed.
- In-page panels (chapters, description, comments, chat) and dialogs were not touched or checked.
- `rememberModalBottomSheetState` shows a deprecation warning (pre-existing).

## 6. Manual test checklist for the user
1. Phone landscape, fullscreen: tap Settings. A panel opens on the right, the video stays visible on the left, the system bars stay hidden.
2. In it tap Quality, then the Back arrow: you return to Settings. Close (top right) and a tap on the dimmed video both close it.
3. Repeat with Caption style, Speed, Sleep timer, Save to, Share, the video's three-dot menu, a Settings picker with a long list.
4. Rotate to portrait with a menu open: it becomes a bottom sheet; portrait behaves as before.
5. Desktop: open Settings in the player at full window: panel on the right, Esc closes, Tab reaches Close and the rows. Shrink the window narrower than tall: bottom sheet.
6. Turn on TalkBack and set font size to the largest: panel title is announced, nothing is cut off, Close is reachable.
