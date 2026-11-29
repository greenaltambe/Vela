# 196 Playlist sync (T08) and proof-of-origin tokens (T10): investigation

## 1. Summary
Playlist sync has two reproduced faults: the same waiting change can be sent twice, and a playlist deleted while the hourly limit is reached comes back and stays.
For some videos, Vela's direct clients (iPhone, Android) serve only about the start of a stream without a token: later parts answer 403. No app code changed.
Correction (report 197): not every video is affected. In the first probe one video's audio was served past 1 MB, and `LiveAltClientTest` later fetched the end of two videos' files.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Two `PlaylistService` instances over one database draining at once | `addMany [a]` sent twice; fake YouTube holds `a` twice | running (temporary test, fake account) |
| Android has two instances: the app's and `PlaylistSyncWorker`'s, each with its own lock | yes | code reading |
| Delete while writes are limited, then sync | playlist is back in the library | running (same) |
| The same after the limit lifts | deleted on the fake YouTube, still listed here as "synced" | running (same) |
| Incognito and scheduled jobs | playlist and history jobs still use the account; recorded in report 171; the changelog says no request uses the account | code reading |
| Direct clients, anonymous, live, 3 videos: every audio stream | stereo streams 206 near the start, 403 from about 1 MB or earlier (lower bitrates earlier) | running (temporary live test) |
| Same: 144p, 720p, surround at 0, 10, 50, 90 % of the file | start 206; 50 % and 90 % 403 in all; 10 % 403 in the large files | running (same) |
| The existing live test (`LiveAltClientTest`) | passes: it reads only the first 1 KB | running |
| Token guide (yt-dlp wiki, edited 2026-07-12): needs one for streaming: web, web_safari (not its HLS), mweb, android, ios; not for tv, web_embedded, android_vr | read | web page |
| Report 65: `web_embedded` URLs answered 403 past 1 MiB on the owner's phone | differs from the guide | earlier measurement |

## 3. Files created/changed
- This report, `docs/TODO.md`. The temporary tests were deleted.

## 4. Decisions the spec didn't dictate
- Suggested: one lock for every playlist service (T35); apply a waiting deletion before reading the account, and do not re-import what waits to be deleted (T36).
- Suggested for T37, cheapest first: accept a direct client's streams only after a request near the end succeeds, so the next source is tried; then measure `ANDROID_VR`; building tokens is the large option.

## 5. Known issues / unverified assumptions
- Playlist faults were reproduced with a fake account, not on YouTube; YouTube may refuse a duplicate.
- Not read yet: whether other playlist paths (partly sent large additions, a just-added video missing from the next read) lose anything.
- The stream results are from this machine, signed out, on one day. How often Vela uses this source in real use was not measured: it is asked after NewPipe fails or a stream stalls.
- What the player does when it hits the 403 was not run.

## 6. Manual test checklist
None: nothing changed.
