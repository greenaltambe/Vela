# 234 · Digital wellbeing, first version (T53 to T57)

## 1. Summary
Settings has a "Digital wellbeing" page (W1). It holds three new switches: Hide related videos (W2), Hide comments (W3) and Stop after 1, 2 or 3
videos in a row (W7). It also shows autoplay, the break reminder, Shorts, the Shorts limit, Home, Explore and DeArrow, which stay on their own pages
too. It leads to a new "Watch statistics" page (W15): today, the last 7 days per day against the week before, late-night watching and the
channels watched most, all from this device's history.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Wellbeing page: owns the 3 switches, shows the 7 others, they stay on their own pages, section order, summary | passes | run (`SettingsPagesTest`, 5 of 5) |
| Every setting still on exactly one page; every page has a summary | passes | run (same) |
| Stop after N: holds the next video with the queue untouched; "Play next" starts a new count; choosing a video resets; Off never holds | 4 of 4 pass | run (`StopAfterTest`) |
| Statistics: days, today, week, the week before, late nights (23:00 to 05:00, after midnight counts for the night before), time zone, top channels | 6 of 6 pass | run (`WatchStatsTest`) |
| Video page: related and comments shown by default; with both switches on, neither shown nor requested from the extractor | passes | run (`WellbeingUiTest`, desktop, 3 of 3) |
| Wellbeing page leads to statistics, which shows today's total, 7 day bars, an unnamed channel | passes | run (same) |
| All suites after the change | see report 232 (all pass) | run |
| The question after N videos, as drawn | not run | only its logic is tested |
| Android | not run | compile-only |

## 3. Files created/changed
- Settings: `core/settings/Settings.kt` (`hideRelated`, `hideComments`, `stopAfter`, `StopAfter`), `core/settings/SettingsPages.kt` (page `wellbeing`, `alsoShows`, `linkLabel`, `shownOn`, `SettingsLink.WATCH_STATS`, section order, summary).
- Related and comments: `ui/screens/VideoScreen.kt`, `ui/screens/ShortsScreen.kt`, `ui/nav/PlaybackStart.kt` (the notification's Next uses only the queue when related is hidden).
- Stop after N: `ui/nav/Navigator.kt` (`inARow`, `advanceByItself`, `heldBack`), `ui/AppShell.kt` (queue step and the question), `ui/screens/VideoScreen.kt` (autoplay).
- Statistics: `wellbeing/WatchStats.kt`, `ui/screens/WatchStatsScreen.kt`, `data/LibraryRepositories.kt` (`since`), `WatchHistory.sq` (`selectSince`), `Route.WatchStats` in `Navigator.kt`, `AppShell.kt`, `BarInset.kt`, `SettingsHost.kt`.
- Tests: `SettingsPagesTest.kt`, `StopAfterTest.kt`, `WatchStatsTest.kt`, `desktopApp/.../WellbeingUiTest.kt`.
- Docs: `docs/WELLBEING.md`, `docs/TODO.md`, `CHANGELOG.md`.

## 4. Decisions the spec didn't dictate
- **W7 counts videos that start by themselves.** The video the viewer chose is 1, and each one the queue or autoplay starts adds 1. At the limit,
  nothing starts and a question offers "Play next" (counts as the viewer's choice, so a new count starts) or "Stop here" (also Back or a tap
  outside). Choosing any video yourself starts the count again. "After 1 video" therefore means nothing ever starts by itself.
- **Shared settings are shown, not moved:** the wellbeing page shows the existing settings and they keep their own pages, so search and backups are unchanged.
- **Hide related** also removes the related fallback of the player's Next and the notification's Next; with an empty queue, Next does nothing.
- **Statistics:** a week is the last 7 local days, today included. A viewing is dated by its last update, so it counts wholly on the day and hour it
  ended (the page says so). Late night is 23:00 to 05:00. They cover the active account, like History. Channel names come from subscriptions and
  the subscription feed already on the device; other channels show as "A channel you are not subscribed to" (no request is made for names).
- **Incognito is not in the statistics.** Counting it needs a separate time-only counter (decided in report 230 for limits); none exists yet. The page says so.
- The question uses the history icon; the page tile too (the timer is taken by SponsorBlock & extras).

## 5. Known issues / unverified assumptions
- Passive viewing: the queue step and autoplay run in the app's screens. On Android with the screen off, whether they run at all (and so whether the
  count and the question happen) is not tested; the question is a dialog, not a notification.
- Stop after N counts per tab on desktop (each tab has its own queue).
- Hide related covers the player only (W2). Home's "Because you watched" shelf is also built from related videos and stays; Home can be hidden separately.
- Decided in report 230 but not built yet: strictness levels (Remind, Delay, Lock). The question is always "Remind".
- The statistics read up to two weeks of history on every open; with a very long history this is one indexed query.

## 6. Manual test checklist
1. Settings > Digital wellbeing: the three new switches, then autoplay, break reminder, Home, Explore, DeArrow and Shorts in four blocks.
2. Turn on Hide related videos: the video page has no Related list (also in a wide window), and Next with an empty queue does nothing.
3. Turn on Hide comments: no comments card on the video page, no Comments button on Shorts.
4. Set Stop after 2 videos, Play all on a playlist of 4: after the second video ends, the question appears. "Play next" plays the third and four
   more can follow two at a time; "Stop here" leaves the queue as it was.
5. Same with autoplay on and no queue: the related video does not start after the limit.
6. Digital wellbeing > Watch statistics: today's time looks right against History; the bars show 7 days ending today; your most watched channels are listed.
7. Android: 2 to 6, and 4 with the screen off.
