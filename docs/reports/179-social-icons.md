# 179: Real network icons on the description chips

## 1. Summary
The chips drew a letter or symbol in a coloured circle. They now show each network's mark in its own colours, shaped like the app icon.
All 14 were rendered and looked at on the desktop harness. Offline tests and the Android compile pass.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| All 14 icons at chip size and large, light and dark | match the marks; Discord was garbled at first (arc flags), fixed and rendered again | running (temporary screenshot test, PNG looked at; test removed) |
| `./gradlew allTests test :androidApp:compileDebugKotlin` | pass (a first run failed the theme source scan; the colours moved to the theme package) | running |
| Owner: chips missing under a Sidemen video. NewPipe's description for `xnqwNPkrCvs`, 2026-11-28 | YouTube, Instagram and X links all recognised | running, live (temporary test, removed) |
| That description in the app's description panel | chips with icons shown | running (temporary screenshot test, removed) |
| Copies on the owner's devices at 16:37 | desktop running the installed Flatpak 0.6.1-beta.5; phone debug app installed 16:22, before the icon change (16:29); phone release app 0.6.1-beta.6 | read with `ps`, `flatpak info`, `adb` |
| Owner: chips worked once, stopped after tapping a link. Phone at 16:40: debug app updated 16:38; app on screen is the release one (`com.greenaltambe.vela`, 0.6.1-beta.6), opened by a YouTube link | tapping a YouTube link most likely leaves for the release app (inferred; the tap was not observed) | read with `adb` |
| Icons in the real app | "worked once" in the debug app | owner, by running |

## 3. Files created/changed
- Shared, new: `ui/theme/SocialLogos.kt` (path data), `ui/theme/SocialBadge.kt` (colours and drawing).
- Shared: `library/SocialLinks.kt` (letters and colours removed), `ui/screens/LinkedText.kt`, `ui/screens/ProfileMenu.kt` (About names Simple Icons).
- Docs: `CHANGELOG.md`, report 178, its plan, this report.

## 4. Decisions the spec didn't dictate
- Marks from Simple Icons 16.38.1 (CC0), fetched from its GitHub tag; numbers separated because Compose's path parser misread compact arc flags.
- LinkedIn is not in that set: "in" drawn by hand on a blue tile.
- Brand colours are the same in every theme.
- Instagram has its gradient; Facebook, Reddit, Spotify and YouTube keep their own outline, the rest sit on a rounded square.

## 5. Known issues / unverified assumptions
- The marks are trademarks of their owners; CC0 covers the drawing data only. Compared against my knowledge of the app icons, not side by side.
- Brand colours were chosen by hand.
- The GitHub tile has little edge contrast in a dark theme.

## 6. Manual test checklist
1. Open the Defunctland description (phone and desktop): Patreon, Facebook, Twitter (shown with the X mark) and Reddit look right.
2. Open a description with Instagram, TikTok or Discord links.
3. Check light and dark theme, and that tapping a chip still opens the link.
