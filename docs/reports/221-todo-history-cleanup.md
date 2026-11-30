# 221 To-do entry: git history cleanup (T49)

## 1. Summary
Added T49 to `docs/TODO.md` under a new "Fixes" section. Nothing in the history was changed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| The early commit checked before is still in `origin/main` (last fetched state) | yes | running (`git merge-base`) |

## 3. Files created/changed
- `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- The entry does not say what the files show, because the to-do file is public; it points to report 46.

## 5. Known issues / unverified assumptions
- Report 46, already in the repository, describes the files; the cleanup should consider rewording it too.
- Copies others have made of the repository would not be changed by a rewrite.

## 6. Manual test checklist
1. Say when to prepare the cleanup steps.
