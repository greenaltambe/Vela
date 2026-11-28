# 177: In-app updates from GitHub Releases

## 1. Summary
Vela checks its GitHub releases (at start, at most daily, switchable; and from About), offers a newer version, downloads this installation's file, checks it against `SHA256SUMS` and opens it.
The owner chose: check on by default, download and open. Offline tests, the Android compile and lint pass. **No download or install was run in a real app, and Vela's own releases were not queried.**

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Version order (alpha < beta < rc < final); highest newer release; drafts, older, non-version tags and foreign addresses dropped; checksum lookup | pass | running (`AppReleaseTest`) |
| Once a day, announce until "Later", setting off, failed check, remembered release, wrong checksum / cut download removed, no checksum no download | pass | running (`AppUpdaterTest`, fake network and platform) |
| Download hashed while written, named only after the check, HTTP errors, path names refused | pass | running (`UpdateFilesTest`, local HTTP server) |
| Install kind and file names; package opened, archive's folder opened | pass | running (`DesktopUpdatesTest`, fake file system and launcher) |
| Dialog and About section at 360×640: check, download, open, "Later" | pass; dialog screenshot looked at | running (`UpdateUiTest`, desktop harness) |
| GitHub's release list has the fields read; an asset download redirects once and stays HTTPS | yes (30 releases, 1.38 MB answer; limit 60 requests per hour) | running, on `yt-dlp/yt-dlp`, anonymous |
| `./gradlew allTests test :androidApp:compileDebugKotlin :androidApp:lintDebug` | pass; lint 0 errors | running (a first run failed on one wrong expectation in a new test) |
| Merged manifest has the permission and the file provider | yes | build output |
| Android download, "install unknown apps" step, system installer | not run | compile-only |
| Packaged desktop app: install-kind detection (`jpackage.app-path`), `xdg-open` of a .deb/.rpm; Windows | not run | compile-only |

## 3. Files created/changed
- Shared: `update/AppRelease.kt`, `update/AppUpdater.kt`, `ui/UpdateUi.kt` (new); `AppShell`, `ProfileMenu` (About), `AppServices`, `Settings`, `SettingsPages`, `shared/build.gradle.kts` (`GeneratedVersions.APP`).
- Network: `net-okhttp/UpdateFiles.kt`.
- Desktop: `DesktopUpdates.kt`, `main.kt`.
- Android: `update/AndroidUpdates.kt`, `res/xml/update_files.xml`, manifest (`REQUEST_INSTALL_PACKAGES`, `FileProvider`), `PlaybackRuntime`, `MainActivity`, `build.gradle.kts` (`core-ktx`).
- Tests: `AppReleaseTest`, `AppUpdaterTest`, `UpdateFilesTest`, `DesktopUpdatesTest`, `UpdateUiTest` (new).
- Docs: `CHANGELOG.md`, `README.md`, `RELEASING.md`, the plan's status, this report. `THIRD_PARTY_NOTICES.md` regenerated, unchanged.

## 4. Decisions the spec didn't dictate
- Uses the release list, not `/releases/latest`: that one leaves out pre-releases, and every Vela release so far is a beta by its tag.
- Settings > Updates: "Check for new versions of Vela" (on), "Offer beta versions" (on).
- A found version is announced in a dialog once; "Later" silences that version. It stays in About and under "About" in the profile menu.
- No `SHA256SUMS` entry means no download.
- Flatpak and run-from-source copies only get the release page.
- Desktop saves to `~/Downloads`; for the archives it opens the folder. No replacing in place.
- The check also runs in incognito (it carries no account or history).
- The remembered answer is stored under `release.`, so it is not backed up or synced.

## 5. Known issues / unverified assumptions
- The checksum comes from the same release as the file: it catches damaged downloads, not a compromised release. On Android the installer also requires the same signing key.
- A release signed with a throwaway key (workflow without the signing secrets) cannot be installed over the previous one.
- Installed copies up to 0.6.1-beta.7 do not have this: the first offered update is the one after the release that ships it.
- A debug build installs the release as a second app (the dialog says so).
- A download stops if the app's process ends, and there is no resume. If Vela is in the background when it finishes, Android may not show the installer; "Open the file" does.
- A custom .msi folder is taken for the .zip build. Mobile data is used without asking.

## 6. Manual test checklist
To be offered an update, build with an older version: set `VERSION_NAME=0.6.1-beta.1` in `version.properties`, and **restore it afterwards**.
1. Phone: `./gradlew :androidApp:assembleDebug`, then `adb install -r -d` the APK from `androidApp/build/outputs/apk/debug/`. Start the app: "Update available" appears with the newest release.
2. "Download and open": progress, then Android asks to allow installing; allow, return, "Open the file". The installer appears. A debug build gets a second app "Vela": uninstall it afterwards.
3. "Later", restart: no dialog. Profile menu > About still shows the version; "Check for updates" works, and in aeroplane mode it says it could not check.
4. Desktop: `./gradlew :desktopApp:createDistributable`, run `desktopApp/build/compose/binaries/main/app/vela/bin/vela`: the download puts the `.tar.gz` in Downloads and opens that folder.
5. `./gradlew :desktopApp:run`: only "Release page" is offered, and it opens in the browser.
6. Optional: `./gradlew :desktopApp:packageLinux`, install the rpm: "Download and open" opens the new rpm in the software installer.
7. Switch the check off in Settings > Updates, restart: no dialog.
