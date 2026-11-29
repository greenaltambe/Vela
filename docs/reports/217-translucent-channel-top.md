# 217 Translucent bars: the channel page's top bar and tabs (T47)

## 1. Summary
Step 3: with "Translucent bars" on, a channel page runs under its top bar. When the tab row reaches the bar, the two are shown as one blurred strip, as Home's chips are.
With the switch off the page is as before.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test`, `:androidApp:assembleDebug`, `:androidApp:lintDebug` | pass, 2390 tests, 0 failures | running |
| Page under the bar, header starts below it; tabs pin right under the bar, once, and join the strip; they return to the page at the top | pass | running (`FrostedChannelUiTest`, 400x800) |
| Choosing tabs from the strip keeps it pinned | pass | running (`FrostedChannelUiTest`) |
| "Hide channel tabs on scroll": the strip shrinks to the bar and comes back | pass | running (`FrostedChannelUiTest`) |
| Last video scrolls clear of the bottom bar; solid bars unchanged (also the 13 older channel tests) | pass | running |
| Blur behind the strip, light and dark | seen | running (desktop screenshots) |
| Pull to refresh, returning to a scrolled channel, sideways swipe between tabs, wide window | not run | compile-only |
| Anything on an Android phone | not run | compile-only |

## 3. Files created/changed
- `ChannelScreen.kt`
- Tests: `FrostedChannelUiTest.kt` (new)
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- With translucent bars the tab row is an ordinary row of the page that is moved to the strip when it reaches the bar; a self-pinning row would stop behind the bar. Only one is on screen at a time.
- The thin line under the bar shows from the start, as on Home.
- The channel name appears in the bar as soon as the tabs are pinned.
- A wide desktop window's channel page is translucent too.

## 5. Known issues / unverified assumptions
- Commit `71a35f0` holds the page change and the new test as they were mid-run; one assertion fails there until the follow-up test fix is committed.
- With translucent bars, a vertical drag that starts on the pinned tab row does not scroll the page (from reading how the layers sit; with solid bars it does).
- Blur cost while scrolling a channel on the phone is not measured.
- Channel pages with very little content cannot pin the tabs, with either kind of bar.

## 6. Manual test checklist
Translucent bars on, on the phone.
1. Open a channel: the header starts below the bar, nothing is hidden.
2. Scroll up: the tabs reach the bar and the content shows blurred behind both, with no jump or flicker.
3. Tap other tabs and swipe sideways between them while pinned.
4. Scroll back to the top: the tabs sit under the header again.
5. Pull to refresh at the top: the sign shows below the bar.
6. Switch on "Hide channel tabs on scroll": the tabs slide away and return, and the blur follows.
7. Open a video from far down, come back: same place.
8. Try dragging the page starting on the pinned tabs: say if it bothers you.
9. Translucent bars off: as before.
