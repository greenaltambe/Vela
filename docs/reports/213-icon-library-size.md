# 213 What Google's icon library costs in size (T43)

## 1. Summary
Dropping `material-icons-extended` and carrying only the icons Vela uses would shrink the release APK by 4.3 MB (10 %) and the Linux portable archive by 36.9 MB (22 %).
Measured in a throwaway copy of the project with stand-in icons; nothing in the app was changed.

## 2. Verification
Commit `79ca6ae`. Both builds: `:androidApp:assembleRelease` (unsigned, R8 off), `:desktopApp:createDistributable :desktopApp:portableTarball`.

| Measure (bytes) | With the library | Without | Saved | Verified by |
|---|---|---|---|---|
| Release APK | 42,255,254 | 37,966,450 | 4,288,804 (10 %) | running |
| APK code (dex), uncompressed | 71,174,868 | 48,698,420 | 22,476,448 (32 %) | running |
| Desktop app folder | 305,033,508 | 266,381,553 | 38,651,955 (13 %) | running |
| Linux portable .tar.gz | 165,851,842 | 128,945,767 | 36,906,075 (22 %) | running |

| Check | Result | Verified by |
|---|---|---|
| What would be copied in: 73 icons and 12 filled forms | 85 shapes, 2,176 path commands, about 29 KB as SVG text | running |
| The app with the real copied icons | not built | not run |
| .deb, .rpm, Flatpak, Windows packages | not measured | not run |

## 3. Files created/changed
- `docs/TODO.md` (T43), this report

## 4. Decisions the spec didn't dictate
- Owner's choices (2026-11-29): Phosphor as the first other icon theme; an icon a theme lacks, or has in only one of outline and filled, comes from Material as a pair.

## 5. Known issues / unverified assumptions
- The 29 KB of real shapes is not in the "without" figures; it is under 0.1 % of the saving's base.
- Build time and memory use were not compared.
- Copied Material shapes need their Apache-2.0 notice kept.

## 6. Manual test checklist
1. Nothing to test: the app is unchanged.
