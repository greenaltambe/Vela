# 172: Account tier "Requested format is not available" (backlog only)

## 1. Summary
Looked into an Android playback failure on video `aph3szQ2bCQ` from a screenshot and added it to the backlog.
No code changed. The cause is inferred from the code, the error text and report 65; it was not reproduced.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Android account tier requests only `web_safari` | yes, `PlaybackRuntime.kt:159` | code reading |
| Error composition and 80-character cut | `FallbackChain.composeFailure` / `shortReason` | code reading |
| Reproduce the failure | not done (no yt-dlp on this machine, needs the phone and account) | not run |

## 3. Files created/changed
- Docs: `docs/plans/backlog-search-and-playlist-toast.md` (items 5 and 6), this report.

## 4. Decisions the spec didn't dictate
- Used the existing backlog file as the todo list.
- Logged the unreadable error overlay as a separate item (6).

## 5. Known issues / unverified assumptions
- That the anonymous "sign-in required" is the bot check is assumed from report 65.
- Why `web_safari` gave no selectable format (PO token, SABR-only, JS challenge, outdated yt-dlp, something specific to this video) is unknown.

## 6. Manual test checklist for the user
1. Open `aph3szQ2bCQ` again, on Wi-Fi and on mobile data; note whether it still fails.
2. Open another video on the same network; note whether the account tier works for it.
3. Note the yt-dlp version on the Health screen.
