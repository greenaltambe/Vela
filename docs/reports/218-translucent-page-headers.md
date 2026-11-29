# 218 Translucent bars: the headers pages have of their own (T48)

## 1. Summary
Step 4: with "Translucent bars" on, History, playlists, Downloads, Search and every Settings and Customize page run under their own header, which blurs them.
Collapsing titles still collapse. In History and Downloads the current heading now floats below the bar. With the switch off nothing changes.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test`, `:androidApp:assembleDebug`, `:androidApp:lintDebug` | pass, 2395 tests, 0 failures (before a whitespace-only change to `SearchScreen.kt`, compiled after) | running |
| Settings, two Customize pages, History, a playlist, Downloads, Search start and results: list under the header, first row where it was with solid bars | pass | running (`FrostedHeadersUiTest`, 400x800) |
| Settings, History, playlist: title collapses and reopens, the list ends back at its place | pass | running (`FrostedHeadersUiTest`) |
| History: no floating heading at the top, then the right day below the bar | pass | running (`FrostedHeadersUiTest`) |
| Wide window: a playlist's side column starts below the bar | pass | running (`FrostedHeadersUiTest`) |
| Look of History, Search, Settings and the wide playlist | seen | running (desktop screenshots, light) |
| Search suggestions with the keyboard, selection mode, two-pane Settings, dark theme | not run | compile-only |
| Anything on an Android phone | not run | compile-only |

## 3. Files created/changed
- New: `OwnBarPage.kt` (the shared frame and the list heading)
- Frames and pages: `SettingsScaffold.kt`, `LibraryScaffold.kt`, `SearchScreen.kt`, `HistoryScreen.kt`, `DownloadsScreen.kt`
- Support: `Components.kt` (large titles can be see-through), `BarInset.kt`, `AppShell.kt`
- Tests: `FrostedHeadersUiTest.kt` (new)
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- On Search the strip holds the field, the kind chips and the "hidden by your filters" lines.
- A heading stuck to the top would sit behind the bar, so with translucent bars headings scroll with the rows and a floating label shows the current one. It has no strip behind it.
- The same switch covers these headers; there is no new setting.
- The channel page keeps its own arrangement from step 3.

## 5. Known issues / unverified assumptions
- The floating heading covers a small part of the row under it.
- Dragging on a header itself, now that it lies over the list, was not tried.
- Blur cost on the phone is not measured.
- Sheets, menus, dialogs and the desktop top bar are unchanged.

## 6. Manual test checklist
Translucent bars on, on the phone.
1. Settings: scroll; the big title collapses, rows blur behind it, and it opens again at the top. Try a settings page and Customize.
2. History: scroll across several days; the floating day is right and changes without flicker. Search your history; select videos.
3. Downloads: the same for "Downloading", "Waiting", "Saved".
4. A playlist, also on a tablet or wide window.
5. Search: recent searches, typing with the keyboard open, results, each kind chip, with a filter on.
6. Dark theme: headers stay readable over bright thumbnails.
7. Scroll long History and results: note any stutter.
8. Translucent bars off: everything as before.
