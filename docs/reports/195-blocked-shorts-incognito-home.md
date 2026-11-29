# 195 Blocked Shorts leave Home; incognito Home (T20, T15)

## 1. Summary
Blocking a channel now takes its newest Shorts out of the Shorts rows on Home. In incognito, Home leaves out Continue watching, subscriptions and the subscription Shorts shelf, and shows a card with Search and Explore.
All offline tests, the Android build and lint pass; not tried in the running app.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (final) | 2316 tests, 0 failures; lint passes | running |
| Only channels blocked since the start are asked, once; unblocking restores; a failed read is retried (`BlockedShortsTest`) | pass | running |
| A blocked channel's Short leaves a row on Home and returns on unblock (`HomeGroupsUiTest`) | pass | running (desktop harness, fake sources) |
| Incognito Home: no such shelves, card shown, they return afterwards; screenshot looked at | pass | running (same) |
| Against real YouTube Shorts rows; Android device | not run | not run |

## 3. Files created/changed
- New: `feed/BlockedShorts.kt`, `BlockedShortsTest.kt`
- Changed: `feed/Blocklist.kt`, `AppServices.kt`, `HomeScreen.kt`, `HomeShelvesUi.kt`, two UI tests, `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- YouTube's Shorts rows name no channel, so the blocked channel is asked for its own Shorts: one request per newly blocked channel, at most ten.
- The subscription Shorts shelf is hidden in incognito too: it shows the followed channels.
- Without the card, signed-out incognito Home was blank (seen in the test screenshot), so one was added.

## 5. Known issues / unverified assumptions
- Only a channel's newest page of Shorts is read; an older one in a row stays.
- After a restart, a row may again hold a blocked channel's Short; it is skipped when played.
- "Newly blocked" is counted from app start.

## 6. Manual test checklist
1. Note a Short in a Home row, block its channel from the Shorts player, return to Home: it is gone.
2. Turn on incognito: Home shows the card; Search and Explore work. Turn it off: the shelves return.
