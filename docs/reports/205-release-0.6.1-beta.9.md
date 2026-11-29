# 205 Release preparation: 0.6.1-beta.9

## 1. Summary
Version set to 0.6.1-beta.9 and the changelog's unreleased entries moved under it. Nothing committed, tagged or pushed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `-p buildSrc test --rerun-tasks` (with a JDK 21; the system Java has no compiler) | 4 tests, 0 failures | running |
| `generateThirdPartyNotices` | no change | running |
| `:desktopApp:smokeTest`, `:androidApp:assembleDebug` | pass; APK is 0.6.1-beta.9, versionCode 60129 | running |
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` on commit `ebc380e`, before the version change | 2335 tests, 0 failures | running (report 204) |
| CI, Windows, Flatpak, signed release APK, secret scan | not run | not run |

## 3. Files created/changed
- `version.properties`, `CHANGELOG.md`

## 4. Decisions the spec didn't dictate
- The full offline run was not repeated for a version-only change.

## 5. Known issues / unverified assumptions
- T33: desktop packages of all 0.6.1 betas share one package version, so an installed .rpm (and probably .deb) will not upgrade from beta.8 by itself.
- Items under "To confirm" in `docs/TODO.md` ship untested on devices.

## 6. Manual test checklist
1. CI is green on `main` before tagging.
2. The release has all files and `SHA256SUMS`; the APK is not named `-unsigned`.
3. On the phone and the desktop, beta.8 offers the update and installs it (T02).
4. Replay the video that showed "command seek failed" (report 204).
