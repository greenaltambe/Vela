# 219 Translucent bars: the desktop top bar (T45)

## 1. Summary
Step 5, the last: on desktop with "Translucent bars" on, Home, Explore, Subscriptions, Library and the other pages under the window's bar scroll beneath it, blurred, with Home's chips on the same strip.
Pages with their own header and the side bar start below it. Fixed: a click on an empty part of a see-through header could open the video hidden behind it.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test`, `:androidApp:assembleDebug`, `:androidApp:lintDebug`, `:desktopApp:smokeTest` | pass, 2403 tests, 0 failures | running |
| Home, Explore, Subscriptions, Library at 1280x800: under the bar, first row below it, blurred strip as wide as the page, side bar unmoved | pass | running (`FrostedDesktopBarUiTest`) |
| Bell and app mark still work over the page; History, Settings, Search and a channel start below the bar | pass | running (`FrostedDesktopBarUiTest`) |
| Clicks across the desktop bar, phone bar, Search, channel and History headers open nothing; the same click below does | pass | running (`ClickThroughUiTest`); failed on the desktop bar and Search before the fix |
| Blur under the desktop bar, light | seen | running (desktop screenshot) |
| The real desktop window, dark theme, mouse wheel, full screen | not run | not verified |
| Anything on an Android phone | not run | compile-only |

## 3. Files created/changed
- Desktop bar: `AppShell.kt`, `Components.kt`
- Click fix: `FrostedBar.kt`, `OwnBarPage.kt`, `ChannelScreen.kt`, `AppShell.kt`
- Tests: `FrostedDesktopBarUiTest.kt`, `ClickThroughUiTest.kt` (new)
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- The side bar stays solid, and its part of the top bar looks as before.
- Pages with their own header are not run under the desktop bar: their own header already blurs them.
- Every see-through header now takes the clicks on its empty parts, on phone too.

## 5. Known issues / unverified assumptions
- The Search header's click fault was in commit `0ac0eb8` (step 4); this change fixes it.
- The thin line under the strip starts at the page's left edge, not over the side bar.
- The mouse wheel over a see-through bar does not scroll the page (as with solid bars; not tried in a real window).
- Blur cost was not measured, on desktop or phone.

## 6. Manual test checklist
Translucent bars on.
1. Desktop: Home, Explore, Subscriptions, Library: scroll; content blurs under the bar and Home's chips, the side bar does not move.
2. Click empty spots on the bar over a video: nothing opens. Search, bell, profile, menu and back still work.
3. History, Settings, Search, a channel: nothing is hidden under the desktop bar.
4. Open a video, go full screen and back; fold the side bar; narrow the window until the bar moves to the bottom.
5. Phone: on Search results, tap beside the field and the chips over a video: nothing opens.
6. Dark theme, and switch Translucent bars off: as before.
