# 174: Second try when the account tier finds no format; readable player errors

## 1. Summary
Reproduced "Requested format is not available" for `aph3szQ2bCQ`: YouTube gives the `web_safari` client images only for it. The Android account tier now makes one
more request with other clients when that happens. The player's failure message got a scrim, light buttons and a layout that fits a phone.
Offline tests pass. After the report was written the owner reported that it works (2026-11-28); the agent ran nothing on the phone or with an account.

## 2. Verification
Live measurements: 2026-11-28, this Linux machine, yt-dlp 2026.11.23 with Node, **anonymous** (no cookies). The app uses only plain https formats, else the HLS manifest.

| `player_client` | `aph3szQ2bCQ` (3 h 9 min) | `dQw4w9WgXcQ` |
|---|---|---|
| web_safari | images only, "Requested format is not available" (also 5 of 5 repeats) | 6 HLS + 1 https, 1080p |
| web | same error | 360p only |
| ios | same error | same error |
| tv | "The page needs to be reloaded" | same |
| mweb, android, android_vr, tv_simply | 1 format, 360p | 1 format, 360p |
| web_embedded | 6 HLS + 1 https, 1080p | 6 HLS + 1 https, 1080p |
| default | 49 formats, 1440p | 45 formats, 2160p |
| **default,web_embedded** (chosen) | 22 HLS + 33 https (TVHTML5, VISIONOS), up to 1440p, 5 s | 23 HLS + 28 https, 2160p, 3 s |

yt-dlp's verbose log for web_safari on that video: "YouTube is forcing SABR streaming for this client".

| check | result | verified-by |
|---|---|---|
| Range requests on https URLs (web_embedded 18; default 18, 134, 140) up to 300 MB | 206 (one 416 past the end of the audio file) | running, anonymous |
| HLS segments from start, middle and end (93, 301, 230, 234, 312); master manifest | 200 | running, anonymous |
| Second try only on "no format", for streams and video info, with cookies, never a third | pass | running (`AuthenticatedYtDlpExtractorTest`, fake runner) |
| Embedded-player URLs dropped only when a manifest exists | pass | running (same) |
| Account reason reads "no playable format"; long reasons cut between words | pass | running (`AgeRestrictedChainTest`) |
| 360×640 player: message and buttons inside the picture, clear of Back, no seek bar or settings drawn over them | pass; screenshot looked at | running (`PlayerFailureUiTest`, desktop harness) |
| `./gradlew allTests test :androidApp:compileDebugKotlin` | pass, 0 failures | running |
| The fix on the phone | "it works" (checklist steps, qualities and timing not reported) | owner, by running |
| Error overlay on Android | not reported | compile-only |

## 3. Files created/changed
- yt-dlp: `AuthenticatedYtDlpExtractor.kt` (`noFormatsArgs`, `withoutEmbeddedPlayerUrls`).
- Android: `PlaybackRuntime.kt` (second arguments `youtube:player_client=default,web_embedded`).
- Shared: `PlayerView.kt` (failure overlay; controls during a failure), `FallbackChain.kt` (short reasons).
- Tests: `AuthenticatedYtDlpExtractorTest`, `AgeRestrictedChainTest`, `PlayerFailureUiTest`.
- Docs: `CHANGELOG.md`, backlog (items 5, 6), this report.

## 4. Decisions the spec didn't dictate
- `web_safari` stays first (the client measured to play on the phone, report 65). The other clients are asked only after it finds nothing, as a separate request.
- `web_embedded` is added for the case where yt-dlp's own clients give a signed-in account nothing usable. Its plain URLs are dropped when there is an HLS manifest, because they answered 403 for the signed-in phone (report 65).
- The second try counts as one request in the account governor's budget.
- Desktop passes no second arguments (unchanged).
- During a failure: no play/previous/next buttons anywhere; on the phone's small player also no seek bar, captions, cast or settings. Back stays.
- The message uses the smaller text style on the small player, and the buttons share a line.

## 5. Known issues / unverified assumptions
- Signed in, yt-dlp chooses different default clients than measured here. Which client and formats served the phone was not recorded.
- If the second try returns HLS only: no quality menu, the quality cap does not apply, and the video cannot be downloaded.
- A video needing the second try takes two yt-dlp runs (a resolve was 12-25 s each on the phone, report 65; the failing first run may be quicker, not measured). The whole chain has a 75 s limit.
- The anonymous measurements do not show why the phone's anonymous tiers were told to sign in.
- Videos that cannot be embedded rely on the default clients alone in the second try.
- No PO token support; if YouTube forces SABR on the other clients too, this fails again.
- The working tree also holds the uncommitted incognito work (reports 170, 171), which changed `PlaybackRuntime.kt` and `PlayerView.kt` too; separating the two needs partial staging.

## 6. Manual test checklist
1. `./gradlew :androidApp:installDebug`, sign in, open `aph3szQ2bCQ` on mobile data (where it failed). It should start; note how long it takes.
2. Play it for several minutes and seek past the first hour. Note the qualities offered.
3. If it fails, note the message and the account lines in Diagnostics.
4. Open three other videos: they should start as before.
5. On any failing video (or a simulated failure from Diagnostics), in the small player and fullscreen, light and dark theme: the text and buttons are readable, Back works, nothing overlaps.
