# 222 To-do: owner confirmations

## 1. Summary
The owner confirmed on 2026-11-30 that every "To confirm" item works. All 22 were removed from `docs/TODO.md`.
T49 (git history cleanup) stays open.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| T02, T03, T04, T06, T13, T21, T24, T26, T28, T30, T31, T32, T33, T38, T39, T40, T42, T44, T45, T46, T47, T48 work | confirmed | owner's statement ("I confirm all works"); nothing run by the agent |

## 3. Files created/changed
- `docs/TODO.md`
- `docs/reports/222-todo-confirmations.md`

## 4. Decisions the spec didn't dictate
- "All works" was read as the "To confirm" items only, not T49, which is not started.
- The empty "To confirm" section is kept, marked "Nothing waiting."

## 5. Known issues / unverified assumptions
- The confirmation was given for all items at once: devices, package formats (T33: .rpm, .deb, .msi) and cases tried are not recorded.
- Limits noted in earlier reports (e.g. blur cost not measured, Flatpak's older mpv) have no new measurements.

## 6. Manual test checklist
1. None.
