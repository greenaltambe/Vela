# 202 Playlist reads right after writes (T08)

## 1. Summary
A playlist read straight after adding or removing videos was already up to date every time, so the feared removal of a just-added video was not seen.
The one late answer, a new playlist missing from the account's list for up to 2.7 s, cannot remove anything. No app change; T08 is closed.

## 2. Verification
One run of `LivePlaylistLagTest` on 2026-11-29: test account, website client, one temporary private playlist (at most 8 videos), no spacing between calls. 12 writes, all accepted.

| Read after | First read up to date | Answered after the write | Verified by |
|---|---|---|---|
| Adding one video (5 times) | 5 of 5 | 182-207 ms | running (live) |
| Adding 3 videos in one request | 1 of 1 | 196 ms | running (live) |
| Removing one video (4 times) | 4 of 4 | 184-200 ms | running (live) |
| Deleting the playlist (account's list) | yes | 327 ms | running (live) |
| Creating the playlist (account's list) | no; yes on the second read | 374 ms stale; 2708 ms up to date | running (live) |

The late new playlist is harmless by the code (reading): a synced playlist the account's list lacks is read on its own, and nothing is removed for not being listed.

## 3. Files created/changed
- `innertube-auth/src/liveTest/.../LivePlaylistLagTest.kt` (new)
- `docs/TODO.md` (T08 removed)

## 4. Decisions the spec didn't dictate
- Wrote to the throwaway account in `~/.vela-test/`, as the existing live write tests do; the playlist was deleted and confirmed gone.
- Measured without the app's 1.5 s spacing, a stricter case than the app's.
- Closed T08: its two faults and the large addition are fixed (T35, T36, T39) and no open question is left. A new fault would get a new entry.

## 5. Known issues / unverified assumptions
- One run, one account and region. Long playlists (hundreds of videos), Watch later and Liked videos were not measured; YouTube may be slower for them.
- If a list were late, the video would go here and return at a later sync.
- Offline tests were not rerun: only a live test file was added.

## 6. Manual test checklist
1. Nothing new to test: the app is unchanged.
