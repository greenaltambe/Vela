# 170: Incognito mode, plan and mechanics

## 1. Summary

Plan only, no code changed. One privacy rule everywhere ("nothing is recorded, the account is not used"), with two ways in: a full switch (both platforms) and a per-video entry.
Desktop: incognito is a property of a tab. Android: "Open in incognito" turns the one app-wide mode on and plays the video; it stays on until the user exits.
The tabs already own their navigator, player and page stores, so desktop fits well; the real work is stopping every write and the account fallback.

## 2. Verification

| check | result | verified by |
|---|---|---|
| Desktop tabs have their own navigator, player, Home feed | yes (`Workspace.kt`, `TabPlayer.kt`, `main.kt`) | code read |
| Android has one session and one player sheet | yes (`PlaybackRuntime.kt`, `PlayerSheetState.kt`) | code read |
| Playback can fall back to the account by itself | yes (`FallbackChain.candidateTiers`) | code read |
| `vela.log` receives search queries and video ids | yes (request subject goes to `DiagnosticsLog`'s file sink) | code read |
| Ctrl+Shift+N is taken (new window) | yes (`DesktopWindow.kt`) | code read |
| Ctrl+Shift+P is free | no binding found | grep only |
| Anything run | nothing | - |

## 3. Files created/changed

- Docs: `docs/reports/170-incognito-plan.md` (this file).

## 4. Decisions the spec didn't dictate (proposed, awaiting the owner)

### 4.1 What incognito means

| Area | In incognito |
|---|---|
| Watch history, resume position | Nothing written. A video starts from 0 (or the link's time) |
| Search history | Not saved, not shown as suggestions |
| "Tell YouTube what I watch" | Off, whatever the setting says |
| Account | **No request carries cookies**: no fallback tier (even with "always use account"), no account Home or Shorts, no like or subscribe on the account |
| Synced playlists | Editing disabled (an edit could wait in the outbox and be sent later) |
| `vela.log`, Diagnostics | Query and video id replaced by "incognito" |
| Caches keyed by video (SponsorBlock, RYD, DeArrow, thumbnails on disk) | Read allowed, not written |
| Restore-last-video snapshot, Home "last opened" | Not written |
| MPRIS, Android media notification | Generic "Incognito" title, no artwork |
| Local subscriptions, playlists, downloads, history | Readable. Deliberate local saves (download, local playlist, local subscribe, delete) still work; download says it will be visible |
| Background feed refresh, sync, auto-download | Unchanged (not caused by what you watch) |
| Break reminder, Shorts daily limit | Still count (otherwise incognito bypasses them) |

It does **not** hide the IP address. YouTube, SponsorBlock, Return YouTube Dislike and DeArrow still receive requests. The first-use text should say so.
Cost: age-restricted videos, or an IP block that only the account gets past, fail in incognito. The error offers "Open normally"; never automatic.

### 4.2 Shared rules

- Order on entering: the running normal viewing is saved and reported first, then the flag flips.
- A viewing that was incognito at any moment writes nothing more. Turning the switch on mid-video stops updates; the row already written stays.
- Leaving never records retroactively: the incognito player is stopped.
- Leaving drops the pages visited meanwhile and their caches. Without this, Back onto an old search page runs it again in normal mode and saves the query.
- Always visible while on: tinted chrome plus an incognito icon (player and mini player too).

### 4.3 Android: global or only that video?

| Option | Problem |
|---|---|
| Only that video | Autoplay, a related tap, the queue or the channel page get recorded while the user thinks they are private |
| Until the player is closed (first proposal, rejected by the owner) | Closing the player between videos drops incognito; watching several means turning it on again and again |
| **One mode, ends on exit (recommended)** | Can be forgotten; covered by the bar and the return prompt below |

One mode:
- "Open in incognito" saves the current viewing, clears the queue, turns incognito on and plays the video. If it is already on, the menu item is hidden.
- Closing the player changes nothing. Every video, search and page stays incognito.
- A thin bar shows "Incognito · Exit" on every screen; Exit is one tap.
- Coming back after 30 minutes away with nothing playing asks "Still incognito: Stay / Exit". It never switches by itself.
- It is the same state as the full switch (4.5), so there is no second, temporary kind.

### 4.4 Desktop: tabs

- "Open in incognito tab" in every video menu: a new tab with its own incognito navigator and player.
- The flag lives on `TabModel`, so it travels with drag, reorder and tear-off.
- Anything opened from an incognito tab inside it (or in a new tab from it) stays incognito. Normal tabs are unaffected.
- Ctrl+Shift+P: new incognito tab. Ctrl+Shift+N stays "new window". Ctrl+T always opens a normal tab.
- Closing the tab discards its stores and player. Nothing to wipe on disk.
- Links from outside open a normal tab.
- Full switch: every tab behaves as incognito. Turning it off leaves explicit incognito tabs incognito and applies 4.2 to the others.

### 4.5 Full switch

- Place: profile menu (avatar), with the avatar replaced by the incognito icon while on.
- Recommended: it survives a restart (Android kills processes; silently recording again is the worse surprise), with the indicator always shown.

### 4.6 Implementation outline

1. **Core and full switch.** A per-context privacy flag (provider, so Android can flip it). `AppServices` gives an incognito view: history/search/home-prefs writes become no-ops, `actions`/`reads` are absent. `PlaybackSession` skips history, resume and `ActivityAddon`. A coroutine-context element carried by an extractor wrapper makes `FallbackChain` skip the account tier and redact the log, and tells the caches not to write.
2. **Desktop tabs.** Flag on `TabModel`, view passed to that tab's shell and player, menu item, shortcut, tab tint, MPRIS title.
3. **Android entry and exit.** Menu item, exit bar, return prompt, notification title.

Guard test: run a full incognito journey (search, play, seek, queue, close) against a database and log, then assert no table or log line changed.

## 5. Known issues / unverified assumptions

- The write list in 4.1 comes from grep and partial reading; phase 1 needs a full audit (the guard test is the backstop).
- Not read: the synced path of `PlaylistService.add`, NewPipe and yt-dlp on-disk caches, Android thumbnail disk cache defaults.
- mpv runs with `config=no` and no save-position option was found, so it should write no resume files (not tested).
- Android "recents" screenshot blocking and incognito keyboard (no learning) are not planned; either can be added.
- Sharing a YouTube link into Android in incognito is not planned.

## 6. Manual test checklist

Nothing to test yet. Decisions to confirm:

1. Android: one mode, ended only by Exit, with a prompt after 30 minutes away (4.3).
2. Incognito never uses the account, even for age-restricted videos (4.1).
3. The full switch survives a restart (4.5).
4. Deliberate local saves stay allowed (4.1).
5. Ctrl+Shift+P for a new incognito tab; Ctrl+T always normal (4.4).
