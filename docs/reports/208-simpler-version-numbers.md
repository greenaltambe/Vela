# 208 Simpler version numbers (T33)

## 1. Summary
Versions are now three plain numbers: 0.x.y is a beta, 1.0.0 the first official release; the next is 0.7.0. Each release gets its own desktop package version, which fixes T33.
Offline tests, the Android build, lint, the desktop smoke test and a local .rpm build pass. Nothing committed or released.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `-p buildSrc test --rerun-tasks` (JDK 21) | 4 tests, 0 failures: codes rise, 0.7.0 is above 60129, endings refused | running |
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` | 2364 tests, 0 failures | running |
| The APK's version | 0.7.0, versionCode 70000 | running |
| `generateThirdPartyNotices :desktopApp:smokeTest :desktopApp:packageLinux` | pass; built `vela-0.7.0-1.x86_64.rpm`; no notice change | running |
| rpm orders 0.7.0 above the installed 0.6.1 | yes (`rpm.vercmp`) | running |
| The app offers 0.7.0 to 0.6.1-beta.9 | pass (`AppReleaseTest`; the ordering code is the one beta.9 has) | running (fake release list) |
| .deb, .msi, Flatpak, the release workflow, updating an installed copy | not run | not run |

## 3. Files created/changed
- Version: `version.properties`, `buildSrc/.../VelaVersion.kt`, `VelaVersionTest.kt`
- App: `AppRelease.kt`, `AppUpdater.kt`, `UpdateUi.kt`, `Settings.kt`, `LookSettings.kt`, `AppReleaseTest.kt`
- Release and docs: `release.yml`, `RELEASING.md`, `BUILDING.md`, `README.md`, bug report template, a comment in `desktopApp/build.gradle.kts`, `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- New things raise the middle number, fixes only the last.
- Endings such as `-beta.1` are refused by the build, so two releases cannot share a package version again.
- 0.x releases are normal GitHub releases titled "Vela 0.x.y (beta)", not marked pre-release; the app shows "(beta)" after the number.
- The "Offer beta versions" switch is removed. Releases marked pre-release are now offered to nobody: that is how to take one back, or to share a trial build.
- Old tags and releases stay as they are.

## 5. Known issues / unverified assumptions
- .deb and .msi upgrades are expected to work for the same reason as .rpm, untested.
- Copies at 0.6.1-beta.9 or older keep their old update rules; a release without the pre-release mark is offered to all of them.

## 6. Manual test checklist
1. Release 0.7.0 (`docs/RELEASING.md`): the release title ends "(beta)" and it is not marked pre-release.
2. Beta.9 on the phone and desktop offers 0.7.0 and installs it; the installed .rpm upgrades without `--replacepkgs`.
3. Settings > Updates shows "Vela 0.7.0 (beta)" and has no beta switch.
