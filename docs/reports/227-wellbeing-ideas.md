# 227 Digital wellbeing: feature ideas

## 1. Summary
Added 17 proposed features (W1 to W17), a suggested order, constraints and open questions to `docs/WELLBEING.md`.
Added T49, T51 and T52 to Super Productivity. No code changed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| History data allows daily totals; no source of a video is recorded | yes | reading `WatchHistory.sq` |
| Three tasks created | reported created | running (connector's answer) |
| The Vela project had no tasks beforehand | empty | running (listing) |
| Features, sizes | not built | not verified |

## 3. Files created/changed
- `docs/WELLBEING.md`, `docs/TODO.md`, this report

## 4. Decisions the spec didn't dictate
- No streaks, scores or badges.
- `docs/TODO.md` is kept (owner); tasks in Super Productivity are short and point to it.

## 5. Known issues / unverified assumptions
- Sizes are estimates; the code for each idea was not studied.
- Which ideas help is a reading of limited research (see the document's evidence notes).
- The tasks are in the Inbox: the connector cannot choose a project.

## 6. Manual test checklist
1. Move T49, T51 and T52 from the Inbox to the Vela project.
2. Answer the open questions in `docs/WELLBEING.md` and pick the first version.
