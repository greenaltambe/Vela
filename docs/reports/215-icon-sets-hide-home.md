# 215 Material Rounded, Fluent, Phosphor weights; hiding Home (T43, T44)

## 1. Summary
Customize > "Icons" is now its own page with Material (default), Material Rounded, Fluent and Phosphor, the last in Thin, Light, Regular and Bold.
Home can be hidden (Customize > Navigation bar): Vela opens on Subscriptions, Home's feed is not asked for, and nothing leads back to Home.
Fixed on the way: settings arriving by Sync or a restored backup now act at once. Translucent bars were inspected only (section 5).

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test` | 2378 tests, 0 failures | running |
| `:androidApp:assembleDebug :androidApp:lintDebug`, `:androidApp:assembleRelease`, `:desktopApp:smokeTest`, `checkThirdPartyNotices` | pass | running |
| Every shape of all 7 packs lies on its grid and fills at least 35 % of it | pass | running (`IconThemeUiTest`) |
| Each theme and weight has every icon, except what is listed as borrowed (Material Rounded: download) | pass | running (`AppIconsTest`) |
| All themes and weights drawn side by side | no blank or misplaced icon | running (screenshot looked at, light only) |
| Choosing a theme and a Phosphor weight; the weight is offered only with Phosphor | pass | running (desktop test harness) |
| Home hidden: opens on Subscriptions, no Home tab, account Home reads: 0 | pass | running (`HomeHiddenUiTest`, fake account) |
| Home hidden: Ctrl+number follows the visible tabs; selecting Home and leaving incognito land on Subscriptions | pass | running (`HomeHiddenUiTest`) |
| Switch in Customize acts at once, the open page stays, Back no longer reaches Home | pass | running (`HomeHiddenUiTest`) |
| Page stack: a link opened before the screen stays on top, no page twice | pass | running (`NavConfigTest`) |
| The three new/changed look settings travel by Sync; the app is told to read them again | pass | running (`SyncServiceTest`, local folder) |
| Restored backup applies at once; Android background sync applies at once | built | compile-only |
| Anything on an Android phone | not run | compile-only |

| Size (bytes) | After report 214 | Now | Added |
|---|---|---|---|
| Release APK (unsigned) | 37,993,338 | 38,056,954 | 63,616 |
| Desktop app folder | 266,415,835 | 266,489,783 | 73,948 |
| Linux portable .tar.gz | 128,978,228 | 129,063,388 | 85,160 |

## 3. Files created/changed
- Icons: `MaterialRoundedShapes.kt`, `FluentShapes.kt` (new), `PhosphorShapes.kt` (four weights), `AppIcons.kt`, `Appearance.kt`, `tools/icons.py` (new, replaces `tools/icon-path.py`)
- Hide Home: `Navigator.kt`, `NavConfig.kt`, `AppShell.kt`
- Settings and screens: `LookSettings.kt`, `SettingCopy.kt`, `CustomizeScreens.kt`, `ProfileMenu.kt` (About)
- Applying synced and restored settings: `SettingsResolver.kt`, `SyncDomains.kt`, `SyncService.kt`, `AppServices.kt`, `SyncWorker.kt`, `BackupScreen.kt`
- Tests: `HomeHiddenUiTest.kt` (new), `IconThemeUiTest.kt`, `AppIconsTest.kt`, `NavConfigTest.kt`, `SyncServiceTest.kt`, `LookSettingsTest.kt`
- `THIRD_PARTY_NOTICES.md`, `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- Icons moved from the Customize hub to their own page: four previews made the hub too long. The hub row names the theme and weight.
- Material Symbols: rounded, weight 400. Fluent: the 24 size, regular and filled. Both from npm (`@material-symbols/svg-400` 0.49.0, `@fluentui/svg-icons` 1.1.347), checksums verified.
- A selectable icon drawn the same off and on gets Material's pair (only Material Rounded's download).
- Play, pause, rewind, forward and skip use the filled shape in every theme added here, so Phosphor's weight does not change them.
- Hidden Home is replaced by Subscriptions, which cannot be hidden. A page already open stays; showing Home again moves nobody.
- The new settings are look settings: saved in a Look and synced with settings, so hiding Home on one device hides it on the others.
- Home's own settings pages stay; Customize > Home says that Home is hidden.

## 5. Known issues / unverified assumptions
- With Home hidden, what exists only there is out of reach until it is shown again: Home shelves, YouTube's chips and custom feeds, and your own Home feeds. Library still lists recently watched videos.
- With Home hidden the start animation ends without waiting for Subscriptions to load.
- New screenshots in dark theme were not looked at. Right-to-left layouts were checked by flag only.

### Translucent bars: where else (read from code, not tried)
The switch shows blur only on Home, Explore and Subscriptions (`Route.drawsUnderBar()`). Elsewhere the bars are drawn translucent but the page ends at their edge, so nothing shows through.

| Order | Place | Work | Size |
|---|---|---|---|
| 1 | Library, a Home shelf's "See all", a channel's playlist, Diagnostics: top and bottom bar | let the list run under the bars; shelf and playlist lists already add the room | small |
| 2 | Bottom bar on Search, Channel, History, a playlist, Downloads, Settings pages, Notifications, Accounts | each list adds the bottom room; `LibraryScaffold` and `SettingsScaffold` cover most | medium |
| 3 | Channel top bar with its tab strip, as one surface like Home's chips | page has its own bar; list must run under it | medium |
| 4 | History, playlist and Downloads top bar with day headers; Search field; Settings large title | collapsing bar height and sticky headers need care | medium to large |
| 5 | Desktop top bar | the window layout must put the page under it | medium |

- Not recommended: Shorts and player controls (over video; whether Android's video surface can be blurred is assumed not), side bar, rail and desktop tab strip (nothing scrolls behind), the incognito bar (meant to stand out).
- Sheets, menus and dialogs open in their own layer; blur there needs a trial first.
- Blur cost on the phone was not measured for any new place.

## 6. Manual test checklist
1. Customize > Icons: try each theme and each Phosphor weight on phone and desktop; no missing icon; player controls stay clear on a bright video.
2. Customize > Navigation bar: switch Home off. The tab goes at once; Back never reaches Home.
3. Close and reopen: Vela starts on Subscriptions. Share a YouTube link into the app, then press Back: Subscriptions.
4. Desktop with Home off: Ctrl+1 to Ctrl+4 follow the bar; a new tab and the logo open Subscriptions.
5. With Home off, hit the Shorts daily limit and press "Leave Shorts": Subscriptions.
6. Sync two devices: the switch and the icon theme arrive and apply without a restart.
7. Switch Home on again: the tab, shelves and your feeds are back.
