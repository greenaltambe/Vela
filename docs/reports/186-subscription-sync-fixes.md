# 186 Subscriptions reach YouTube; waiting changes are kept

## 1. Summary
The channel page, the search channel card and the channel list now send subscribe and unsubscribe to YouTube, through the same code as the video page (T29).
Changes held back by the hourly limit (subscriptions and ratings) are stored in the database and sent after a restart. Offline tests pass; nothing was sent to a real YouTube account.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `./gradlew allTests test :androidApp:compileDebugKotlin` | pass: desktop 279, innertube-auth 182, shared 889 JVM and 609 Android host, 0 failures | running |
| Android app | compiles; unit tests pass (42) | compile-only for Android-runtime |
| Channel list unsubscribes on the account; a refusal puts it back | pass (`SubscribeEverywhereUiTest`) | running (desktop test harness, fake account) |
| Channel page subscribes and unsubscribes on the account | pass | running (same) |
| Video page as before (`AccountActionsUiTest`) | pass | running (same) |
| Search channel card | uses the same action, no test of its own | compile-only |
| Waiting change survives a restart and is sent once; kept while incognito or offline; dropped and reported after 5 refusals; sent for its own account; replaced by a newer change; cleared with the account | pass (`PendingWritesTest`, 7 tests) | running (fake network) |
| Database migration to version 14 | pass (`JvmDatabaseFactoryTest`) | running |
| "Sync from your account" skips channels waiting to be unsubscribed | the list it skips is tested; the sync call itself is not | partly running |

## 3. Files created/changed
- New: `sqldelight/.../PendingAccountWrite.sq`, `13.sqm`, `auth/PendingWrites.kt`, `ui/screens/SubscriptionChange.kt`, `PendingWritesTest.kt`, `SubscribeEverywhereUiTest.kt`
- Account: `auth/Accounts.kt`, `InnertubeAccountActions.kt`, `InnertubeAccountSync.kt`, `main.kt` (desktop), `PlaybackRuntime.kt`
- UI: `AppShell.kt`, `VideoScreen.kt`, `ChannelScreen.kt`, `SearchScreen.kt`, `SubscriptionsScreen.kt`
- Other: `JvmDatabaseFactoryTest.kt`, `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- No new setting: signed in, a subscribe button changes YouTube. The local profile keeps device-only subscriptions.
- The queue also holds ratings: they were lost the same way.
- A table of its own, left out of backups and Sync, so a change is never sent twice from two devices.
- No connection, a rate limit or a block never counts towards giving up; other refusals do, 5 times, about a minute apart. A given-up change stays as it is on the device and a message says so.
- A waiting change is sent for the account it was made on, and waits while that account is signed out or incognito is on.
- While incognito a subscribe button changes the device only (as the video page did) and now says so. It is not sent later.
- A channel whose id is not a `UC...` id changes the device only, with a message, instead of failing on YouTube.
- An account's write is finished even if the page is left at once.
- Removing an account now also clears its removals from Continue watching (report 183).
- Not done: removing channels in Vela that were unsubscribed on YouTube (T30): it deletes local data.

## 5. Known issues / unverified assumptions
- Not tried against a real account or in the running app.
- Channels already out of step stay so: one unsubscribed only in Vela before this change is still subscribed on YouTube, and "Sync from your account" brings it back once.
- Only the hourly limit queues a change. Offline or during a cool-down, a button press is refused and put back, as before.
- Waiting changes are sent only while Vela is running.

## 6. Manual test checklist
1. Signed in, on a channel page subscribe, check YouTube; unsubscribe, check again.
2. The same from the channel card in search and from Subscriptions -> channel list -> Unsubscribe.
3. Offline, unsubscribe from the list: a message appears and the channel stays.
4. Set "Account writes per hour" to 1, make two changes (the second says it will be sent later), close Vela, reopen after the shown time: YouTube has the second one within a minute.
5. With such a change waiting, press "Sync from your account": the channel does not come back.
6. In incognito, unsubscribe: the message says this device only.
7. Upgrade over the installed version: history, playlists and subscriptions are all there.
