# 225 Release preparation: 0.8.1

## 1. Summary
Version set to 0.8.1, with the unreleased notes under that heading in the changelog and the compare links updated.
Nothing committed, tagged or pushed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `-p buildSrc test --rerun-tasks` (JDK 21) | passed | running |
| `checkThirdPartyNotices :androidApp:assembleDebug` | passed; APK 0.8.1, versionCode 80100 | running |
| `allTests`, desktop and Android tests, Android lint on this code, before the version change | passed | running (report 224) |
| CI, Windows, packages, smoke test, signed APK | not run | not run |

The buildSrc tests failed to start under the system's JDK 25, which has no compiler here; Gradle's downloaded JDK 21 was used.

## 3. Files created/changed
- `version.properties`, `CHANGELOG.md`, this report

## 4. Decisions the spec didn't dictate
- 0.8.1 as asked (a patch release), though it adds two features.

## 5. Known issues / unverified assumptions
- T51 in `docs/TODO.md` (system media players) has not been reported as tested.

## 6. Manual test checklist
1. Test T51 on the phone (report 224, section 6).
2. Commit and push; wait for CI to pass.
3. Dry run the `release` workflow and install its APK.
4. Tag `v0.8.1` and push the tag; check that 0.8.0 offers the update and installs it.
