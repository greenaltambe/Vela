# UI audit for the revamp

State of the UI on 18 December 2026, at commit `20e6550` (version 0.8.7). Nothing in the code was changed for it. Notes in bold say what was fixed on `ui-revamp` since then, last brought up to date on 22 December 2026.

**How it was made.** By reading the code, by text scans over `shared/src/commonMain/.../ui`, and by looking at screenshots of the app (dark desktop, light phone, Classic colours on both). Nothing was run on a phone for this audit. Counts come from pattern matching, so read them as sizes, not exact totals. File paths are relative to `shared/src/commonMain/kotlin/com/greenaltambe/vela/` unless they say otherwise. Findings marked *(code only)* have not been reproduced on a device.

The plan for the shared components is in a separate document: [Vela component layer](https://claude.ai/artifact/KijpZ8KGHLRrDmLyiG63QK).

## Summary

- The foundation is good. There is one theme, one settings registry, one navigator, and no hardcoded colours in product screens.
- What is missing is the layer between the theme and the screens. Screens call Material components directly, so dialogs, buttons, rows and menus are styled again in each file.
- Three bugs should be fixed first. Two come from the app having no proper way to ask "is this desktop?" (H1), and the third leaves the phone's status bar unreadable on some pages and themes (H4).
- Vela has no typography of its own. It uses Material's default text styles and adjusts the weight by hand in each file.
- All text is hardcoded English. Translation is out of scope for now.
- The most visible inconsistencies are page titles of two sizes, grouped rows that lose their rounded corners, and the same video shown at different sizes and layouts on one page.

---

## 1. UI toolkit and Material version

Compose only. No Fragments, no Material 2, no Navigation library.

| Part | Version |
|---|---|
| Compose Multiplatform | 1.12.2 |
| Material 3 (`org.jetbrains.compose.material3`) | **1.12.0-alpha03** |
| Kotlin / Android Gradle plugin | 2.4.20 / 9.5.1 |
| Android SDK min / target / compile | 24 / 37 / 37 |
| Media3 (Android player) | 1.11.1 |
| Coil (images) / Haze (blur) | 3.2.0 / 2.1.0 |

The Material version is an alpha because the app uses the Expressive APIs (`MaterialExpressiveTheme`, expressive motion, `ShortNavigationBar`, `WideNavigationRail`, flexible top bars, segmented list items). These may change between versions.

XML is used only where Android needs it:

- `media_player_view.xml`, the Media3 video surface, shown inside Compose through `AndroidView`
- the `Theme.Vela` window themes (light, night, v31, night-v31) and two window colours
- launcher and notification icons
- `strings.xml`, with 2 strings

---

## 2. Screens, Activities, Fragments and routes

**Activities**

| Activity | Purpose |
|---|---|
| `MainActivity` | The whole app. The alias `.IncognitoShare` receives shared links. |
| `auth/WebLoginActivity` | Sign-in, in a WebView |
| `auth/CaptchaActivity` | YouTube's check page, in a WebView |
| `SelfTestActivity` | Debug builds only |

**Fragments:** none. **Services with a notification UI:** `VelaPlaybackService`, `VelaDownloadService`.

**Routes.** `Route` is a sealed interface in `ui/nav/Navigator.kt`. `Destination()` in `ui/AppShell.kt` maps each one to a screen.

| Feature | Route | Screen |
|---|---|---|
| Home | `Home` | `HomeScreen` (also `CalmHome`, local feeds) |
| | `HomeShelf` | `HomeShelfScreen` |
| | `Notifications` | `NotificationsScreen` |
| Discover | `Explore` | `ExploreScreen` |
| | `Search` | `SearchScreen` |
| Shorts | `Shorts`, `ShortsPlayer` | `ShortsScreen` |
| Watching | `Video` | `VideoScreen`, drawn by `PlayerSheet` above every page |
| Channels | `Channel` | `ChannelScreen` |
| | `ChannelLink` | `ChannelLinkScreen` (resolves a link, then replaces itself) |
| | `ChannelPlaylist` | `ChannelPlaylistScreen` |
| Subscriptions | `Subscriptions` | `SubscriptionsScreen` |
| | `ManageSubscriptions` | `AllChannelsScreen` |
| Library | `Library` | `LibraryScreen` |
| | `Playlist` | `PlaylistScreen` |
| | `History` | `HistoryScreen` |
| | `Downloads`, `DownloadRules` | `DownloadsScreen`, `DownloadRulesScreen` |
| Settings | `Settings`, `SettingsPage` | `SettingsPaneHost` |
| | `Customize`, `CustomizePage` | `CustomizeScreens` |
| | `Accounts`, `AccountActivity` | `AccountsScreen`, account activity log |
| | `Backup`, `Sync` | `BackupScreen`, `SyncScreen` |
| | `Health`, `Diagnostics` | `HealthScreen`, `DiagnosticsScreen` |
| | `Blocklist`, `WatchStats` | `BlocklistScreen`, `WatchStatsScreen` |

**Shown over a page, without a route**

| Feature | Surfaces |
|---|---|
| Video | description, comments, chapters and live chat panels; menus for captions, audio, quality, speed, boost and sleep; cast sheet; floating mini player |
| Video actions | video menu, save sheet (one or many), share sheet, download dialog, Shorts menus |
| Feeds and groups | local feed sheet, three YouTube feed sheets, group editor, group picker |
| Playlists | new playlist, sync settings, save, remove and overflow dialogs |
| App | profile menu, About, account onboarding, digital wellbeing, update, incognito, start-up splash |
| Banners | account, health, captcha |

The largest files are `ChannelScreen.kt` (1,289 lines), `VideoScreen.kt` (1,119), `PlayerView.kt` (773) and `AppShell.kt` (725).

---

## 3. Theme

The settings produce one `Appearance` value, and `AppTheme` applies it. All of it is in `ui/theme`.

| Part | Today |
|---|---|
| **Colours** | 8 hand-written palettes, each light and dark: Vela Red (default), Classic, Sakura, Ocean, Forest, Twilight, Sunset, Gold. Text contrast is tested at 4.5:1. |
| **Extra colours** | `ExtraColors`: text and scrim over video, SponsorBlock markers, incognito |
| **Dark mode** | System, Light or Dark, plus a pure black (AMOLED) option |
| **Dynamic colour** | **None today.** Material You will be added as a palette (M10). |
| **Typography** | No typography file. One line in `Appearance.kt` (`DefaultTypography`) takes Material's defaults and raises the smallest style to 12 sp. System font; no brand font. |
| **Shapes** | Material defaults, with no rule for which size goes where (M14) |
| **Spacing** | 4 / 8 / 16 / 24 dp; page gutters 16 / 24 / 32 dp by window width |
| **Window sizes** | Compact, Medium, Expanded, split at 600 and 840 dp |
| **Other** | Motion tokens, 4 icon themes, 8 progress bar styles |

**Gaps**

- The spacing scale jumps from 8 to 16 dp. Many of the raw values in section 6 (10, 12, 20 dp) sit in gaps of the scale.
- There are no tokens for component sizes (button height, row height, icon size, avatar size) or for opacity.
- 50 places in 20 files override `fontWeight` by hand, mostly to SemiBold or Bold. Material's emphasised text styles, made for this, are not used (M8).
- The Android window colours in XML match Vela Red only. With another palette, AMOLED, or a theme that differs from the system's, a different colour can flash at start. *(code only)*
- The phone's status bar icons follow the system's dark mode, not Vela's theme (H4).
- Motion has a reduced mode in code, but nothing turns it on (M16).
- `ThemeSourceScanTest` protects colours and font sizes, but it does not check `dp` values or opacity, and it misses corner radii written as named arguments (`topStart = 24.dp`).

---

## 4. User settings

**Definition.** Each option is one typed `Setting<T>` in `core/settings/Settings.kt`, or `LookSettings.kt` for appearance. It holds the key, default, label, search keywords, allowed values and scope. All are listed in `Settings.all`.

**Storage.** A `Setting` table in **SQLite, through SQLDelight, with a memory cache. Neither SharedPreferences nor DataStore is used.** The one SharedPreferences file, `vela_secrets`, holds encrypted credentials and no settings.

**Resolution.** Global, then per channel, then per video. An unreadable value falls back to the default. Screens follow changes through `settings.revision`.

**In the UI.** `SettingsPages.kt` places the settings on 20 pages in 6 groups: Make it yours, Watching, Your feed, Account & safety, Offline, Maintenance. `SettingItem` and `SettingsScaffold` draw them from the registry, with search, undo and reset. A test fails if a setting has no page. On wide windows, settings open in two panes.

This is the strongest part of the UI and the revamp should build on it. Component options such as card style or density should be new entries here.

One problem: the Interface size setting is meant for desktop but is also shown on Android (finding H1).

---

## 5. Reusable components and one-off UI

**Shared components that work well**

| Component | Uses |
|---|---|
| `PlayerMenuRow` / `PlayerMenuSheet` | 34 / 17 |
| `Avatar` | 28 |
| `SecondaryButton` / `PrimaryButton` | 23 / 21 |
| `EmptyState` | 21 |
| `ExpressiveChip` / `ActionChip` | 17 / 14 |
| `SettingsScaffold` | 16 |
| `VelaSheet` (the only caller of Material's bottom sheet) | 14 |
| `SwitchRow` | 11 |
| `VideoCard`, `MediaRow`, `SectionHeader`, `VelaSearchField`, `ErrorRow` | 4 to 9 each |

**Material used directly in feature code**

| Component | Direct uses | Shared version today |
|---|---|---|
| Text button | 108, in 30 files | `LinkButton`, used twice |
| Icon button | 60 | none |
| Clickable area built by hand | 51 | none |
| Alert dialog | 34, in 20 files | **none** |
| List row | 34 | several, see section 6 |
| Dropdown menu | 18, with 33 items | **none** |
| Switch, checkbox, radio button | 27 | `SwitchRow` |
| Filled, tonal and outlined buttons | 24 | `PrimaryButton`, `SecondaryButton` |
| Text field | 21 | `VelaSearchField`, for search only |
| Surface used as a card | 20 | none |
| Progress indicator | 16 | `LoadingSpinner` |
| Divider | 10 | none |

A change to dialogs, menus, text buttons or icon buttons therefore has to be made in every file that uses them.

**Loading, empty and error states.** Empty states are mostly consistent. Errors are not:

| State | Where |
|---|---|
| `ErrorRow` with retry | Channel, Comments, Search, Subscriptions, and lists that use `Lists.kt` (Explore) |
| Its own error UI | Shorts (uses `EmptyState`), `ChannelLinkScreen`, `PlaylistScreen`, `SyncScreen` |
| Error text without a retry | Library (plain red text), History (account read) |

Loading is uneven too. Home, Channel, Search, History, Comments, Video and `Lists.kt` show placeholders, while Shorts and `ChannelLinkScreen` show a spinner. `PlaylistScreen` shows "Reading the playlist…" in its empty state.

**Deleting things.** Downloads, subscription groups and history entries can be undone, and removing an account or a feed asks first. Deleting a backup and clearing the account activity log now ask first, and a deleted download rule can be undone (M17, fixed on `ui-revamp`).

---

## 6. Hardcoded values and duplicates

| What | Count outside `theme/` | Where most |
|---|---|---|
| Colours | 0 in product UI | only `debug/FrameStats.kt` |
| `sp` values | 0 in product UI | only `debug/FrameStats.kt` |
| `dp` values | 558 in 64 files | Scrubber 65, ChannelScreen 40, LightningProgress 26, PlayerView 24 |
| of which padding and spacing | 96 calls in 33 files | ChannelScreen 15 |
| `Spacing` tokens, for comparison | 751 in 67 files | |
| Fixed corner radii | 4 | ChannelScreen 2, VelaSheet, WatchStatsScreen |
| Opacity, `copy(alpha = 0.x)` | 83 in 28 files | PlayerView 13, ShortsScreen 10 |
| Fixed `height(n.dp)` | 32 in 14 files | many are loading placeholders |
| `Text("…")` | 362 in 53 files | SyncScreen 28, AccountSafetyUi 25 |
| All user-facing strings | up to about 1,400 in 76 files | rough upper limit |
| `stringResource` | **0** | |

Not every `dp` value is wrong. Drawing code such as the seek bar needs its own numbers. The ones to move to tokens are padding, spacing, icon sizes and row heights.

**Touch targets.** Five icon buttons are set smaller than 48 dp: the notification menu (32 dp), two in the floating player (36 dp), the search field's clear button and the settings reset button (40 dp). Compose extends the touch area beyond the drawn size where there is room, and `LayoutInvariantsTest` checks that area on the pages it covers, so these are places to check rather than known failures.

**Accessibility labels.** 84 icons in 37 files have no description. Many are decorative and correct, but they were not checked one by one. A scan found no unlabelled icon inside an icon button.

**Screen readers.** Of 67 clickable areas built by hand, only about 7 say what kind of control they are. Only one text in the app is marked as a heading, so page and section titles cannot be jumped between. Nothing announces changes such as an error appearing (M15).

**Duplicated widgets**

| Widget | Versions |
|---|---|
| List rows | two composables named `ChannelRow` (`components/Components.kt`, `screens/ChannelRow.kt`), `ListRow`, `AccountRow`, `HealthRow`, `NotificationRow`, `HistoryRow`, `DownloadRow`, `LinkRow` |
| Menu rows | `PlayerMenuRow`, `MenuLine`, `VideoMenuSheetItem`, `MenuTile`, raw `DropdownMenuItem` |
| Chips | `ExpressiveChip`, `ActionChip`, `ChoiceChip` in the player, raw Material chips |
| Text entry dialogs | `NameDialog`, `SettingTextDialog`, `TextDialog` |
| Cards | seven private cards in `SyncScreen.kt` alone |
| Comments panel | two `CommentsPanel` overloads |
| Settings route check | two functions, now one: `isSettingsPane()` in `SettingsHost.kt` |

**Leftovers (removed on `ui-revamp`):** `CommentItem` and `ChapterRow` in `Components.kt` are imported but never called. `compose-multiplatform.xml` is a template image nothing refers to. A debug `println("SCROLLDBG…")` is still in `HScrollRow.kt` (tracked as T73 in the guide).

---

## 7. Navigation

There is **one flat back stack and no nested graphs, no drawer and no Navigation library**. `Navigator` holds a list of `Route` values, and `topLevel()` decides which tab a page belongs to.

**Rebuilt on `ui-revamp`.** Two shared components now draw all of it:

| Window | Navigation |
|---|---|
| Phone, upright | `VelaBottomBar`, floating (the default) or full width, with the mini player's card above it |
| Phone, sideways (under 500 dp high) | `VelaSideBar`, always folded |
| Tablet or wide window | `VelaSideBar`, 232 dp open or 76 dp folded |
| Desktop | The same side bar with lower rows, a top bar and window tabs |

- **Tabs:** Home, Shorts, Subscriptions, Explore, Library. With a Search button beside the floating bar, Explore is the page of that button instead. Home and Explore can be hidden, and Shorts follows its own setting.
- **Settings** is not a tab. It opens from the profile menu, and from the foot of the side bar.
- **The video page** is not a normal destination. `PlayerSheet` sits above all pages and shrinks into a docked or floating mini player.
- **All page changes** use one transition, `VelaMotion.pageTransition`.

The page stack outlives the activity, and is saved for when Android ends the app (`KeptPages` and `PagesSnapshot`, M13).

---

## Inconsistencies by severity

**High** breaks something or blocks the revamp. **Medium** is visible to users or will keep causing drift. **Low** is cleanup. The numbers are fixed labels, not a ranking within each group.

### High

**H1. Android is sometimes treated as desktop.** **Fixed on `ui-revamp`.** *(code only)*
`VelaSheet.kt:123` and `App.kt:19` take "`LocalWindowControls` is set" to mean desktop. `MainActivity.kt:278` sets it on Android too. As a result, a phone held sideways gets the desktop's anchored card instead of the side panel, and the desktop-only Interface size setting also scales phones. Other code uses `LocalVolumeSlider` as the desktop check. The comment in `PlatformUi.kt` says `LocalWindowControls` stays null on Android, which is wrong.
*Fix:* the agreed `VelaPlatform` value, used everywhere.

**H2. No component layer for the most used controls.** **Fixed on `ui-revamp`:** the shared components in `ui/designsystem`, kept in use by `SharedWidgetScanTest`.
Dialogs, dropdown menus, text buttons and icon buttons have no shared version that is really used (section 5). Any restyle has to touch dozens of files, and desktop density cannot be set in one place.
*Fix:* the component plan.

**H4. Status bar icons can be unreadable on Android.** **Fixed on `ui-revamp`.**
`MainActivity.kt:241` calls `enableEdgeToEdge()` with its defaults, which pick light or dark icons from the system's dark mode. Nothing adjusts them to the page. The Shorts screenshot shows it: on the light theme, the clock and signal icons are black on a black page. The same should happen on every page when Vela is set to Light and the phone to Dark, or the reverse. *(second case: code only)*
*Fix:* set the icon colour from Vela's own theme, and to light over video and Shorts.

### Medium

**M1. Page titles come in two sizes.** **Fixed on `ui-revamp`:** one top bar height and one title size, in line with the page.
Settings, Notifications and Channels use the large top bar (`Components.kt:379`). Downloads, History and Watch later use the medium one with a subtitle (`LibraryScaffold.kt:86`). On desktop, the title sits at the far left while the content below is centred, so the two do not line up.

**M2. Single rows in a group lose their rounded corners.**
A group with several rows has rounded outer corners, but a group with one row is nearly square. This shows on Settings (the account row, Customize) and on Notifications (days with one entry). The code passes the right position and count to `segmentedShapes`, so the cause is probably how Material handles a single item.

**M3. The same video looks different on one page.** **Fixed on Home and the video page on `ui-revamp`**; other pages follow as they move over.
Shelf cards are wider and have no channel picture. Grid cards are narrower and have one. Desktop Home and Search show them directly above each other. On the phone, shelf cards are inset with round corners, and the feed card below runs edge to edge with square ones.

**M4. Row thumbnails have no common size.** **Fixed on `ui-revamp`** (T68).
On desktop, a channel playlist shows thumbnails about three times as wide as your own playlist does. This is the known bug T68: the 168 dp limit is ignored in wide windows.

**M5. Errors and loading are handled differently per screen.** **Fixed on `ui-revamp`:** one empty state, one error state and one error row.
For errors, some screens offer a retry, some show red text, and Shorts uses the empty state. For loading, some show placeholders, some a spinner, and the playlist page a line of text (section 5).

**M6. Repeated rows, menus, chips and dialogs.** **Fixed on `ui-revamp`** on every screen. See section 6.

**M7. Spacing and sizes drift.** **The gaps of the spacing scale follow the Density setting on `ui-revamp`**; sizes inside drawings and a few odd gaps are still numbers. 96 raw padding calls use values such as 1, 2, 6, 7, 10, 12 and 13 dp, next to a 4 / 8 / 16 / 24 scale. Button, row, icon and avatar sizes have no tokens, and neither has opacity.

**M8. No typography of its own.**
The theme never decides how Vela's text should look. It takes Material's defaults, so there is no defined style for a page title, section header, card title or supporting line. Each file picks a Material style and often changes its weight: 50 times in 20 files. Material 3 already has emphasised versions of every style (`titleMediumEmphasized` and so on), and none is used.
*Fix:* a `VelaTypography.kt` in `ui/theme` that sets the normal and emphasised styles once, and names for the roles the app needs. Screens then stop setting `fontWeight`. Keeping the system font or choosing a brand font is a design choice to make there.

**M9. Text at 200% is not tested.** **Tested for Home, the navigation and the video page on `ui-revamp`**; Accounts, Account activity, Backup, Download rules, Blocklist and Health were looked at in pictures. *(code only)* `LayoutInvariantsTest` checks a list of pages at 130% font size, and nothing checks 200%. 14 files use fixed heights, which can cut off larger text. The phone screenshot of Library already cuts "Downloads" to "Downlo…".

**M10. No dynamic colour.**
*Decided 18 December 2026: add Material You as one more palette.* Android provides these colours from version 12 on, and Vela supports Android 7 and later. On older phones and on desktop the option should be hidden, and a synced or restored setting should fall back to Vela Red. It also has to work with the pure black option and the fixed colours over video.

**M11. Empty space on desktop Home.** **Fixed on `ui-revamp`:** a row of videos is filled before a block starts. When the feed has one video, it sits alone in a six-column row.

**M12. Alpha version of Material.** Expressive APIs can change with each update. Wrapping them in Vela components keeps such changes in one place.

**M13. The user's place is lost when Android restarts the screen.** **Fixed on `ui-revamp`**, not yet tried on a phone. *(code only)*
The back stack is not saved. After Android ends the app in the background, or after a change of system font size, display size or language, Vela opens on Home. A video link opened from another app is not opened again either.
*Fix:* save and restore the route list.

**M14. Shapes and card styles have no rules.**
Cards mix corner sizes and background colours in 14 combinations. Thumbnails use three corner sizes: large in video rows, medium in Notifications, small for Shorts on a channel. Four corner radii are fixed numbers.
*Fix:* named shapes and surfaces for card, thumbnail, sheet and badge.

**M15. Weak screen reader support.** Hand-built buttons do not say they are buttons, titles are not marked as headings, and changes are not announced (section 6). The shared components should provide all three.

**M16. Reduced motion is never used.** **Fixed on `ui-revamp`:** a Reduce motion setting, and Android's "Remove animations" is followed. *(code only)*
Screens have calmer versions of their animations for `MotionTokens.reduced`, but no setting or system option turns it on. The old setting was removed. Android's own "remove animations" option may still stop many animations, which was not tested.
*Fix:* follow the system option on Android, and offer one setting that also covers desktop.

**M17. Some deletions cannot be undone and do not ask.** **Fixed on `ui-revamp`.** This affects backups, download rules and the account activity log (section 5).

### Low

**L1.** "See all" is a text link on shelves, but "View all" is a filled button on Subscriptions.

**L2.** Notifications groups older days as `2026-12-16`, next to "Today" and "Yesterday".

**L3.** The profile menu and Settings show an internal account id under the name.

**L4.** The phone's search channel card has two buttons side by side with different heights.

**L5.** On desktop, Back is in the top bar for a channel playlist but inside the page elsewhere. The window title says "All channels" where the page says "Channels", and "Playlist" where it says "Watch later".

**L6.** Downloads shows a storage bar with a filled segment when nothing is stored.

**L7.** **The video page's and the shell's limits are in `WindowSize.kt` on `ui-revamp`.** Layout limits are written outside the shared window sizes: 1000 dp twice in `VideoScreen.kt`, 500 dp in `AppShell.kt`, and 840 dp again in `PlaylistHeader.kt`. Settings pages are at most 1000 dp wide, and other lists 1040 dp.

**L8.** The wrong start-up window colour with palettes other than Vela Red. *(code only)*

**L9.** Five icon buttons are drawn smaller than 48 dp (section 6).

**L10.** **Fixed on `ui-revamp`.** Leftovers: unused composables, template image, debug print, duplicated settings route check.

**L11.** **Gaps of the spacing scale are caught on `ui-revamp`.** `ThemeSourceScanTest` does not catch other raw spacing, opacity, font weights, or corner radii written as named arguments (section 3).

**L12.** **`VideoScreen.kt` is split on `ui-revamp`.** Four very large files, led by `ChannelScreen.kt` with 1,289 lines. Split each one when its screen is moved to the new components.

---

### Out of scope for now

**H3. All text is hardcoded.**
*Decided 18 December 2026: there are no plans for translation, so this is not part of the revamp.* The app has no string resources. If translation becomes a goal, this returns to the list as High, because it touches 76 files.

---

## Suggested order

1. Add `VelaPlatform` and fix H1. Fix the status bar (H4).
2. Add `VelaTypography` and the missing tokens: spacing between 8 and 16 dp, component sizes, opacity, and named shapes and surfaces (M7, M8, M14). Extend `ThemeSourceScanTest` to cover raw weights, padding and opacity (L11). Add the Material You palette (M10).
3. Build the shared components on top of those, starting with buttons, dialogs, menus and list rows (H2, M6). Fix M2 in the shared row, and build in screen reader support (M15).
4. Settle one video card, one thumbnail size and one page title (M1, M3, M4).
5. Move screens over one feature at a time, checking errors, touch targets and 200% text on each (M5, M9, L9). Split the large files as they come up (L12). Raise the font size in `LayoutInvariantsTest` from 130% to 200%.

M13, M16 and M17 do not depend on the rest and can be fixed at any point.

**Decided:** Material You is added as a palette (M10). Translation is out of scope (H3).
