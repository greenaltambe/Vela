# 185 Subscriptions and YouTube: what is sent to the account

## 1. Summary
Signed in, only the video page's button sends subscribe and unsubscribe to YouTube. The channel page, the search channel card and the channel list change this device only.
Recorded as T29 in `docs/TODO.md`. No code changed.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `VideoScreen` calls `services.actions` subscribe / unsubscribe, and rolls back on failure | yes | code reading |
| `ChannelScreen` (both layouts), `SearchScreen`, `SubscriptionsScreen` "Unsubscribe" | local table only | code reading |
| Android and desktop both provide account actions | yes (`MainActivity`, desktop `main.kt`) | code reading |
| "Sync from your account" adds channels and removes none | yes (`InnertubeAccountSync.pullSubscriptions`) | code reading |
| Writes held back by the hourly limit | kept in memory (`InnertubeAccountActions`) | code reading |

Nothing was run, and nothing was sent to a YouTube account. The owner reported the unsubscribe case.

## 3. Files created/changed
- New: this report
- Changed: `docs/TODO.md` (T29)

## 4. Decisions the spec didn't dictate
- Suggested: make all four places behave like the video page, with no new setting (the local profile covers device-only subscriptions).
- Suggested: keep waiting writes across restarts; make "also remove channels unsubscribed on YouTube" a later setting, off by default.

## 5. Known issues / unverified assumptions
- A queued write is also dropped if the account is switched before it is sent, and a queued write that then fails is not reported (read).

## 6. Manual test checklist
1. Signed in, unsubscribe from the video page: YouTube shows it too.
2. Unsubscribe from a channel page, then check YouTube: by this review it is still subscribed.
3. Then "Sync from your account": the channel comes back.
