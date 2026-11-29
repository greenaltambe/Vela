# 210 Change what a YouTube custom feed shows (T42)

## 1. Summary
A custom feed's "Edit" now has "Change what it shows": the feed's description is read, edited and sent back, and YouTube picks its videos again.
Run through the app's account code on the test account (chess videos became pasta videos). Offline tests, the Android build and lint pass. T41 and T14 were removed from the to-do list, as asked.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| A feed's page: its form holds the current description and names the feed; the answer to a new one renames the chip | seen | running (live probe, test account) |
| Probe, chess to pasta, first page by title | before: chess in 9 of 24, pasta 0; after, three reads: pasta in 15-18 of 24, chess 0; name changed | running (live) |
| Create, read description, change, rename, delete through `InnertubeAccountActions` | all Ok; description read back as sent; changed feed: pasta in 20 of 24, chess 0; the earlier feed untouched | running (live) |
| Times in that run | read description 5-6 s; change 9.6 s; Home showed the change and the rename on the second read (4.6 s), not at 1.2-1.3 s | running (live) |
| Reading writes nothing; a form not naming the feed is never sent to; an unconfirmed answer fails | pass | running (`CustomFeedTest`) |
| The screen: held description offered, Update off until changed, new name takes the chip's place | pass | running (desktop test harness, fake account) |
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` | 2366 tests, 0 failures | running |
| The screen with a real account; Android | not run | compile-only |

## 3. Files created/changed
- `innertube-auth`: `InnertubeAccountActions.kt`, `InnertubeParsers.kt`, `InnertubeClient.kt` (comment), `CustomFeedTest.kt`, `LiveCustomFeedWritesTest.kt`
- `shared`: `auth/Accounts.kt`, `YouTubeFeedsUi.kt`, `HomeScreen.kt`
- `desktopApp`: `YouTubeFeedsUiTest.kt`
- `CHANGELOG.md`, `docs/TODO.md` (T42 to confirm; T41 and T14 removed)

## 4. Decisions the spec didn't dictate
- The whole description is edited and replaced, as YouTube's form holds it.
- It is read only when "Change what it shows" is opened.
- The description is only sent to a form that names that feed, so no other feed is changed and none is made by accident.
- YouTube's suggested additions ("Under 15 minutes long") are not shown.
- An open feed is reloaded after the change.

## 5. Known issues / unverified assumptions
- YouTube may rename the feed on a change, also over a name you gave it; Vela says so on the screen but cannot prevent it.
- Home can be a few seconds behind; if it still is after four reads, pull to refresh.
- A description YouTube refuses was not tried.
- The live runs made and removed 2 throwaway feeds (7 writes).

## 6. Manual test checklist (signed in)
1. Open a custom feed > Edit > Change what it shows: after a few seconds its description appears. "Update" is off.
2. Change the text, Update: the feed reloads with matching videos, perhaps under a new name; youtube.com agrees.
3. Cancel while the description is loading, and after editing: nothing changes.
