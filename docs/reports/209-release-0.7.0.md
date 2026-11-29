# 209 Release preparation: 0.7.0

## 1. Summary
The unreleased notes are now the 0.7.0 section of the changelog; the version was already 0.7.0. The owner tried the new feeds and reported that they work, so T11 and T12 left the to-do list.
Nothing committed, tagged or pushed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Version tests, all offline tests (2364, 0 failures), Android build and lint, desktop smoke test, .rpm build, licence notices | pass on commit `a01719a`'s content | running (report 208); not repeated, only documents changed since |
| Local feeds and YouTube feeds | "this works" (platforms not stated) | owner |
| CI, Windows, .deb, Flatpak, signed APK, secret scan, workflow lint of the changed release step | not run | not run |

## 3. Files created/changed
- `CHANGELOG.md`, `docs/TODO.md`, this report

## 4. Decisions the spec didn't dictate
- T11 and T12 were taken as confirmed by the owner's report.

## 5. Known issues / unverified assumptions
- First release with the new numbers and the first run of the changed publish step.
- Items still under "To confirm" in `docs/TODO.md` ship untested on devices.

## 6. Manual test checklist
1. CI is green on `main` before tagging.
2. The release is titled "Vela 0.7.0 (beta)", is not marked pre-release, and has all files with `SHA256SUMS`; the APK is not named `-unsigned`.
3. Beta.9 on the phone and desktop offers 0.7.0 and installs it; an installed .rpm upgrades without `--replacepkgs` (T02, T33).
