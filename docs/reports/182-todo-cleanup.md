# 182: One to-do file

## 1. Summary
The eleven files in `docs/plans/` are replaced by `docs/TODO.md`: 21 open items, each with a description, notes and references. No code changed.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Removed files were committed and unchanged | yes, readable at `38b5d86` | `git status`, `git ls-files` |
| References to `docs/plans` outside the removed files | `docs/README.md` and `DESIGN.md` updated; task 46 and older reports left as history | search |
| "Undo toast" and `/` descriptions | from report 128 | file reading |
| Whether the "To confirm" items work | not run | not run |

## 3. Files created/changed
- New: `docs/TODO.md`, this report.
- Changed: `docs/README.md`, `docs/design/DESIGN.md`.
- Removed: `docs/plans/` (`backlog-search-and-playlist-toast`, `feed-overhaul`, `home-groups-shorts`, `later-custom-feeds`, `later-description-social-links`, `later-fun-ideas`, `later-group-channel-search`, `later-in-app-updates`, `later-linux-emoji-rendering`, `next-home-feed-split`, `youtube-playlists`).

## 4. Decisions the spec didn't dictate
- Finished plans (feed overhaul, Home groups and Shorts, playlists, social links, group search) were removed too; their open points became T09, T12, T19-T21.
- Items have fixed numbers; a finished item leaves the file.
- `docs/tasks` and `docs/reports` are the record of work done and were not touched.

## 5. Known issues / unverified assumptions
- The removed design documents held measurements and tables that the new file does not repeat; get them with `git show 38b5d86:docs/plans/<name>.md`.
- Links to `docs/plans` in older reports no longer resolve.
- Older reports' manual checklists were not swept for further open items.

## 6. Manual test checklist for the user
1. Read `docs/TODO.md`; remove or reorder anything you no longer want.
