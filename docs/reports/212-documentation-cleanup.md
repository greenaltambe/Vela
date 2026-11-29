# 212 Documentation cleanup

## 1. Summary
The current documents were brought up to date and earlier plans moved to `docs/archive/`. No report or other record was deleted.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Relative links and file paths named in the current documents | resolve (the two `NN-name.md` patterns aside) | running (script) |
| README and spec claims about modules, source order, defaults, platforms | checked against the code | reading |
| How the documents render on GitHub | not seen | not run |

## 3. Files created/changed
- Rewritten: `README.md` (features and install, now with incognito, own and YouTube feeds, Sync, Flatpak), `docs/README.md` (it linked a folder that did not exist), `docs/SPEC.md` (it said no code was written)
- Moved: `docs/design/DESIGN.md` and `docs/tasks/` to `docs/archive/`; the old spec copied there; `docs/archive/README.md` (new)
- Corrected: `CONTRIBUTING.md`, `docs/RELEASING.md` (setup section shortened; what happens without signing secrets was wrong), `docs/TODO.md` (a path), `CLAUDE.md` (module list), the issue template's leftover note

## 4. Decisions the spec didn't dictate
- The spec's section 5 (architecture rules) is unchanged, with its number, since other files point to it. A privacy section was added from the old status notes.
- Reports stay where they are: code comments and the task rule point to them.
- `BUILDING.md`, `SECURITY.md` and `remote-config.md` were left as they are.

## 5. Known issues / unverified assumptions
- Code comments that cite reports were not checked.
- The Flatpak description file names the licence "GPL-3.0-only"; the README says "or later". Not changed: the owner's choice.
- One further matter found during the review was reported to the owner directly.

## 6. Manual test checklist
1. Read the README and `docs/SPEC.md` and correct anything that is not how you want Vela described.
