# 188 Release 0.6.1-beta.8: preparation

## 1. Summary
Version set to `0.6.1-beta.8` and the changelog entries moved under that heading. The CI checks that can run on this machine pass.
Nothing was committed, pushed or tagged.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `-p buildSrc test` (4 version-code tests) | pass with `JAVA_HOME` set to Gradle's JDK 21; with the system Java 25 it fails to start (no compiler), as in report 122 | running |
| `checkThirdPartyNotices` | pass | running |
| `:androidApp:assembleDebug lintDebug testDebugUnitTest` | pass | running (no device) |
| `allTests test` | pass | running |
| `:desktopApp:smokeTest` | pass | running |
| Changelog section for `0.6.1-beta.8` is what the release workflow reads | 23 lines extracted with the workflow's rule | running |
| Windows job, workflow lint, secret scan, release workflow | not run here | not run |
| CI state of `main` and the signing secrets on GitHub | not checked (`gh` is not installed) | not checked |
| The app on a phone or a desktop window | not run | not run |

## 3. Files created/changed
- `version.properties`, `CHANGELOG.md` (heading and compare links), `docs/TODO.md` (T01), this report

## 4. Decisions the spec didn't dictate
- Release prepared with T31 and T32 (Sync) open; both are older than this release's changes.

## 5. Known issues / unverified assumptions
- Without the four signing secrets the workflow signs with a throwaway key, and the APK will not install over earlier releases.
- This release changes the database (version 14). Installing an older version over it is not possible on Android.
- Fixes of reports 184 and 186 have not been tried in the running app.

## 6. Manual test checklist
1. Check the four `ANDROID_*` secrets exist (GitHub > Settings > Secrets and variables > Actions).
2. `git add -A && git commit -m "Version 0.6.1-beta.8: ..." && git push origin main`; wait for `ci` to pass.
3. Actions > `release` > Run workflow on `main` (dry run); download the artifacts.
4. Back up in the installed app, then `adb install -r Vela-0.6.1-beta.8-android-arm64.apk`: it installs over the old version with all data.
5. Run the checklists of reports 184 and 186.
6. `git tag v0.6.1-beta.8 && git push origin v0.6.1-beta.8`; check the published release's files and `sha256sum -c SHA256SUMS`.
