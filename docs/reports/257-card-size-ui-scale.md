# 257 Card size and Interface size settings, tall playlist cards in channel shelves

## 1. Summary
Two new Appearance settings: **Card size** (Small 240 / Medium 280 default / Large 340 / Extra large 420 dp minimum card width) and **Interface size** (90-150 %, desktop only). Every grid, carousel and channel shelf takes its width from one `CardSizing`. Playlists in channel-page shelves are now tall cards (picture over the full card width) instead of a ~100 dp thumbnail. The channel page may grow past 1280 dp on large cards. Also covers the earlier title tooltip/menu work (see 256 notes below). Defaults reproduce the old look exactly.

Earlier in this session (no separate report): the full title shows in the three-dot menu and desktop video cards show a hover tooltip with the full title (`Common.kt`, `Components.kt`, `FullTitleUiTest`).

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `:shared:compileKotlinJvm :desktopApp:compileKotlin :androidApp:compileDebugKotlin` | pass | compile |
| `CardSizingTest` (default widths unchanged, columns fall as size grows, channel cap), `LookSettingsTest`, `ThemeSourceScanTest`, Customize tests | pass | running |
| Full `:shared:jvmTest :desktopApp:test` | pass (BUILD SUCCESSFUL, 7m23s) | running |
| Playlist shelf card looks right, Interface size on screen, Android landscape grids | not checked | not run (needs eyes / device) |

## 3. Files created/changed
- New: `core/settings/CardSizing.kt` (enums `CardSize`, `UiScale`), `ui/layout/CardSizing.kt` (`CardSizing`, `LocalCardSizing`), `CardSizingTest.kt`.
- Settings: `LookSettings.kt` (`cardSize`, `uiScale`), `CustomizeScreens.kt` (rows in Layout section), `LookSettingsTest.kt` (expected key set).
- Provider: `App.kt` (density scale on desktop, `LocalCardSizing`).
- Call sites: `Lists.kt`, `CalmHome.kt`, `LibraryScreens.kt`, `SearchParts.kt`, `Carousel.kt` (both carousels), `Components.kt`, `States.kt`, `ChannelScreen.kt` (shelf cards, Shorts, page width, `CourseOrPlaylistCard` split into `PlaylistStack`/`PlaylistInfo`/`PlaylistMenuButton` with a `vertical` mode).

## 4. Decisions the spec didn't dictate
- All sizes scale by `minDp / 280`, so ratios between grid, carousel, Shorts and picture caps stay as before.
- Interface size changes `LocalDensity` only when a window controller exists (desktop); Android keeps system scaling.
- Channel page max width = max(1280, 4 shelf cards + gutters), so Medium on a 1920 px window is still 1280 dp wide at 100 %; it grows with Large/XL.
- No clamp on Interface size (plan mentioned one): at 150 % a 1000 px window drops to the medium layout, which still has the rail.
- Playlist picture cap `PlaylistPictureMax` (340 dp) in full-width lists is unchanged.

## 5. Known issues / unverified assumptions
- The channel Videos/Live tabs remain a single column of rows (not a grid); not in scope.
- Dialogs and sheets with fixed dp widths (360/420/520) scale with Interface size but not Card size.
- Window dp size changes with Interface size, which can flip the window class; not exercised in a test.

## 6. Manual test checklist
1. Desktop: Customize > Layout > Card size: try Small, Large, Extra large; Home grid columns change, carousels and channel shelves follow.
2. Open a channel with playlist shelves (e.g. Muse Asia, Home tab): playlist pictures are full card width, with title, "Playlist" and count under them; the three-dot menu still opens.
3. Same channel at Extra large on a maximised window: content uses more of the width.
4. Customize > Layout > Interface size 115 / 130 %: text, buttons and cards grow together; set back to 100 %.
5. Phone, landscape: Card size changes the grid; portrait stays one column; Interface size is ignored.
6. Settings search finds "card size" and "interface size".
