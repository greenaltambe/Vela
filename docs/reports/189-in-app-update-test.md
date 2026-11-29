# 189 In-app update: test copies for T02

## 1. Summary
Built a phone copy and a desktop copy that call themselves `0.6.1-beta.1`, so the published release is offered to them. `version.properties` is back at `0.6.1-beta.8`.
The owner reports that updating worked on Android. Desktop worked too.
Asked about desktop variants: only the installed one is downloaded. Found while checking: installed packages cannot update between betas (T33).

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Debug APK version name | `0.6.1-beta.1` | running (build output metadata) |
| Desktop app image built | `desktopApp/build/compose/binaries/main/app/vela/bin/vela` | running (file present; not started) |
| Version restored, no tracked file changed by the build | yes | running (`git status`) |
| The release is visible to an anonymous request | not checked | not run |
| Android: update from the test build | worked | run by the owner on a phone (steps not itemised) |
| Desktop: update from the test build | worked | run by the owner (steps not itemised) |
| Only the file of the installed variant is chosen | .deb, .rpm, archive, .msi and .zip each get their own; Flatpak and source get the release page | code reading; `DesktopUpdatesTest` |
| `rpm -U --test` of a package over the same version-release | refused: "package vela-0.1.0-1.x86_64 is already installed" | running (throwaway rpm database) |
| Package version of a beta | numeric part only, release always 1 (`desktopApp/build.gradle.kts`) | code reading |

## 3. Files created/changed
- This report; `docs/TODO.md` (T33). Build outputs only (ignored by git): `build/update-test/Vela-test-0.6.1-beta.1-debug.apk`, the desktop app image.

## 4. Decisions the spec didn't dictate
- Debug build for the phone: it can be installed over any debug version and needs no signing key. The release it downloads installs as, or over, the release app.

## 5. Known issues / unverified assumptions
- Owner decision: T33 waits for a new version numbering at the move to a full release.
- A true update of the app in place (release over release, from inside the app) can first be seen when `0.6.1-beta.9` is published.
- If the installed release app was signed with another key than the published APK, Android refuses it.
- A portable archive unpacked under `/opt` or `/usr` would be taken for a package install (code reading).
- Any later Gradle build makes `0.6.1-beta.8` again; install the saved APK, not `installDebug`.

## 6. Manual test checklist
1. Anonymous check: `curl -s "https://api.github.com/repos/greenaltambe/Vela/releases?per_page=3" | grep -E 'tag_name|Not Found|SHA256SUMS'` lists `v0.6.1-beta.8` and `SHA256SUMS`.
2. Phone: `adb install -r -d build/update-test/Vela-test-0.6.1-beta.1-debug.apk`, open "Vela" (debug). "Update available" appears; if not, profile menu > About > "Check for updates".
3. "Download and open": progress; allow installing when asked; return; "Open the file"; the installer appears and succeeds for the release app.
4. "Later", restart: no dialog; About still offers it. In aeroplane mode "Check for updates" says it could not check.
5. Desktop: run `desktopApp/build/compose/binaries/main/app/vela/bin/vela`, "Download and open": `Vela-0.6.1-beta.8-linux-x64.tar.gz` lands in Downloads and the folder opens. Unpack and start it.
6. Settings > Updates: switch the check off, restart: no dialog.
7. Afterwards: `./gradlew :androidApp:installDebug` puts the debug app back at beta.8.
