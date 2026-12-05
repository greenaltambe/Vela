# 228 Digital wellbeing: first decisions

## 1. Summary
Recorded the owner's two decisions (passive viewing counts; the viewer chooses strictness) in `docs/WELLBEING.md`,
with proposed strictness levels and what counting in the background needs. No code changed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Break reminder and Shorts limit are counted in `ui/AppShell.kt` | yes | reading the code |
| How that counting behaves in the background | likely unreliable | not tested |

## 3. Files created/changed
- `docs/WELLBEING.md`, `docs/TODO.md`, this report

## 4. Decisions the spec didn't dictate
- Proposed, not agreed: the three levels, and that loosening a limit under Delay or Lock waits until the next day.

## 5. Known issues / unverified assumptions
- A lock can be undone by clearing Vela's data or reinstalling.

## 6. Manual test checklist
1. Check the three levels, and answer the open questions in `docs/WELLBEING.md`.
