# 250 · Notifications: what the bell levels do, and a real Personalized when signed in

## 1. Summary
- **What was wrong:** the bell levels were stored only on this device and never sent to or read from YouTube. "Personalized" meant "a row in Notifications for every new upload, no system notification", whether you were signed in or not. That is why it listed every channel's uploads in the app but never reached the system tray. It was also the default for every channel, including channels synced from YouTube, because YouTube's bell was never imported.
- **New behaviour, signed in (not incognito):** Personalized is YouTube's own selection. At each feed refresh (in the app, and every 3 h in the background on Android) Vela reads the account's notification inbox. A new upload from a Personalized channel gets a row and a system notification only if YouTube put it in the inbox; otherwise nothing. YouTube sometimes adds a pick after Vela has already seen the upload; that is announced at the next refresh, once.
- **Bells are now the same as YouTube's:**
  - Changing a bell in Vela changes it on YouTube. If the hourly write limit is used up, the change is queued.
  - The subscription sync imports YouTube's bell for each channel, except one whose change from Vela is still waiting to be sent.
  - Setting every channel at once first asks, because each channel is one account write and the limit is 10 an hour.
- **New behaviour, signed out (or incognito):** Personalized is shown as **In app only**: every new video gets a row in Notifications and no system notification.
- **Unchanged:** None gives nothing anywhere. All gives a row plus a system notification.
- **Every bell menu** now has one line under each choice saying what it does.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Inbox endpoint `notification/get_notification_menu` (INBOX) works with Vela's cookie sign-in | 486 ms, about 20 kB; 4 items on the test account (all community posts, 3+ weeks old, so no upload to see the shape of) | run (live probe, test account) |
| `FEchannels` shows each channel's bell: icon NOTIFICATIONS_ACTIVE=All, NOTIFICATIONS_NONE=Personalized, NOTIFICATIONS_OFF=None | 60 of 60 channels parsed (56 Personalized, 4 All) | run (live, `LiveBellTest`) |
| Bell change params are a fixed message (channel id + level code 2/1/3 + constant tail); Vela's builder reproduces YouTube's own strings | identical (all 180 menu params on the test account follow the pattern; 4 pinned in a unit test) | run (decoded live data; `NotificationParsersTest`) |
| Live round trip with Vela-built params: Personalized → None (read back None) → Personalized (read back Personalized) | pass; 2 writes, 7 reads | run (`LiveBellTest`, test account) |
| Feed logic: signed out, Personalized gives a row only; All gives row and system; None gives nothing | pass | run (`BellLevelsTest`) |
| Signed in: Personalized notifies only picked uploads (row and system); unpicked gives nothing; None stays silent even if picked | pass | run (same) |
| A pick that arrives after the upload is announced once; old picks and picks Vela has no feed entry for are ignored; inbox not read when no channel is Personalized | pass | run (same) |
| Feed tests catch it: with the inbox ignored, the 2 signed-in tests fail; source restored | fails as expected | run |
| Sync takes YouTube's bells and keeps a pending change | pass | run (`InnertubeTest.theBellsSetOnYouTubeAreTakenExceptOneWaitingToBeSent`) |
| `setBell` is one WRITE to `notification/modify_channel_preference` with the right params | pass | run (`InnertubeWritesTest`) |
| UI: signed out shows "In app only" and sends nothing; signed in sends the change, a refusal puts it back; the bulk change asks first and then sends each channel | pass | run (`BellUiTest`, 3 tests) |
| Full offline suites: shared jvm 991, shared Android host 688, desktop 371, innertube-auth 208; Android main compiles | all pass | run / compile-only for Android |
| System notification for a picked upload on a phone | not run | compile-only |

## 3. Files created/changed
**Account (innertube-auth)**
- `InnertubeParsers.kt`:
  - `SubscribedChannelInfo.bell`, `InboxItem`.
  - `bell()`, `notificationInbox()`, `bellParams()`.
- `InnertubeClient.kt`: `notificationInbox()`, `setBell()`.
- `InnertubeAccountActions.kt`: `setNotifyLevel` (queueable, key `bell:<channel>`).
- `InnertubeAccountReads.kt`: `notificationInbox()` (video ids).
- `InnertubeAccountSync.kt`: imports the bell levels.

