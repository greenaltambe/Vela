# Vela: to do

The one list of open work: things to confirm, fixes, features and ideas. Last reviewed 2026-11-30 (after release 0.8.0).

## How to keep it

- One entry per item, under the section that fits, with the next free number (`T52` is next). Numbers are never reused.
- Each entry has **What** (the problem or the idea, enough to start without asking), **Notes** (what is known, measured or decided) where there is something,
  and **Refs** (reports, tasks).
- A finished item is removed from here: the report and `CHANGELOG.md` record it. An item that is built but untested moves to "To confirm".
- Say what was measured and what is only assumed.

## Overview

| ID | Section | Item |
|---|---|---|
| T49 | Fixes | Remove private material from the git history |
| T51 | To confirm | Android system media players: picture, Next, launcher controls |

## Fixes

### T49 · Remove private material from the git history
- **What:** old commits still hold files that should not be public. Rewrite the history without them, force-push the branch and the tags, and check the releases and the in-app update afterwards.
- **Notes:** not started. Which files is in the report below (section 1). Hard to undo: keep a full copy of the repository first. The owner does every push.
- **Refs:** report 46.

## To confirm (built, not reported as tested)

### T51 · Android system media players: picture, Next, launcher controls
- **What:** quick settings, lock screen and a launcher's player (Niagara) show the picture and channel; play, pause and next work, also with the screen off and several times in a row.
- **Notes:** tested in simulated Android and the desktop harness only. The launcher fix rests on reading the media library's source.
- **Refs:** report 224.
