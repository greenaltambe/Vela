# 251 Watched bars missing for older videos

## 1. Summary
Red watched bars were missing on videos that sync (WebDAV) had delivered, e.g. on a channel page. Sync was working: the Flatpak desktop synced the same morning and its 500 synced history videos matched its 500 local ones. The bar lookup `HistoryLibrary.progress()` read only the 500 newest history rows, not the latest row per video. 1209 rows covered just 144 of 500 videos, so 356 watched videos got no bar. It now reads the latest row of every video.

## 2. Verification
| check | result | verified-by-running vs compile-only |
|---|---|---|
| Flatpak DB: synced hist records vs local distinct videos | 500 = 500, 0 missing either way | verified-by-running (read-only copy of the DB) |
| Distinct videos within the newest 500 rows | 144 of 500 | verified-by-running (sqlite) |
| `:shared:compileKotlinJvm` | passes | verified-by-running |
| Offline tests (`allTests`) | not run | not run |
| Bars on a real channel page after the fix | not checked | not verified |

## 3. Files created/changed
- `shared/src/commonMain/kotlin/com/greenaltambe/vela/data/LibraryRepositories.kt`: `HistoryLibrary.progress()` uses `latestPerVideo`. The `limit` parameter is removed; no caller passed one.
- `docs/reports/251-watched-bar-limit.md`

## 4. Decisions the spec didn't dictate
- No cap on the number of videos in the map. It is one small row per watched video; the sync domain already holds up to 10 000.
- A video whose latest row has no duration gets no bar. Before, an older row could fill the gap; the old fallback was only reachable by accident.

## 5. Known issues / unverified assumptions
- The phone shows the same cause when it has more than 500 rows. It has fewer rows per video, so it was less affected. Not checked on the phone.
- `rememberCardExtras` re-reads progress only when the list size or a player write changes. A sync that lands while a list is open does not refresh the bars until you navigate away and back. Not changed here.

## 6. Manual test checklist for the user
1. Install a build with this change on desktop (Flatpak or `./gradlew :desktopApp:run`).
2. Open the More Sidemen channel, Videos tab. Videos you watched on the phone show a red bar.
3. Open History: bars there still match.
4. Play a video for a few seconds, go back to the channel page. Its bar updates.