**Shared**
- `auth/Accounts.kt`: `AccountActions.setNotifyLevel` and `AccountReads.notificationInbox` (both with defaults).
- `auth/PendingWrites.kt`: `BELL`, `bellsPending()`.
- `feed/FeedService.kt`: `personalPicks` and the level logic above.
- `AppServices.kt`: passes the active account's inbox (never in incognito).
- `ui/screens/ChannelBell.kt`:
  - `personalizedIsReal()`, `shownLabel()`, `explanation()`, `changeBell()`.
  - Both bell menus use them.
- `ui/screens/SubscriptionsScreen.kt`: labels, the explanation text, and the bulk change with a confirmation when signed in.

**Android**
- `playback/FeedRefreshWorker.kt`: the background check reads the inbox (not in incognito, and only for the active account).

**Tests**
- New: `innertube-auth/src/test/.../NotificationParsersTest.kt`, `innertube-auth/src/liveTest/.../LiveBellTest.kt`, `shared/src/jvmTest/.../BellLevelsTest.kt`, `desktopApp/src/test/.../BellUiTest.kt`.
- Extended: `InnertubeTest`, `InnertubeWritesTest`.

## 4. Decisions the spec didn't dictate
- **Personalized signed in means YouTube's picks only.** An unpicked upload gives no row either, so Personalized stays quieter than All, as on YouTube. YouTube's inbox decides, not a guess made by Vela.
- **Uploads only.** Inbox entries without a video (community posts, comment replies) are not shown. Vela's Notifications are about uploads.
- **Picks are matched against Vela's own feed.** That feed gives the channel, the upload time and the blocklist check. A pick Vela does not have yet waits for a later refresh, while it is still under 3 days old.
- **The inbox is read only when some channel is on Personalized**, once per refresh. It has no patience, so a used-up browse budget skips it for that refresh instead of holding up the feed.
- **Bell tokens are built by Vela, not fetched.** Fetching would mean a 1 MB channel page or the full subscriptions listing per change. The live round trip shows the built tokens are accepted.
- **Signed out, the stored level stays PERSONALIZED.** It is only shown as "In app only", so signing in later gives YouTube's behaviour without converting anything.
- **Bulk change signed in:** each channel is one write through the normal queue. With 10 writes an hour, many channels take hours, and the dialog says so with the numbers.

## 5. Known issues / unverified assumptions
- **Not verified with a real upload:** the inbox entry shape for an upload is assumed to be `watchEndpoint.videoId` (or `reelWatchEndpoint` for a Short, or `?v=` in the URL). The test account's inbox only had posts.
- **The test account's inbox is nearly empty** (4 posts in 4 weeks, with 56 channels on Personalized and 4 on All). YouTube's Personalized can be very quiet, so seeing few notifications is expected, not a fault.
- **A cleared row can come back:** if you clear Notifications, a picked upload under 3 days old that is still in the inbox is announced again at the next refresh.
- **Bulk changes and the write budget:** a large signed-in bulk change uses the whole write budget for hours, and likes and subscriptions queue behind it. The dialog warns about this.
- **Desktop:** desktop still has no system notifications. All and picked uploads only give rows there.
- **Background check:** the background worker checks only the active account.

## 6. Manual test checklist
1. Signed out (Local): open a channel's bell. The choices are All, **In app only** and None, each with a line explaining it. Manage subscriptions shows "In app only" on the rows.
2. Signed in: the same menu shows **Personalized**, described as "Only the videos YouTube picks for you…". The bells match what youtube.com shows for the same channels after you run "Sync from account".
3. Signed in: change a channel's bell in Vela, then check the bell on youtube.com. It shows the same level, within the hour if the write limit was hit.
4. Signed in: leave a channel on Personalized. When YouTube sends you a notification for one of its uploads (it appears in youtube.com's bell), Vela shows a row and a system notification after its next refresh. Uploads YouTube does not pick produce nothing.
5. All: every new upload gives a row and a system notification. None: nothing, signed in or not.
6. Manage subscriptions → "Notifications for every channel" → All while signed in: a dialog gives the number of channels and how many hours it takes. Cancel sends nothing.
7. Incognito: the bell says "In app only", and a change says "changed on this device only".
