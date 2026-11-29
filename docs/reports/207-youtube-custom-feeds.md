# 207 Create, rename and delete YouTube custom feeds (T12)

## 1. Summary
Signed in, "New feed" on Home now offers a feed on YouTube made from a description; an open custom feed has "Edit" for renaming and deleting it.
All three were run through the app's account code on the test account, which ended each run with the one feed it started with. Offline tests, the Android build and lint pass; no app screen was used with a real account.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| How YouTube asks: the feed chip's menu, the create form, and the handlers in youtube.com's script | create is a `browse` with the typed text; rename a `submit_form`; delete a `feedback` call | reading (test account answers; public script) |
| First round trip, the three requests alone | created (4.1 s), renamed, deleted; seen at once; the earlier feed untouched | running (live) |
| Second, through `InnertubeAccountActions` | created, but the next Home read did not list it; removed again | running (live) |
| Third, reading up to 6 times | create 7.9 s, listed on the first read (1.1 s after); rename 3.3 s, listed on the second (5.8 s, not at 2.3 s); delete 2.4 s, gone on the first (2.8 s) | running (live) |
| Each chip keeps only its own commands; request bodies; a changed feed is not written to; unconfirmed answers fail | pass | running (`CustomFeedTest`, fake network) |
| Make (with a refusal), rename, delete after asking, with Home answering late once after each | pass | running (desktop test harness, fake account) |
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (final run) | 2360 tests, 0 failures | running |
| The sheets and menu with a real account; Android | not run | compile-only |

## 3. Files created/changed
- `innertube-auth`: `InnertubeClient.kt`, `InnertubeParsers.kt`, `InnertubeAccountActions.kt`, `CustomFeedTest.kt` (new), `LiveCustomFeedWritesTest.kt` (new)
- `shared`: `auth/Accounts.kt`, `YouTubeFeedsUi.kt` (new), `HomeScreen.kt`, `HomeShelvesUi.kt`, `HomeFeedStore.kt`
- `desktopApp`: `YouTubeFeedsUiTest.kt` (new)
- `SavedPlaylistTest.kt`: an older test failed once on a timing race (it went on before a background read had finished); its wait now covers that
- `CHANGELOG.md`, `docs/TODO.md` (T12 to confirm; new T42)

## 4. Decisions the spec didn't dictate
- One "New feed" chip: where YouTube offers it, it asks "On YouTube" or "On this device".
- Deleting asks first and has no Undo, since YouTube offers none.
- Home is read again before a rename or delete; if the feed's id or name no longer match what was shown, nothing is written.
- Never queued: someone is waiting. They count towards the hourly account-action limit.
- After a change the chips are read up to 4 times, 2 s apart, and only taken once they show it.
- Offered only with "YouTube's chips on Home" on.

## 5. Known issues / unverified assumptions
- These are the website's own requests, not a published interface; YouTube can change them.
- YouTube limits how many feeds an account has (its delete answer names such a limit); the number, and its answer when the limit is reached or a description is refused, are unmeasured. Vela then says the feed was not made.
- Changing what an existing feed shows by describing more is not built (T42).
- One account and region.
- The live runs made and removed 3 feeds on the test account (8 writes).

## 6. Manual test checklist (signed in)
1. Home > New feed > On YouTube: describe something, Create. After some seconds the new chip opens with videos; it is also on youtube.com.
2. With it open: Edit, change the name (20 characters at most), Save: the chip is renamed, there too.
3. Edit > Delete > Delete: the chip goes, Home shows All; it is gone on youtube.com. Your other feeds are unchanged.
4. Make feeds until YouTube refuses one: note what Vela says.
5. New feed > On this device still opens the rules sheet. Signed out, "New feed" opens it directly.
