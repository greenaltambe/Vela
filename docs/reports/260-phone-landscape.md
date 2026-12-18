# 260 Phone landscape: slim scrollable rail, videos open straight in fullscreen

## 1. Summary
Held sideways, a phone used Material's wide navigation rail (with its fold button and tall spacing), which cut the last tabs off the bottom of the screen. It now uses a slim strip (icon over name, scrollable, clear of the system bars, no fold button). A video opened while the phone is already sideways now goes straight to fullscreen instead of showing the inline player next to the rail.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `PhoneLandscapeUiTest`: at 800x360 without the desktop flag the rail shows at least four tabs and no `rail.toggle`; a video opened sideways asks for fullscreen once; opened upright it does not | pass | running (desktop test, synthetic window controls) |
| Full `:shared:jvmTest :desktopApp:test` | pass (BUILD SUCCESSFUL, 6m40s) | running |
| Real phone: rail spacing, scrolling, status-bar clearance, fullscreen entry and exit | not tested | compile-only (Android) |

## 3. Files created/changed
- `ui/nav/AppNavigation.kt`: `DesktopSideBar(phone = true)`: vertical scroll, safe-drawing top/bottom padding.
- `ui/AppShell.kt`: a window shorter than 500 dp (not desktop) uses that strip, always in its narrow form.
- `ui/screens/VideoScreen.kt`: `phoneSideways` effect: when the page is fully open on a phone wider than tall and not yet fullscreen, ask for fullscreen (once per video and expanding).
- New `desktopApp/src/test/.../PhoneLandscapeUiTest.kt`.

## 4. Decisions the spec didn't dictate
- The "Collapse the side rail" setting does not apply to the sideways phone (no fold button; always icons with names under them).
- Leaving fullscreen with the close button keeps the phone sideways and does not re-enter fullscreen until another video opens or the page is expanded again.
- Short windows are windows under 500 dp tall that are not the desktop build; tablets in landscape (taller) keep Material's rail.

## 5. Known issues / unverified assumptions
- Whether the strip's spacing looks right on the owner's phone is not seen; four tabs at about 64 dp each need roughly 260 dp, so a 360 dp-tall screen should fit them, with scrolling as the fallback.
- The expanded Material rail on tablets is unchanged and may have the same spacing issue; not looked at.

## 6. Manual test checklist
1. Phone sideways on Home: a narrow rail with every tab (Home, Subscriptions/Shorts, Explore, Library), no hamburger, nothing under the status bar; scrolls if the screen is very short.
2. While sideways, open a video: it goes to fullscreen at once (no inline player beside the rail).
3. In that fullscreen, tap the close button: you are back on the video page, still sideways.
4. Open a video upright: unchanged (inline player).
