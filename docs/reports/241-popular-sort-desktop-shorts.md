# 241 · "Most popular" playlist sort; Shorts on a computer

## 1. Summary
- **Playlists:** your own playlists get a "Most popular" sort.
  - Playlist rows now keep the video's view count (database 15 to 16). It is stored when a video is added and refreshed at every read of a synced
    or saved playlist from YouTube.
  - Videos without a known count go last.
- **Shorts start sooner:** a Short's stream lookup takes about 1.3 s (measured). The next two Shorts and the previous one are now looked up while
  the current one plays, so a swipe skips that wait.
- **Shorts keys:** Space or K play and pause, M mutes, Up/Down and Page Up/Down change Short, Left/Right seek 5 s, J/L seek 10 s.
- **Wheel and touchpad:** one gesture moves one Short.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Stream lookup time for a Short (NewPipe, 6 Shorts of one channel, each twice) | 1,068 to 1,478 ms, about 1.3 s; a second lookup is no faster (nothing cached) | run (scratch live test, deleted; 2026-12-05) |
| Where playlist rows get counts: YouTube's playlist page parser reads `viewCountText` | read | by reading `PlaylistPageParser.kt` |
| "Most popular": most viewed first, ties in playlist order, unknown counts last | passes | run (`PlaylistSortTest`, 9 of 9) |
| Counts stored on add, refreshed from YouTube (a missing count keeps the stored one), refreshed when a saved copy is read again unchanged | passes | run (`LibraryRepositoriesTest`) |
| A version 15 database migrates: old rows have no count and sort last | passes | run (`JvmDatabaseFactoryTest`) |
| Backup, playlist service tests | pass | run |
| The next two Shorts are prefetched; the one swiped to is not looked up again | passes | run (`ShortsDesktopUiTest`) |
| Shorts keys: Down, Page Down, Up, Space, K, M, Right (+5 s), J (−10 s) | passes; fails without the page keys | run (same) |
| A burst of 12 small scroll events moves one Short; a little scrolling alone does not; the next gesture after a pause moves one more, in either direction | passes | run (same) |
| That the old pager was over-sensitive | **not reproduced**: the same burst moved one Short in the test on the old code too | run |
| All suites: shared jvm 981, shared Android host 683, desktop 349, innertube 199, androidApp 47 (Android main compiles) | all pass | run |
| Android | not run | compile-only |

## 3. Files created/changed
- **Playlists:**
  - `Playlist.sq` (`PlaylistItem.viewCount`, `setItemViewCount`), `15.sqm` (new).
  - `data/LibraryRepositories.kt` (`PlaylistVideo.viewCount`, `refreshViews`), `data/PlaylistSort.kt` (`POPULAR`).
  - `auth/PlaylistService.kt` (refresh on sync).
- **Shorts:**
  - `player/PlaybackSession.kt` (`prefetch`, used by `resolveAndLoad`).
  - `ui/screens/ShortsScreen.kt` (prefetch, keys, `oneShortPerScroll`).
  - `ui/nav/Navigator.kt` (`pageKeys`), `ui/AppShell.kt` (calls it first).
- **Tests:** `PlaylistSortTest`, `LibraryRepositoriesTest`, `JvmDatabaseFactoryTest`, `desktopApp/.../ShortsDesktopUiTest.kt` (new).

## 4. Decisions the spec didn't dictate
- **Counts age.** A local playlist's counts are those of the moment each video was added; nothing fetches counts just to sort. Synced and saved
  playlists refresh them at each sync.
- **Prefetch:** at most 4 lookups are kept, for 10 minutes each (stream addresses last hours). A failed one is dropped and the start looks up again.
  Only the Shorts pager prefetches; a normal video does not.
- **Keys:** they follow YouTube's Shorts keys. They are taken before a focused button (as on the video page) and are left alone while a menu,
  comments or the description is open. Keys with Ctrl, Alt or Shift go to the shell as before.
- **Scroll:** about one wheel notch moves one Short. Further scrolling is ignored until it has stopped for 220 ms, which absorbs a touchpad's
  momentum. Touch drags on a phone are not scroll events and are unchanged.

## 5. Known issues / unverified assumptions
- **Only the lookup is skipped.** The player still opens the stream when the Short becomes current. Prefetching the first seconds of video
  (a second player) is not done, so a short spinner can remain. How long it lasts depends on the network; not measured.
- **Opening Shorts:** the first Short of the page is not looked up ahead. Prefetch helps from the second one on.
- **Scroll thresholds** (0.9 notch, 220 ms) were chosen for a typical wheel and touchpad, not measured on your touchpad.
- **Backups and restores** do not carry view counts: a restored playlist has none until videos are added again or the playlist syncs.
- Android is compile-only. The keys and the wheel handling are desktop matters; the prefetch also runs on Android.

## 6. Manual test checklist
1. Open one of your playlists > Sort > Most popular: the most viewed videos come first. Videos added before this version go last until the
   playlist syncs with YouTube.
2. Shorts on the PC: swipe on the touchpad once, a normal swipe; it moves exactly one Short. Spin the mouse wheel one notch: one Short.
3. After the first Short, swipe to the next ones: each should start faster than before, without the ~1 s spinner before the picture.
4. Keys on Shorts: Space pauses and plays, M mutes, Down/Up change Short, Right/Left seek 5 s, J/L 10 s. Open the comments: the arrows no
   longer change Short.
5. Android: Shorts still swipe normally and start faster after the first.
