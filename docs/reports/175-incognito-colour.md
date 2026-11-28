# 175: Incognito colour; what Home shows in incognito

## 1. Summary
The incognito tab, bar and profile button used the theme's inverse colour, which is near white in a dark theme (owner's screenshot). They are now a fixed violet.
Also answered what Home shows in incognito (section 4). Offline tests and the Android compile pass.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Tab strip (incognito tab selected and not selected) and bar, on default dark and light Material schemes | violet, text readable | running (temporary screenshot test, desktop harness, PNG looked at; test removed) |
| `./gradlew allTests test :androidApp:compileDebugKotlin` | pass | running |
| Colours in the real desktop window and with the app's own palettes | not run | compile-only |
| Profile button ring in violet | not looked at | compile-only |
| Android bar and profile button | not run | compile-only |
| Home contents in incognito | see section 4 | code reading |

## 3. Files created/changed
- Shared: `ExtraColors.kt` (`incognito`, `incognitoDim`, `onIncognito`, `incognitoAccent`), `IncognitoUi.kt` (bar), `ProfileMenu.kt` (profile button).
- Desktop: `TabStrip.kt`.
- Docs: this report.

## 4. Decisions the spec didn't dictate
- One violet for every theme and palette: selected `#5B46A0`, other incognito tabs `#3B3159`, text `#F5F1FF`.

Home in incognito (unchanged, as built in report 171):
- Shown: Continue watching (history from before), New from your subscriptions (local subscriptions of the active profile, fetched without the account), Shorts from subscribed channels.
- Hidden: the account's feed and YouTube chips, Because you watched, channels you watch a lot, interests, the sign-in card.

## 5. Known issues / unverified assumptions
- Continue watching and the subscription shelf show the owner's usual viewing on screen while incognito. Hiding them is not done.
- Text contrast of the new colours was judged by eye, not measured.
- The subscription heading missing from the owner's screenshot is assumed to be scrolled out of view.

## 6. Manual test checklist
1. `./gradlew :desktopApp:run`, press Ctrl+Shift+P: the tab is violet; switch to a normal tab and back, the two states are distinguishable.
2. Switch between light and dark theme: the tab, and the profile button, stay readable.
3. Turn incognito on from the profile menu, on the phone too (`./gradlew :androidApp:installDebug`): the bar is violet and "Exit" is readable.
