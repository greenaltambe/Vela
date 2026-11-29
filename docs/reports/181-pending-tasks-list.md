# 181: Pending tasks after reports 174-180

## 1. Summary
Listed what is left, from `docs/plans/`, recent reports and the changelog. Incognito, the playback fix, in-app updates, group search and description links are committed (`38b5d86`) but not released.
No code changed.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Work tree committed | `38b5d86` on `main` | `git log` |
| Plan statuses and `[Unreleased]` changelog | as listed below | file reading |
| App behaviour | nothing run | not run |

## 3. Files created/changed
- Docs: this report.

## 4. Decisions the spec didn't dictate
Next step
1. Release `0.6.1-beta.8` (the owner wanted it once the work is done).

Built, not confirmed by the owner
2. In-app updates: a real download and install (report 177, section 6).
3. The player's error screen on the phone (report 174).
4. `/` on search results (report 128; after clicking a result card it may need a click on blank page first).
5. Undo toast after adding to a playlist.
6. Overflow of a full synced playlist.
7. Playlist sync with YouTube: investigation item with no scope; reports 164-168 fixed several faults since.

Not started
8. Emoji drawn as outlines on Linux desktop (cause not confirmed).
9. Custom feeds: local rule feeds; creating, renaming and deleting YouTube custom feeds.
10. Prank mode.
11. Incognito extras: block the recents screenshot, incognito keyboard, share a link into incognito.
12. PO tokens; lifetime of the Home chip tokens (unmeasured).

Small, optional or undecided
13. Hide "Continue watching" and subscriptions while incognito (undecided).
14. YouTube links in comments, posts and About open inside Vela.
15. "Show selected only" in the group editor.

## 5. Known issues / unverified assumptions
- Older reports' known issues and checklists were not swept.
- Stale: backlog items 1, 2, 4 still read as not implemented; `feed-overhaul.md` and `next-home-feed-split.md` still read as not started although the feed overhaul shipped in 0.6.1-beta.5 (report 173).

## 6. Manual test checklist for the user
1. Items 2-6 above; the checklists are in the reports named there.
