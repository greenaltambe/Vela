# 173: Pending tasks list

## 1. Summary
Collected open work from `docs/plans/`, recent reports and the working tree. No code or plan changed.
Open: two backlog bugs and the testing of incognito. The rest is untested, undecided or deferred. The backlog file is partly out of date.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Backlog 1, 2 (`/`, playlist toast) | implemented (report 128), never tested | report and code search |
| Backlog 4 (full synced playlist) | `OverflowDialog` and `moveOverflow` exist | code search |
| Group dialog channel search | not present | code search |
| `redirect?q=` links in descriptions | unwrapped in `DescriptionText.kt` | code reading |
| App behaviour | nothing run | not run |

## 3. Files created/changed
- Docs: this report.

## 4. Decisions the spec didn't dictate
Pending list:

Open
1. Backlog 5: Android account tier "Requested format is not available".
2. Backlog 6: unreadable player error overlay.
3. Incognito (reports 170, 171): built, uncommitted, unreleased; Android and the real desktop window untested.

Built, needs confirmation
4. Backlog 1: `/` on search results. Known limit: after clicking a result card it may need a click on blank page first.
5. Backlog 2: playlist Undo toast.
6. Backlog 4: overflow of a full synced playlist.
7. Backlog 3: playlist sync investigation, no scope defined; reports 164-168 fixed several sync faults since.

Deferred or parked
8. Search field in the New group / Edit group dialog.
9. In-app updates from GitHub Releases.
10. Social handles in descriptions (source format unconfirmed).
11. Outline emoji on Linux desktop.
12. Local rule feeds; creating, renaming and deleting YouTube custom feeds.
13. Prank mode.
14. Incognito extras: recents screenshot blocking, incognito keyboard, sharing a link into incognito.
15. Unmeasured: Home chip token lifetime. Not implemented: PO tokens (report 65).

## 5. Known issues / unverified assumptions
- Only the backlog, plan files, latest reports and targeted code searches were read; older reports' known issues and manual checklists were not swept.
- Which manual checklists the owner has already run is not recorded.
- Stale: backlog items 1, 2, 4 still listed as not implemented; `feed-overhaul.md` still says "not started" although 0.6.1-beta.5 released the feed overhaul.

## 6. Manual test checklist for the user
1. Run the checklist in report 171.
2. On the search results page press `/`.
3. Add a video to a local playlist, check the toast and Undo.
