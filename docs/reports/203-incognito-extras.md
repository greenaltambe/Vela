# 203 Incognito extras (T13)

## 1. Summary
Android incognito gained a second share entry, "Vela (incognito)", leaves its screen out of the recent-apps view, and asks the keyboard not to learn.
Offline tests, the Android build and lint pass. Nothing was run on a device.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (second run; the first stopped on two compile errors) | 2335 tests, 0 failures | running |
| The built app offers two share entries; only the second asks for incognito | pass | running (Robolectric, simulated Android 14) |
| Keyboard flag added, other options kept | pass | running (Robolectric) |
| Before Android 13 the window is made secure while hidden, and released after | pass | running (Robolectric, version number faked) |
| A shared link turns incognito on, clears the queue, opens the page, asks nothing after a long absence; Exit returns to Home | pass | running (`IncognitoTest`) |
| Recent-apps preview on Android 13+, the keyboard flag on real text fields, the share sheet's look | not run | compile-only |

## 3. Files created/changed
- `androidApp`: `IncognitoAndroid.kt` (new), `MainActivity.kt`, `auth/CaptchaActivity.kt`, `AndroidManifest.xml`, `res/values/strings.xml`, `IncognitoAndroidTest.kt` (new)
- `shared`: `privacy/Privacy.kt` (`choose`), `ui/IncognitoUi.kt` (`openSharedInIncognito`), `IncognitoTest.kt`
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- Android 13 and later hide only the recent-apps preview. Older versions use the secure window flag, which also blocks screenshots and screen recording in incognito.
- Sharing to the incognito entry turns on the ordinary app-wide incognito, which stays until Exit. Text with no YouTube address still turns it on.
- The incognito entry is in the share sheet only, not in "Open with".
- The captcha screen is hidden from recent apps too.

## 5. Known issues / unverified assumptions
- A keyboard may ignore the request not to learn.
- Web pages inside Vela (sign-in, captcha) do not carry the keyboard request.
- Vela stays listed in recent apps; only its picture is left out.

## 6. Manual test checklist (Android)
1. In another app share a YouTube link: "Vela (incognito)" is offered next to Vela. Choose it: the incognito bar shows and the video opens; History does not record it.
2. With incognito on, open recent apps: Vela's card shows no content. Exit incognito, open recent apps again: the content shows.
3. In incognito tap the search field: the keyboard shows its incognito sign, if it has one (Gboard does).
4. Share a link to plain "Vela" with incognito off: it opens normally.
