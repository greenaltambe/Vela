# 254 Fullscreen: description and comments beside the picture; captions without hold

## 1. Summary
In fullscreen the title is a button: it opens the description in a panel on the right and the picture shrinks beside it. A Comments button in the bottom row opens the comments the same way. Tapping the title or the button again closes the panel. Also: the player's Settings menu has a Captions row and a right-click on the captions button opens the captions menu (no hold on desktop). The side sheet's rounded corners no longer clip the title (fixed 24 dp radius, 28 dp room above and below).

## 2. Verification
| check | result | verified-by-running vs compile-only |
|---|---|---|
| `:shared`, `:desktopApp`, `:androidApp` compile | pass | verified-by-running |
| Desktop UI tests: PlayerPolish, Shortcuts, PlayerFailure, SwipeLevels, MinimiseMorph, CommentLink, WatchedBars, SheetLayout | pass | verified-by-running (desktop) |
| Debug APK installed on the phone | installed | compile-only for behaviour |
| Fullscreen split layout, panel width, bottom row fit with the picture narrowed | not seen | not verified |
| No new test for the title tap or the Comments button | none written | not verified |

## 3. Files created/changed
- `shared/.../ui/screens/VideoScreen.kt`: the comments and description panel definitions (and the player state they read) moved above the fullscreen branch; the fullscreen branch is a Row: picture (weight 1) plus a 38% (320-400 dp) side panel (`video.sidePanel`) while the description or comments is open.
- `shared/.../ui/player/PlayerView.kt`: `onTitleClick`, `onOpenComments` (button `player.comments`), Captions row in Settings (`player.settings.captions`), right-click on captions.
- `shared/.../ui/player/PlayerControls.kt`: `onSecondaryClick` on the round buttons.
- `shared/.../ui/components/VelaSheet.kt`: fixed corner radius and padding.
- `docs/reports/254-fullscreen-description-comments.md`

## 4. Decisions the spec didn't dictate
- Same behaviour on desktop fullscreen (the code is shared).
- Description and comments are exclusive; opening one closes the other. Chapters still open in their own panel.
- The panel is closed by the title, the Comments button, the panel's own close control, or the Back key (it is taken before leaving fullscreen).
- Panels stay open when fullscreen is left; they then show on the page as usual.
- The Comments button is hidden when comments are turned off in settings.

## 5. Known issues / unverified assumptions
- The bottom row gets narrower with the panel open; on a small phone buttons may crowd. Not checked on a device.
- Comments panel header still has its drag-down-to-close gesture, which is odd in a side panel.
- Comments load as on the page; if they have not loaded yet the panel shows its loading state.

## 6. Manual test checklist for the user
1. Phone landscape fullscreen: tap the title. The description opens on the right, the picture shrinks. Tap the title again: it closes.
2. Tap the comments button (bottom row): comments open on the right; open a thread, scroll, load more.
3. Description link, timestamp and chapter tap still work in the panel.
4. Back key closes the panel first, then leaves fullscreen.
5. Open Settings from the player while a panel is open.
6. Side sheets (Settings, Quality): the title is no longer cut by the curved corner.
7. Desktop: right-click the CC button opens captions; Settings has a Captions row.
