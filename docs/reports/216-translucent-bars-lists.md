# 216 Translucent bars show the page: steps 1 and 2 (T46)

## 1. Summary
With "Translucent bars" on, the page now runs under the bars on every list page, so the blur has something to show.
Step 1: Library, a Home shelf's "See all", a channel's playlist and Diagnostics, under both bars. Step 2: the bottom bar on Search, Channel, History, playlists, Downloads, Notifications, Settings and the other pages.
Only Shorts and the passing "looking up a channel" page still end at the bar.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test`, `:androidApp:assembleDebug`, `:androidApp:lintDebug` | pass, 2385 tests, 0 failures | running |
| Library, shelf, channel playlist, Diagnostics: solid bars as before; translucent: under both bars, first and last row scroll clear | pass | running (`FrostedPagesUiTest`, 400x800) |
| 20 views with their own header (settings pages, History, Downloads, a playlist, Search start and results, a channel): same at the bottom bar | pass | running (`FrostedPagesUiTest`) |
| Blur visible behind both bars on Library | seen | running (desktop screenshot, light) |
| Search suggestions, search Channels / Playlists / Shorts tabs, wide playlist header, selection mode, mini player open | not run | compile-only |
| Anything on an Android phone, including how smooth scrolling is | not run | compile-only |

## 3. Files created/changed
- Which pages run under the bars, shared padding: `BarInset.kt`, `Lists.kt`
- Step 1: `LibraryScreens.kt`, `DebugScreen.kt`
- Step 2: `SettingsScaffold.kt`, `LibraryScaffold.kt`, `SearchScreen.kt`, `SearchParts.kt`, `ChannelScreen.kt`
- Desktop refresh button: `RefreshBox.kt`
- Tests: `FrostedPagesUiTest.kt` (new), `NavCustomizationUiTest.kt`
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- Diagnostics is now one scrolling page instead of three lists sharing the height; the tier attempts are at the end.
- A new page has to be listed as under the bars or not, or the build fails.
- Fixed on the way: in a narrow desktop window with translucent bars, the refresh button sat under the bottom bar (found by reading).
- Top bars that belong to a page (Channel, History, Settings and so on) are unchanged: steps 3 and 4.
- T43 (icons) removed from the to-do list on the owner's report.

## 5. Known issues / unverified assumptions
- Blur cost on the phone is not measured; long lists (a channel, History) are the ones to watch.
- The Search keyboard together with the bottom bar was not run on a phone.
- Diagnostics with many module events needs more scrolling than before to reach the tier attempts.
- Sheets, menus and dialogs are unchanged.

## 6. Manual test checklist
Switch on Customize > Navigation bar > Translucent bars, on the phone.
1. Library: scroll. Content shows blurred behind both bars; the last playlist scrolls fully clear.
2. A channel's playlist, a Home shelf's "See all", Diagnostics: the same.
3. Search: recent searches, suggestions with the keyboard open, results, the Channels, Playlists and Shorts tabs. The last row is reachable.
4. A channel (each tab), History, one of your playlists, Downloads (also with videos selected): the bottom bar blurs, the last row is reachable.
5. Settings, one settings page, Customize, Accounts, Sync, Backup, Notifications: the last row sits above the bar.
6. With the mini player open, repeat 1 and 4: lists scroll clear of it, and swiping it away looks right.
7. Scroll a long channel and History: note any stutter.
8. Switch Translucent bars off: everything looks as before.
