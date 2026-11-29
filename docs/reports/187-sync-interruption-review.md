# 187 Sync when the app is closed early

## 1. Summary
Closing Vela during a sync cuts it off. A cut upload or a partly applied set of additions is put right by the next sync.
Two narrow cases are not (T31): a cut while changes are being written here can later overwrite a newer change from another device, or stop Sync after a large deletion. No code changed.

## 2. Verification
| Case | Result | Verified by |
|---|---|---|
| Killed during the upload | nothing changed locally; next sync converges | running (temporary test, in-memory storage) |
| Killed after 10 of 30 incoming additions | next sync brings all 30; both devices equal | running (same) |
| Killed after applying one of two edits, then the other device edits that item again | the newer edit is lost: both end with the older value | running (same) |
| Killed after applying 5 of 25 incoming deletions | next sync finishes | running (same) |
| Killed after applying 20 of 25 incoming deletions | next sync is aborted by the mass-delete guard | running (same) |
| WebDAV and desktop folder upload to a temporary file, then move it into place | yes; WebDAV falls back to a direct upload if the server cannot move | code reading |
| Android folder upload writes the file directly | a cut leaves a broken file, which other devices skip | code reading |
| Desktop does not sync on quit | no such call | code reading |
| Android syncs when the app is left, and in a background job about every 30 minutes (not Wi-Fi sync, not manual) | yes | code reading; not run on a device |

The temporary test was deleted. No real server or device was used.

## 3. Files created/changed
- New: this report
- Changed: `docs/TODO.md` (T31, T32)

## 4. Decisions the spec didn't dictate
- Review only.
- Suggested fix for T31: remember what is about to be applied before applying it, so a cut sync is finished as the same merge instead of read as local changes.

## 5. Known issues / unverified assumptions
- How often a real cut lands during the writing step was not measured; it is the short step after the upload.
- `SyncWorker` builds its sync without the safety backup, so a large background merge makes none (T32, code reading).
- After a broken upload, another device that reads no other file may report a wrong sync code until the file is rewritten (code reading).

## 6. Manual test checklist
1. Desktop with WebDAV: change something, close Vela within a few seconds, check the other device: the change is missing. Open Vela again, wait half a minute: it arrives.
2. Android: change something, leave the app, wait a minute, check the other device.
