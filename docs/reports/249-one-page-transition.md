# 249 · One page transition everywhere

## 1. Summary
- Page changes used to animate in different ways. Pushed pages and Back faded and slid. Tab switches and the search page only did a quick crossfade, and the search field also had its own scale/drop-in on top. That is why search felt different.
- There is now one transition, `VelaMotion.pageTransition`, used for every page change. The new page fades in over 240 ms and slides in from one fifth of its width (at most 96 dp). The old page fades out over 160 ms and slides half as far the other way.
- Direction: a push, the search page and a later tab come in from the right; Back and an earlier tab come in from the left. A replace (a new search from the search page, or a Settings page picked beside the list) only crossfades.
- The search field's own entrance is gone, so search comes in exactly like every other page.
- The two-pane Settings detail pane uses the same transition. It used to be a plain default fade.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Incoming page's left edge 64 ms in (400 dp window): tab 57, search 57, push 57, Back −57, earlier tab −57, replace 0 px | pass (all equal or mirrored) | run (`PageTransitionUiTest`, paused test clock) |
| The test catches the old behaviour: tabs set back to no slide → fails (`a later tab comes in from the right: 0.0`); source restored | fails as expected | run |
| Full suites: desktop 368, shared jvm 986, Android main compiles | all pass | run / compile-only for Android |
| Smoothness of tab switches on a phone | not measured | compile-only (the agent cannot run the Android app) |

## 3. Files created/changed
**Motion**
- `shared/.../ui/look/Motion.kt`: `VelaMotion.pageTransition(m, toward, maxShiftPx)` and `PAGE_SHIFT_MAX` (96 dp).

**Navigation**
- `shared/.../ui/AppShell.kt`:
  - `AnimatedDestination` uses `pageTransition` for every action. The special cases for tabs and search are removed.
  - New `navDirection(action, tabOrder)`.
  - Each page is wrapped in a box tagged `destination.<Route>` for tests.
- `shared/.../ui/screens/SettingsHost.kt`: the detail pane uses `pageTransition` with the navigator's last action.
- `shared/.../ui/screens/SearchScreen.kt`: the field's own entrance animation (`searchFieldEnter`) is removed.

**Tests**
- `desktopApp/src/test/.../ui/PageTransitionUiTest.kt` (new).

## 4. Decisions the spec didn't dictate
- **Which style became the standard:** the push/Back fade-and-slide, since that is how most pages already moved. Its distance on a phone is unchanged (a fifth of the width). The 96 dp cap only affects wide desktop windows, which used to slide by up to a fifth of the window.
- **Replaces stay a plain crossfade:** a replace is the same place showing new content, such as searching again or picking another Settings page. Sliding there would suggest going forward.
- **Tab order:** tab direction follows the `TopLevelRoutes` order (Home, Explore, Shorts, Subscriptions, Library, Downloads), as before. Pages such as search or a channel count as Home, so a tab press from them moves as if from Home.
- **Left alone because they are not page changes:** the video page (it expands from the mini player as its own layer), sheets and dialogs, and in-page `AnimatedContent` such as Library's selection bar.
- **Reduced motion / Performance mode:** still a short crossfade only.

## 5. Known issues / unverified assumptions
- Tabs were made fade-only earlier because sliding two whole pages while the new one loads stuttered on the phone. They slide again now, by the same small distance as pushes. If the stutter comes back, the fix is to keep the slide and lighten the first frame of the heavy tabs, not to bring back a different animation.
- The two-pane Settings detail pane slides only for pushes inside it (for example Customize → a Customize page). Pages picked from the list on the left crossfade.

## 6. Manual test checklist
1. Tap Search in the top bar: the search page slides in from the right, the same way as opening a channel or History.
2. Press Back: it slides back out to the right and the previous page comes in from the left, the same as Back from any page.
3. Switch tabs left to right in the bottom bar (Home → Subscriptions): the new tab comes in from the right. Going right to left, it comes in from the left. Watch for stutter on Home and Subscriptions.
4. On the search page, run a search, then pick a recent search: the results crossfade in place without sliding.
5. Open Settings → a page → a sub-page: same slide. Back: same reverse slide.
6. Desktop, wide window: click the top-bar search pill. It slides in like other pages, with no extra drop-in of the field. In Settings, picking pages on the left crossfades the right pane.
7. Turn on Reduce motion (or Performance mode): every page change is a short crossfade.
