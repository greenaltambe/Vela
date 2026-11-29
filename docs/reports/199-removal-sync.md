# 199 Sync removals from Continue watching; "Sync from your account" can remove channels (T28, T30)

## 1. Summary
Removals from Continue watching now travel with Sync's "Watch and search history", and so does their Undo.
"Sync from your account" has a switch, off by default, to also remove channels no longer followed on YouTube. Offline tests, the Android build and lint pass; not tried on devices or an account.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (third run) | 2325 tests, 0 failures | running |
| First run | 268 shared tests failed with missing classes, probably files rebuilt during the run (not established); one new test was wrong. Second run corrected it | running |
| A removal and its Undo reach the other device; history stays (`SyncServiceTest`) | pass | running (encrypted local folder) |
| Only an old channel missing from a complete list is removed; a just-subscribed one, one waiting to be sent and one without a `UC` id stay; backup asked first | pass | running (fake network, saved sample page) |
| Nothing removed after a failed backup, a list cut off by a server error, or when over half of many would go | pass | running (same) |
| The switch and the result text on screen | not tested | compile-only |
| A real account; Android | not run | not run |

## 3. Files created/changed
- T28: `SyncDomains.kt` (`ContinueRemovalsDomain`), `SyncService.kt`, `SyncServiceTest.kt`
- T30: `InnertubeClient.kt` (`subscriptionList`), `InnertubeAccountSync.kt`, `Accounts.kt`, `AppServices.kt`, `Settings.kt`, `SettingCopy.kt`, `SyncFromAccountCard.kt`, `AccountsScreen.kt`, `SubscriptionSyncText.kt` (new), `InnertubeTest.kt`
- `CHANGELOG.md`, `docs/TODO.md` (also T39, found while reading for T08)

## 4. Decisions the spec didn't dictate
- Removals are not added to backups, only to Sync.
- Removal needs a list read to its end; a page with no readable channel does not count as the end.
- Kept regardless: channels subscribed in the last 10 minutes, ones waiting to be sent, ones without a `UC` id.
- Refused when more than 10 channels and more than half of the list would go.
- A "Before a large sync change" backup is made whenever something is about to be removed.
- Groups keep a removed channel's id, so subscribing again restores its place; its notification level is lost.

## 5. Known issues / unverified assumptions
- Whether YouTube's real list ends the way the code expects for a long list is from the earlier measurement, not re-measured. If it is cut off in a way that looks complete, the half-of-the-list rule is the remaining guard.
- Channels imported from a file into a Google account and never followed on YouTube count as unfollowed when the switch is on.
- A device on an older version ignores the removal records.

## 6. Manual test checklist
1. Two devices with Sync: remove a video from Continue watching on one, sync both: gone on the other. Undo, sync: back.
2. Subscriptions > channel list: switch "Also remove unfollowed channels" on. Unfollow a test channel on youtube.com, wait ten minutes, "Sync now": it is removed and the text says so; Backups lists a new copy.
3. Switch off, unfollow another, sync: it stays.
