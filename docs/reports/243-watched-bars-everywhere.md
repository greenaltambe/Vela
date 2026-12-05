# 243 · Watched progress on every thumbnail

## 1. Summary
The red "watched so far" bar under thumbnails was missing on several pages and went stale on others. Two causes:
- **Not passed.** Some lists drew their cards without the progress: the video page's related videos, every channel tab (Videos, Shorts
  shelves, Live, Home shelves), the "From <channel>" row in search, videos attached to channel posts, and finished downloads.
- **Read once.** `rememberCardExtras` read the history only when a list's length changed. A list kept in the back stack (search results, a
  channel) never showed the progress of a video watched since.

All lists now get the progress, and it is read again each time the player writes the history (every 15 s while playing, and on pause, stop or
change of video).

## 2. Verification
| Check | Result | How |
|---|---|---|
| Related videos (wide window) show bars for watched videos | passes; fails without the change | run (`WatchedBarsUiTest`) |
| A channel's Videos tab shows bars for watched videos | passes; fails without the change | run (same) |
| A search result watched for a while (then minimised) gets its bar without reloading the search | passes; fails without the refresh | run (same) |
| Lists that already had bars (Home, Subscriptions, Explore, search results, playlists, History) | unchanged code path; their tests pass | run |
| All suites: shared jvm 981, shared Android host 683, desktop 352, innertube 199, androidApp 47 (Android main compiles) | all pass | run |
| CI failure of 0.8.2 (`WellbeingLimitsUiTest.aLoosenedDelayIsExplainedOnTheSettingsPage`, "Focus mode" count 0): the test counted a block below the fold, which CI's taller font rows push out of view | reproduced locally at 700 px ("expected 2 but was 0"); the test now scrolls to the block first and runs at 700 px; 8 of 8 pass | run |
| Android | not run | compile-only |

## 3. Files created/changed
- `player/PlaybackSession.kt`: `historyWrites`, counting writes to the history.
- `ui/screens/Lists.kt`: `rememberCardExtras` reads the history again when `historyWrites` moves.
- `ui/screens/VideoScreen.kt` (related), `ui/screens/ChannelScreen.kt` (tabs, shelves, post attachments), `ui/screens/SearchScreen.kt`
  ("From <channel>"), `ui/screens/DownloadsScreen.kt` (finished downloads).
- Tests: `desktopApp/.../WatchedBarsUiTest.kt` (new); `WellbeingLimitsUiTest.kt` (the CI fix, test only).

## 4. Decisions the spec didn't dictate
- **Downloads:** a download in progress keeps its primary-coloured download bar; a finished one shows the red watched bar, like every other list.
- **Shorts shelves** (Home, Subscriptions, search, a channel's Shorts grid) still show no bar. YouTube shows none on Shorts thumbnails either.
- **Refresh rate:** a list re-reads the history at most once per write (15 s while playing). The bar of the video playing therefore moves in steps.

## 5. Known issues / unverified assumptions
- Changes to the history made elsewhere (Mark as watched, removing from History, a sync from another device) update a list when it is
  reloaded or when the player next writes. They do not update it at once.
- Android is compile-only. The same shared code draws the lists there.

## 6. Manual test checklist
1. Watch half of a video found by search, then minimise it: its result in the search list has a red bar.
2. Open a video: the related videos you have watched have bars.
3. Open a channel you watch: its Videos tab, its Home shelves and its Live tab show bars on watched videos.
4. Search for a channel name: the "From <channel>" row shows bars.
5. Library > Downloads: a finished download you watched part of shows a red bar; one downloading shows its own bar.
6. Android: steps 1 to 3.
