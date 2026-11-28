# 171: Incognito mode

## 1. Summary

Incognito is built on both platforms, following `170-incognito-plan.md`: an app-wide switch (profile menu), "Open in incognito" on Android, incognito tabs on desktop.
While on: no watch or search history, no resume, **nothing reported to YouTube**, no request carries the account, and video ids and queries stay out of `vela.log`.
All offline tests pass; the Android runtime and the real desktop window have not been run.

## 2. Verification

| check | result | verified by |
|---|---|---|
| `allTests test` (2196 tests, final run) | 0 failures | running |
| `:androidApp:assembleDebug`, `:desktopApp:smokeTest` | pass | running |
| Activity reporting: nothing sent while incognito; switching on sends one final report for the part watched before, then nothing; switching off sends nothing | pass | running (`PlaybackSessionTest`, fake reporter) |
| Whole journey (search, play, seek, pause, close, modules) leaves every database table unchanged, for the switch and for an incognito tab | pass | running (`IncognitoJourneyTest`, real SQLite file) |
| The same journey outside incognito does write | pass | running |
| Account tier never asked, in every fallback mode; log lines name neither query nor video | pass | running (`IncognitoTest`, fake tiers) |
| Synced playlist changes refused, outbox stays empty; local playlists work | pass | running |
| Download asked for in incognito marks its requests | pass | running |
| Bar, Exit, menu entry, Shorts entry, return question, Back cannot reach pages visited meanwhile | pass | running (desktop UI harness) |
| Tab flag on tear-off and move; switch resets only tabs that saw it | pass | running (`WorkspaceTest`) |
| Home screenshot with the bar | looks right | running (looked at the PNG) |
| `AltClient` log line, MPRIS title, window title, tab tint, Ctrl+Shift+P, thumbnail disk cache | not exercised | compile-only |
| Android: wiring, media notification title, return question on `onStart` | not exercised | compile-only |
| Activity reporting against a real account | not exercised | not run |

One full run stopped on a Kotlin incremental-compiler cache error; it passed with `-Pkotlin.incremental=false`.

## 3. Files created/changed

- New, shared: `privacy/Privacy.kt` (switch, flag, request marker), `privacy/IncognitoExtractor.kt`, `ui/IncognitoUi.kt`, `ui/platform/IncognitoImages.kt`, `jvmMain/.../DesktopImageLoader.kt`.
- Playback and reporting: `PlaybackSession`, `ActivityAddon`, `PlaybackAddon`.
- Requests and storage: `FallbackChain`, `Modules`, `ApiCache`, `ModuleLog`, `SegmentRepository`, `SponsorBlockAddon`, `DeArrow`, `DownloadManager`, download `Models`, `PlaylistService`, `HomeSources`, `Backup`, `AltClient`.
- Services and UI: `AppServices`, `AppShell`, `Navigator`, player sheet and view, page stores, Home, Search, video, Shorts, History, playlist, download and profile screens, icons.
- Desktop: `main`, `Workspace`, `DesktopWindow`, `TabStrip`, `TabPlayerBridge`, `DesktopPlaybackRuntime`, `MprisService`.
- Android: `PlaybackRuntime`, `MainActivity`, `ImageLoaderSetup`.
- Tests: `IncognitoTest`, `IncognitoJourneyTest`, `IncognitoUiTest` (new); `PlaybackSessionTest`, `WorkspaceTest`, `DownloadManagerTest`, `WrappersForwardEverythingTest`, `PerTabSponsorBlockTest`.
- Docs: `CHANGELOG.md`, `SPEC.md` status note, this report.

## 4. Decisions the spec didn't dictate

Edge cases handled beyond the plan:
- "Tell YouTube what I watch" is blocked twice: in the per-viewing add-on and in the platform's `enabled` gate.
- Home hides the shelves built from history (Because you watched, channels you watch, interests): they would send history-derived requests. Continue watching and subscription shelves stay.
- Hidden or refused in incognito: Not interested, Hide channel, SponsorBlock and DeArrow submissions, rating, sign-in prompts and adding accounts.
- Opening a saved playlist does not update its copy. "Delete after watching" does not delete.
- Unticking a playlist's sync is allowed (it changes nothing on YouTube).
- A Short opened in incognito on Android stays in the Shorts player (a video page over it would fight for the one player).
- A download asked for in incognito never uses the account, also on later retries.
- The desktop window title reads "Incognito - Vela".
- Exit goes to Home and closes the video and queue.
- The icon is a crossed-out eye (the icon library in use was not searched for a better one).

## 5. Known issues / unverified assumptions

- Not anonymity: YouTube sees the IP address; SponsorBlock, DeArrow and Return YouTube Dislike are still queried (the last gets the video id).
- Background jobs still use the account as configured: history read, playlist sync, outbox of earlier changes, automatic downloads. They do not depend on what is watched in incognito.
- Reports queued for a video watched before incognito may be delivered shortly after it turns on.
- Android: turning the switch on mid-video leaves the old title in the media notification until the stream is loaded again.
- Retry or resume of an older, ordinary download while incognito follows the download account setting.
- Explicit actions are still stored: downloads (and their notification entry), local playlists, local subscriptions, marking notifications read.
- Not checked: what libmpv, Media3, yt-dlp and NewPipe print to system logs or cache on disk; captcha WebView cookies stay.
- Desktop "Open in incognito tab" opens a Short on the video page.
- Not built: Android screenshot blocking in recents, incognito keyboard, sharing a link into incognito.

## 6. Manual test checklist

Both platforms (signed in, with "Tell YouTube what I watch" on, ideally a throwaway account):
1. Turn incognito on from the profile menu, search something, watch a video for two minutes. Turn it off: neither appears in History, recent searches, or youtube.com history.
2. Watch half a video normally, turn incognito on, watch on, turn it off: history shows the position from the moment you turned it on.
3. In incognito, Diagnostics shows `streams(incognito)` and no account line.

Android:
4. Long list, a video's menu, "Open in incognito": the bar appears and the video plays. Close the player, play other videos: the bar stays.
5. Check the media notification says "Incognito". Open fullscreen and Picture-in-Picture: no bar, no layout gap; the video page under the bar has no doubled top margin.
6. Force-stop and reopen: still incognito. Leave it 30 minutes with nothing playing, return: "Still incognito" asks.
7. Tap Exit while a video plays: it stops, Home shows, Back does not reach earlier pages.

Desktop:
8. Menu "Open in incognito tab", and Ctrl+Shift+P: tinted tab with icon; Ctrl+T gives a normal tab.
9. Play in a normal and an incognito tab; GNOME's media widget shows "Incognito" for the incognito one.
10. Drag the incognito tab to a new window and back: it stays incognito.
11. Turn the full switch on and off: all tabs tint; afterwards the incognito tab is still incognito.
