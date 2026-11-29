# 211 Release preparation: 0.7.1

## 1. Summary
Version set to 0.7.1, with the "Change what it shows" note under that heading in the changelog. Nothing committed, tagged or pushed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `-p buildSrc test --rerun-tasks` (JDK 21) | 4 tests, 0 failures | running |
| `generateThirdPartyNotices :desktopApp:smokeTest :androidApp:assembleDebug` | pass; APK 0.7.1, versionCode 70100; no notice change | running |
| Offline tests, Android build and lint on commit `892db00` | 2366 tests, 0 failures | running (report 210) |
| CI, Windows, packages, signed APK | not run | not run |

## 3. Files created/changed
- `version.properties`, `CHANGELOG.md`
- `VelaVersion.kt` (comment), `docs/BUILDING.md`, `docs/RELEASING.md`: the wording of the numbering rule

## 4. Decisions the spec didn't dictate
- "Minor patch" was taken as 0.7.1. The numbering text now says a small release raises the last number, with or without something new.

## 5. Known issues / unverified assumptions
- 0.8.0 instead needs only `version.properties` and the changelog heading changed.

## 6. Manual test checklist
1. CI is green on `main` before tagging.
2. The release is titled "Vela 0.7.1 (beta)" with all files and a signed APK; 0.7.0 offers it and installs it.
