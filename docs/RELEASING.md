# Releasing

Maintainers only. The workflows never push, tag or publish by themselves: a tag starts a build, and the result is a **published** release anyone can download.

## Release checklist

1. `main` is green on CI (`ci` workflow: Linux tests, Android build and lint, Windows compile and tests, licence notices, workflow lint, secret scan).
2. Bump `version.properties` (`VERSION_NAME=0.8.0` for a larger release, `0.7.1` for a small one; see `docs/BUILDING.md`, Versions). Check `./gradlew -p buildSrc test` still passes.
3. Update `CHANGELOG.md`: move the `[Unreleased]` entries under a new `## [0.8.0]` heading (the workflow takes the release notes from that section and fails without it); update the compare links at the bottom.
4. If dependencies changed: `./gradlew generateThirdPartyNotices` and commit the result.
5. Commit, then **dry run**: Actions > `release` > Run workflow (workflow_dispatch) on `main`. It builds the APK, the Linux packages, the Flatpak bundle and the Windows packages, runs the smoke tests and uploads the artifacts; it creates no release.
   Download the artifacts and try them (install the APK, run `bin/vela --smoke-test`, start the Windows build on a real machine).
6. Tag and push: `git tag v0.8.0 && git push origin v0.8.0`. The tag must equal `v` + `VERSION_NAME`, or the workflow stops at its first job.
7. The `publish` job creates a **published** release (titled "(beta)" below 1.0.0, never marked pre-release) with all files, `SHA256SUMS`, and build provenance attestations.
8. Check the release: file names (`Vela-<version>-android-arm64.apk`, `...-linux-amd64.deb`, `...-linux-x86_64.rpm`, `...-linux-x64.tar.gz`, `...-linux-x86_64.flatpak`, `...-windows-x64.msi`, `...-windows-x64.zip`), that the APK is **signed** (not `-unsigned`), and the checksums
   (`sha256sum -c SHA256SUMS`). With the GitHub CLI, `gh attestation verify <file> --repo <owner>/<repo>` verifies provenance. The attestation step is best-effort: if the run warns that it failed (seen: "error fetching tlog entry (404)"), re-run the `publish` job, or say in the release notes that it has no provenance.
9. **Rollback**: do not delete users' ability to update. If a release is bad, mark it "pre-release" on GitHub (the app then stops offering it) or delete the *release* (not the tag history of signed builds you want to keep), publish a fixed version with a higher `VERSION_NAME`
   (Android refuses downgrades, so a fix is always a new, higher version), and note it in the changelog.

### In-app updates

The app looks at this repository's releases (`UPDATE_REPO` in `AppRelease.kt`) and offers the highest version newer than its own; drafts and releases marked pre-release are ignored. So a release the app can update to needs: a tag `v<VERSION_NAME>`, the file names of step 8, `SHA256SUMS`, and an APK signed with the **same key** as the installed one (Android refuses anything else). To try a build without offering it to anyone, mark its release pre-release.

### Secrets used by the release workflow

| Secret | Content |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | the release keystore, `base64 -w0 <file>` |
| `ANDROID_KEYSTORE_PASSWORD` | store password |
| `ANDROID_KEY_ALIAS` | key alias |
| `ANDROID_KEY_PASSWORD` | key password |

Without them the release workflow signs with a key made for that run (a local build without a key stays **unsigned**). Create the key with `scripts/generate-keystore.sh` and **back it up in two places**: losing it means nobody can update the app.

## Setting up the repository (once, and for a fork)

1. Settings > Actions > General > Workflow permissions: **Read repository contents**. Keep secrets unavailable to pull requests from forks (the default).
2. Settings > Secrets and variables > Actions: add the four Android secrets above. Without them the release APK is signed with a key made for that run, so a later release cannot update it (Android asks to uninstall first).
3. Settings > Code security: enable **Dependabot alerts** and security updates, **Secret scanning** with **Push protection**, and **Private vulnerability reporting** (needed for `SECURITY.md`).
4. Settings > Branches: protect `main`, requiring the `ci` checks (test-linux, android, windows-compile, licences, actionlint, secret-scan).
5. In a fork, change `UPDATE_REPO` (`AppRelease.kt`), the links in `.github/ISSUE_TEMPLATE/config.yml` and those at the bottom of `CHANGELOG.md`.
6. Before making a repository public, check its **history**, not only its files, for personal data (`docs/reports/46-publish-prep.md`, section 1).
