# 214 Icon themes, with Phosphor (T43)

## 1. Summary
Screens ask for an icon by meaning and get the chosen theme's shape; Customize now has "Icons" with Material (default) and Phosphor.
Google's icon library is gone: the app carries only its 72 icons, which made the release APK 4.3 MB and the Linux archive 36.9 MB smaller. Offline tests, the Android build and lint pass.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Material shapes copied out of the library and read back | 85 of 85 give the same path, command for command | running (temporary test, library still present) |
| Offline tests | 2372, 0 failures (one desktop test updated and its module rerun after the full run) | running |
| `:androidApp:assembleDebug :androidApp:lintDebug`, `:androidApp:assembleRelease`, `:desktopApp:smokeTest` | pass | running |
| `checkThirdPartyNotices` | pass | running |
| Material covers every icon; Phosphor too; every shape reads as a path starting inside its grid; filled shapes only on selectable icons and different | pass | running (`AppIconsTest`) |
| A missing icon, or one with only half its pair, comes from Material, whole | pass | running (`AppIconsTest`, made-up partial theme) |
| Back and playlist flip in right-to-left layouts in both themes | flag set | running (flag only; not looked at) |
| Choosing Phosphor in Customize changes the setting and the app | pass | running (desktop test harness) |
| All icons of both themes, the picker and Home in Phosphor | draw correctly | running (screenshots looked at, light theme) |
| Android phone; dark screenshots; saved Look through Sync and Backup | not looked at | compile-only / reading |

| Size (bytes) | Before (report 213) | After | Saved |
|---|---|---|---|
| Release APK (unsigned) | 42,255,254 | 37,993,338 | 4,261,916 |
| APK code, uncompressed | 71,174,868 | 48,776,708 | 22,398,160 |
| Desktop app folder | 305,033,508 | 266,415,835 | 38,617,673 |
| Linux portable .tar.gz | 165,851,842 | 128,978,228 | 36,873,614 |

## 3. Files created/changed
- New: `AppIcons.kt` rewritten (`IconSlot`, `IconShape`, `IconPack`, `AppIconSet`, `IconSets`), `MaterialShapes.kt`, `PhosphorShapes.kt`, `tools/icon-path.py`, `IconThemeUiTest.kt`
- Removed: `MaterialOutlined.kt`, `MaterialFilled.kt`, the `material-icons-extended` dependency
- Changed: `Appearance.kt`, `LookSettings.kt`, `SettingCopy.kt`, `SettingsPages.kt`, `CustomizeScreens.kt`, `ProfileMenu.kt` (About), and the screens that named filled icons or Explore's topics
- Tests: `AppIconsTest.kt`, `CustomizeUiTest.kt`, `SettingsUiTest.kt`, `SettingsPagesTest.kt`, `LookSettingsTest.kt`
- `THIRD_PARTY_NOTICES.md`, `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- Icon names are a fixed list in code (`IconSlot`), each marked selectable or not. `bolt` became `shorts`; the unused `visibility` went.
- Material shapes and their right-to-left flags are kept exactly, so the default looks as before.
- Phosphor: regular weight; fill weight for selected shapes and for play, pause, rewind, forward and skip, which are hard to see as thin outlines on a video.
- The setting is `look.iconTheme`, under Customize with a preview; it is saved and synced like other look settings.
- Phosphor 2.1.1 taken from the npm registry, its published checksum verified; MIT text added to the notices.

## 5. Known issues / unverified assumptions
- Not themed, on purpose: Android notification and picture-in-picture icons, the launcher icon, the Vela mark, hand-drawn shapes in comments, social network marks.
- Phosphor's lines are lighter than Material's. Its download icon differs only in the arrow head between off and on (Material's does the same).
- The shape files were made by a one-off script; a new icon is added by hand, with `tools/icon-path.py` for its path.
- The About screen names the icon licences; the full MIT text is in the repository's notices file, not shown in the app.

## 6. Manual test checklist
1. Customize > Icons > Phosphor: tabs, top bar, player, Shorts, settings and Explore change at once; Undo returns.
2. In both themes: the open tab's icon is filled; Like, Save and the notification bell look different when on.
3. Player controls are easy to see on a bright video in both themes, phone and desktop.
4. Restart: the theme is kept. Back to Material: everything looks as in 0.7.1.
5. Phone: no blank or missing icon anywhere.
