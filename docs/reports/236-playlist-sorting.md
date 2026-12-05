# 236 · Sorting for your own playlists (T62)

## 1. Summary
A library playlist (your own, Watch later, Liked videos, saved copies) has a sort chip above its videos with these options: playlist order, recently added, oldest added,
title A to Z, channel, shortest, longest, and not watched first. Each playlist remembers its own choice on this device. Play all, Shuffle, Download all and
Select all follow the order shown. The Library's "Playlists" heading has a sort chip with oldest first, newest first, A to Z, most videos and last video added.
That choice is one setting, also found under Settings > Playlists & YouTube. Watch later and Liked videos stay first. Only the order on screen changes:
stored positions, the sync with YouTube and the sync between devices are untouched.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Every video sort; stable ties; unknown lengths last both ways; titles and channels ignore case; "not watched first" uses 90 % as finished | 8 of 8 pass | run (`PlaylistSortTest`) |
| Every Library order; Watch later and Liked always first; an empty playlist counts from its creation for "last video added" | passes | run (same) |
| A sort is stored per playlist; `updatedAt` unchanged; no `PlaylistOp` queued; stored order unchanged; `addedAt` read; an unknown stored value reads as playlist order | passes | run (`LibraryRepositoriesTest`) |
| A version 14 database migrates (new `sortOrder` column, null) and can be sorted | passes | run (`JvmDatabaseFactoryTest`) |
| Backup carries the sort; restore applies it only to playlists it creates; a backup without `sort` restores in playlist order | passes | run (`BackupTest`) |
| The setting is on the Playlists & YouTube page | passes | run (`SettingsPagesTest`) |
| Desktop: sort by title reorders rows; Move items replaced by "show playlist order"; kept on reopening; Play all queues the shown order; stored order unchanged | passes | run (`PlaylistSortUiTest`) |
| Desktop: the Library's A to Z reorders the cards with Watch later first, and writes the setting | passes | run (same) |
| Full suites | `allTests` 950 JVM + 654 Android host, `:desktopApp:test` 328, `:player-mpv:test` 76, `:androidApp:testDebugUnitTest` 47: all pass | run |
| Android | not run | compile-only |

## 3. Files created/changed
- Data: `data/PlaylistSort.kt` (new: `PlaylistVideoSort`, `PlaylistListSort`, `sortVideos`, `sortPlaylists`), `data/LibraryRepositories.kt` (`PlaylistSummary.sort/createdAt/lastAddedAt`, `PlaylistVideo.addedAt`, `setSort`), `Playlist.sq` (`sortOrder`, `lastAddedAt`, `setSortOrder`), `14.sqm` (migration 14 to 15).
- Setting: `core/settings/Settings.kt` (`libraryPlaylistOrder`, key `library.playlistOrder`).
- UI: `ui/screens/PlaylistUi.kt` (`SortChip`), `ui/screens/PlaylistScreen.kt`, `ui/screens/LibraryScreens.kt`; the unused `PlaylistSort` enum removed from `ChannelScreen.kt`.
- Backup: `backup/Backup.kt` (`BackupPlaylist.sort`).
- Tests: `PlaylistSortTest.kt` (new), `LibraryRepositoriesTest.kt`, `JvmDatabaseFactoryTest.kt`, `BackupTest.kt`, `SettingsPagesTest.kt`, `desktopApp/.../PlaylistSortUiTest.kt` (new).
- Docs: `CHANGELOG.md`, `docs/TODO.md` (T62).

## 4. Decisions the spec didn't dictate
- **Only your own playlists are sortable**, as the owner asked. YouTube playlists opened from a channel, search or a link are not, since YouTube offers its own sorts there.
- **The sort is a view.** Positions never change, so the sync with YouTube and "Move up/down" keep their meaning. While a playlist is sorted, a row's menu offers "show playlist order" instead of the Move items.
- **The plan's "Recently changed" became "Last video added".** Removing a video does not update the playlist's changed time, so that sort would mislead. The newest `addedAt` of its videos is exact, and YouTube offers the same sort for channel playlists.
- YouTube's "Most popular" and "Date published" are left out: a playlist row stores neither views nor upload date.
- The sort is kept per playlist in the database (`Playlist.sortOrder`, null = playlist order). It goes into backups but not into the sync between devices, which also leaves item order alone.
- A restore sets the sort only on playlists it creates. One that already exists keeps the choice made on this device.
- The chip appears only when a playlist has 2 or more videos, and in the Library only when there are more than 2 playlists (Watch later and Liked never move).

## 5. Known issues / unverified assumptions
- "Not watched first" reads the history when the sort or the playlist changes. It does not re-sort while a video is being watched.
- A restore adds every video of a playlist at the moment of the restore (backups keep no date added), so after a restore "Recently added" and "Oldest added" show those videos in playlist order.
- Android: compile-only.

## 6. Manual test checklist
1. Open one of your playlists, choose Sort > Title A to Z: the videos reorder. Leave, come back, and restart the app: still A to Z.
2. Play all: the videos play in the shown order.
3. With a playlist synced to YouTube, sort it in Vela, then open it on youtube.com: its order there is unchanged.
4. In a sorted playlist, open a row's ⋮ menu: "Move up/down" are gone and "show playlist order" brings them back.
5. Library > Playlists > the sort chip > A to Z: Watch later and Liked videos stay first, the rest are alphabetical. Settings > Playlists & YouTube shows the same choice.
6. Android: 1 to 5.
