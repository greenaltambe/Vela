# 248 · Hold or swipe the profile button to switch accounts

## 1. Summary
- **Tap** the profile button in the top bar: the Profile menu opens, as before.
- **Hold** it: a compact account list opens right under the button. Every account is listed with its picture, name and masked e-mail ("On this device" for Local), and the current one has a tick. You can tap one, or, still holding, slide onto one and let go to switch to it. A right-click on desktop opens the same list.
- **Swipe** the button up to switch to the next account, or down for the previous one. The order is that of the accounts list, and it wraps round. The new account's name shows as a small pill under the button for 1.6 s, with a haptic tick.
- These gestures only work when there is more than one account and you are not in incognito. Otherwise the button is a plain tap button, as before.
- **Animation (follow-up):** when the account changes, the picture slides vertically: the old one leaves and the new one comes in (280 ms, fading). Swipe up: the new picture rises from below. Swipe down: it drops from above. A pick from the list or the menu moves the same way, by the accounts' order. While you swipe, the picture follows your finger (up to 10 dp) and springs back when you let go. The name pill fades and slides in.
- The menu's "Switch account" line now has a hint: "Or hold your picture in the top bar, or swipe it up or down."

## 2. Verification
| Check | Result | How |
|---|---|---|
| A tap still opens the Profile menu and not the list | pass | run (`ProfileQuickSwitchUiTest`, desktop Compose UI test) |
| A hold opens the list with all 3 accounts; tapping one switches to it and closes the list | pass | run (same) |
| Hold, slide onto the 2nd account, let go: it becomes active and the list closes | pass | run (same) |
| Swipe up switches to the next account and shows the name pill; swiping down twice wraps round to the last; no menu opens | pass | run (same) |
| One account: a swipe and a hold change nothing and open no list | pass | run (same) |
| The tests catch breakage: with release-to-switch and the swipe disabled, `holdSlideAndLetGoSwitches` and the swipe test fail; source restored | 2 of 5 fail as expected | run |
| Existing `AccountSwitcherUiTest` (menu → Switch account) | pass | run |
| Animation: 100 ms after a swipe both the old ("L") and new ("P") pictures are in the button; after 1 s only the new one | pass | run (`theNewPictureSlidesInRatherThanSnapping`, paused test clock) |
| The animation test catches a snap: with all durations set to 0 it fails; source restored | fails as expected | run |
| Full suites after the animation: desktop 367, Android main compiles | all pass | run / compile-only |
| Full suites (before the animation): desktop 366, shared jvm 986, Android main compiles | all pass | run / compile-only for Android |
| Real touch on a phone (haptics, the popup opening while the finger stays down) | not run | compile-only |

## 3. Files created/changed
**UI**
- `shared/.../ui/screens/ProfileMenu.kt`:
  - `ProfileButton` now has its own gesture reading (`profileGestures`), a ripple driven by a shared interaction source, and accessibility semantics: click "Profile menu", long click "Switch account", and the custom actions "Next account" and "Previous account".
  - New `QuickSwitcher` popup.
  - The name pill shown after a swipe.
  - The hint on the menu's "Switch account" line.
  - The avatar is an `AnimatedContent` keyed on the account id; a `direction` state set by the gesture picks the slide way; an `Animatable` drives the follow-the-finger offset.

**Tests**
- `desktopApp/src/test/.../ui/ProfileQuickSwitchUiTest.kt` (new, 6 tests including the animation).

## 4. Decisions the spec didn't dictate
- **Swipe direction:** up goes to the next account and down to the previous one, following the accounts list order (Local first, then accounts in the order they were added) and wrapping round. This is the same direction as Instagram's swipe on the profile tab.
- **When a swipe switches:** on release, and only if the finger ended more than the touch slop above or below where it started. A swipe that comes back to where it started does nothing.
- **What the list holds:** accounts only, with no "Add account" or "Manage" entries. Those stay in the Profile menu, as asked ("list of account options").
- **Letting go after a hold:** if you lift your finger off every row (including without moving), the list stays open so you can tap. Lifting over a row switches to that account.
- **Incognito:** the gestures are off there. The button shows the incognito icon, so a switch would happen out of sight, and the account is not used anyway.
- **The name pill:** after a swipe the avatar alone can look alike (or be a letter tile), so the name is shown. No pill after a pick from the list, because you just saw the name.

## 5. Known issues / unverified assumptions
- The slide timing (280 ms) and the follow distance (10 dp at 0.4× the finger) were chosen by eye and not tuned on a device.
- The incognito icon does not animate. Switching is off in incognito anyway.
- On Android the list is a separate popup window that opens while the finger is still down. The assumption is that Android keeps sending that touch to the button's window until the finger lifts, so hold-and-slide works. It is verified on desktop only.
- The top bar does not scroll, so a vertical swipe on the button should not fight any page gesture. Pull-to-refresh on Home was not checked on a device.
- A swipe makes a short vertical move on a 44 dp target. If it proves too easy to trigger by accident while tapping, the threshold (currently the system touch slop) can be raised.

## 6. Manual test checklist
1. With at least two accounts (for example Local and one Google account), tap the profile picture: the usual Profile menu opens.
2. Hold the picture: you feel a buzz and a list of all accounts appears under it, with a tick on the current one.
3. Still holding, slide down onto another account (its row highlights) and let go: the app switches to it and the list closes.
4. Hold again, let go without moving: the list stays open. Tap an account: it switches. Tap outside or press Back: it closes.
5. Swipe the picture up: the next account becomes active and its name shows briefly under the button. Swipe down: you go back.
6. With three or more accounts, keep swiping one way: it wraps round past the end.
7. Turn on incognito: hold and swipe do nothing special and tap opens the menu.
8. Sign out until only one account remains: hold and swipe do nothing special.
9. On desktop: right-click the picture and the list opens. Hold-and-drag with the mouse also works.
10. Swipe up slowly: the picture moves up a little with your finger. Let go: the new picture slides up into place and the old one leaves upward. Swipe down: everything moves the other way.
11. Pick an account from the hold list or the menu: the picture slides too, with no jump.
12. On Home, swipe down on the picture: it switches account and does not start pull-to-refresh.
