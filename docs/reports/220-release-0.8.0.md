# 220 Release preparation: 0.8.0

## 1. Summary
Version set to 0.8.0, with the unreleased notes under that heading in the changelog. Nothing committed, tagged or pushed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `-p buildSrc test --rerun-tasks` (JDK 21) | 4 tests, 0 failures | running |
| `generateThirdPartyNotices checkThirdPartyNotices :desktopApp:smokeTest :androidApp:assembleDebug` | pass; APK 0.8.0, versionCode 80000; no notice change | running |
| Offline tests, Android build and lint on the step 5 tree, before the version change | 2403 tests, 0 failures | running (report 219) |
| CI, Windows, packages, signed APK | not run | not run |

## 3. Files created/changed
- `version.properties`, `CHANGELOG.md`

## 4. Decisions the spec didn't dictate
- 0.8.0, not 0.7.2: this release adds features (icon themes, hiding Home, translucent bars).

## 5. Known issues / unverified assumptions
- The entries under "To confirm" in `docs/TODO.md` have not been reported as tested, several of them new in this release.

## 6. Manual test checklist
1. CI is green on `main` before tagging.
2. Dry run the `release` workflow, install its APK and start the desktop build.
3. The release is titled "Vela 0.8.0 (beta)" with all files and a signed APK; 0.7.1 offers it and installs it.
