# 238 · Digital wellbeing, second set (W4, W6, W14, W12), and list row alignment

## 1. Summary
Settings > Digital wellbeing gains Calm Home (W4), Focus mode as a switch or a daily schedule (W6), Bedtime (W14) and, for the break reminder, the
Shorts limit and bedtime, the strictness levels Remind, Delay and Lock (W12). One `WellbeingGuard` per app now counts time where video plays: every
tab, an incognito tab and Android's playback service, so background listening and incognito count. Loosening a Delay or Lock applies the next day.
Separately (owner's screenshots): rows with the thumbnail on the left now start the title at the thumbnail's top edge, as on YouTube.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Hours that run past midnight, empty windows, the end of tonight's window, local time by offset | passes | run (`WellbeingGuardTest`) |
| Remind asks and pauses nothing; carrying on snoozes 15 min | passes | run (same) |
| Delay pauses, refuses "carry on" during the wait, pauses again if played, waits 1 then 2 minutes | passes | run (same) |
| Lock: no carrying on, "OK" hides the question, playing brings it back and pauses, ends after 5 min (break) / at midnight (Shorts) / at the window's end (bedtime) | passes | run (same) |
| The Shorts limit pauses only Shorts; a normal video goes on | passes | run (same) |
| Two players and two tick loops count 10 minutes as 10, not 20; a removed player stops counting | passes | run (same) |
| Incognito time is kept as day and milliseconds only, and added to the statistics' day totals (not to channels) | passes | run (`WellbeingGuardTest`, `WatchStatsTest`) |
| Loosening a Delay is kept until midnight, tightening applies at once, a new day uses the settings; Remind is never kept | passes | run (same) |
| Bedtime: asks once, again 30 min after "keep watching", not after "stop" unless something plays; nothing starts by itself; Focus mode and the sleep timer come with it; a bedtime Lock's hours cannot be changed tonight | passes | run (same) |
| A hold survives a restart; the guard's rows are under `session.` (not backed up, not synced) | passes | run (same) |
| Wellbeing page: owns 18 settings, blocks in order, each strictness under its limit, summary | passes | run (`SettingsPagesTest`) |
| Calm Home replaces Home; Focus mode calms Home and hides related (none fetched) | passes | run (`WellbeingLimitsUiTest`, desktop) |
| The question at Remind (more at once), Delay (countdown, disabled), Lock (no way on, OK keeps the lock) | passes | run (same) |
| The note about a loosened limit on the settings page | passes | run (same) |
| Row alignment: title top equals thumbnail top in `VideoCard` and `MediaRow`, at 420 and 1400 px | passes; with the old code it fails (title 107 dp lower at 1400 px) | run (`RowAlignmentUiTest`) |
| All suites: shared jvm 967, shared Android host 671, desktop 337, mpv 76, androidApp 47 (Android main compiles) | all pass | run |
| Android: background counting, the pause with the screen off, the notification | not run | compile-only |

## 3. Files created/changed
- Guard: `shared/.../wellbeing/WellbeingGuard.kt` (new: `WellbeingGuard`, `Hold`, `PlayState`, `LocalClock`, commitments, `DayTotals`).
- Settings: `core/settings/Settings.kt` (`Strictness`, `FocusMode`, `DayHour`, `BedtimeTimer`, 15 settings), `core/settings/SettingsPages.kt` (blocks Focus mode and Bedtime, order within blocks, summary).
- Wiring: `AppServices.kt` (`wellbeing`, shared with incognito tabs; Android passes its own), `ui/AppShell.kt` (registers the tab's player, ticks, shows the question; replaces the old break and Shorts loop and dialogs), `ui/WellbeingDialog.kt` (new), `ui/screens/CalmHome.kt` (new), `ui/screens/HomeScreen.kt`, `ui/screens/VideoScreen.kt`, `ui/screens/ShortsScreen.kt`, `ui/nav/PlaybackStart.kt`, `ui/screens/SettingsHost.kt` (note), `wellbeing/WatchStats.kt` and `ui/screens/WatchStatsScreen.kt` (incognito time).
- Android: `playback/PlaybackRuntime.kt` (guard, its tick loop, `appVisible`), `playback/WellbeingNotifier.kt` (new), `MainActivity.kt`.
- Rows: `ui/components/Components.kt`, `ui/components/MediaRow.kt`.
- Tests: `shared/src/commonTest/.../wellbeing/WellbeingGuardTest.kt` (new, 16), `WatchStatsTest.kt` (+1), `SettingsPagesTest.kt`, `desktopApp/.../WellbeingLimitsUiTest.kt` (new, 6), `desktopApp/.../RowAlignmentUiTest.kt` (new, 2).
- Docs: `docs/WELLBEING.md`, `docs/TODO.md` (T52, T64, T65), `CHANGELOG.md`.

## 4. Decisions the spec didn't dictate
- **What each level does.** Remind: the question, playback goes on (the Shorts limit still pauses the Short, as before). Delay: everything playing
  pauses; "carry on" is offered after 1 minute the first time that day, then 2, 4, 8, at most 16. Lock: the break lasts 5 minutes, the Shorts limit
  until midnight, bedtime until the window ends. "OK" closes the question; playing anything brings it back and pauses again.
- **Carrying on:** the break snoozes 15 minutes, Shorts get 5 more minutes, bedtime asks again in 30 minutes. Back or a tap outside always means the
  gentle answer (rest, leave Shorts, stop for tonight).
- **The commitment rule.** Only a Delay or Lock is kept. Each part of a limit is kept at its stricter value (shorter time, higher level) until the next
  local midnight; bedtime keeps tonight's hours until the window ends, taking only a stricter level or more extras from the new settings. Kept on
  this device under `session.` (not in backups or sync). The page says when something is kept and until when.
- **Bedtime** asks once per night, only when something plays. "Save for tomorrow" adds the video to Watch later (not in incognito). In bedtime,
  "Stop after videos in a row" acts as 1, so nothing starts by itself; the question then says it is bedtime. The sleep timer (15, 30 or 60 min) is set
  when bedtime first asks, only if none is running.
- **Focus mode** switches on Hide related, Hide comments and Calm Home while active, each optional (all on by default). Its schedule uses whole hours.
  Bedtime can bring it.
- **Calm Home** asks nothing of YouTube: Continue watching and Watch later from the device, new videos from the subscription feed already kept
  (refreshed if stale, Shorts left out, the usual feed filters applied). In incognito it is empty and says so.
- **Counting.** Every player registers with one guard; time is measured from the last tick (at most 5 s at once), so several loops and players never
  count twice. Android's playback service ticks too (the activity's loop stops in the background); out of view a pause is told by a notification
  ("Digital wellbeing" channel). Incognito time is kept per day as milliseconds only, for 15 days.
- **Row alignment:** both row components (the video card with the thumbnail beside the text, and the media row of playlists, history and
  downloads) align to the top. The menu button moves to the top with it, as on YouTube.

## 5. Known issues / unverified assumptions
- Android is compile-only: whether the service's loop runs with the screen off (it runs on the main thread of the process, like the session), the
  notification and its permission are untested.
- Limits count per device; a synced second device has its own counts (open question in `docs/WELLBEING.md`).
- A Lock can still be undone by clearing the app's data or changing the device clock (stated in `docs/WELLBEING.md`).
- Focus mode and bedtime hours follow the clock at the next tick; a page already open updates within a second.
- Shorts time counts only while the Shorts page is the open page (the service cannot tell a Short from a video); Shorts do not play in the background.
- The old dialogs' tags `break.pause`, `break.keep`, `shorts.leave`, `shorts.more` are kept; new: `bedtime.stop`, `bedtime.keep`, `bedtime.save`, `wellbeing.dialog`.

## 6. Manual test checklist
1. Settings > Digital wellbeing: blocks Stopping points, Less pull, Focus mode, Bedtime, Feeds, Shorts; "When it is time for a break" under the break reminder and "When the Shorts limit is reached" under the Shorts limit.
2. Calm Home on: Home shows only Continue watching, Watch later and "New from your subscriptions".
3. Focus mode On: Calm Home, no related videos, no comments. "On a schedule" with hours around now, then hours that exclude now.
4. Break reminder 15 min, Remind: after 15 minutes of playing the question appears and the video keeps playing.
5. Same with Delay: the video pauses, "Keep watching in 0:59" counts down; play from the player: it pauses again.
6. Same with Lock: only "OK"; after 5 minutes it plays again normally.
7. With Delay set, switch the reminder off: the page says it applies until tomorrow.
8. Shorts limit 15 min, Lock: after 15 minutes of Shorts, Shorts stop until midnight; normal videos play.
9. Bedtime with hours around now: the question once, "Save for tomorrow" puts the video in Watch later; autoplay and the queue do not continue.
10. Incognito: watch a few minutes; Watch statistics' today goes up, with no channel.
11. Android: 4, 5, 8 and 9 with the screen off and audio in the background; a notification says why it paused.
12. Channel Videos tab, a playlist, related videos: each title starts level with the top of its thumbnail.
