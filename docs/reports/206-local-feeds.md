# 206 Your own feeds on Home (T11)

## 1. Summary
"New feed" in Home's chip row makes a feed from search words, channels to include or leave out, length, age, live only and hide watched; feeds can be edited, moved and deleted (with Undo).
They work signed out, are carried by backup and Sync, and are hidden in incognito. Offline tests, the Android build and lint pass; real search results give the rules what they need.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (third run; the first two stopped on a compile error and two faulty new tests) | 2352 tests, 0 failures | running |
| Each rule, undated or unmeasured videos, the stored list, merging of sources, failed search, incognito asks nothing | pass | running (`LocalFeedsTest`, fake sources) |
| A feed, its change and its deletion reach a second device | pass | running (`SyncServiceTest`, local folder) |
| Make, open, leave, edit to match nothing, delete; incognito hides | pass | running (desktop test harness; screenshots looked at) |
| Real searches (`LiveLocalFeedRulesTest`, 4 words, 2 pages each, 158 videos) | length known for 157, date for 158 | running (live) |
| Picking channels in the sheet, "Earlier"/"Later", a real feed in the app, Android | not tested | compile-only |

What rules let through in those searches:

| Word | Videos | 20 min or more | Within 1 day | 7 days | 30 days | 1 year |
|---|---|---|---|---|---|---|
| chess | 40 | 19 | 10 | 32 | 35 | 37 |
| kotlin | 39 | 23 | 0 | 0 | 1 | 11 |
| football highlights | 40 | 4 | 9 | 30 | 39 | 39 |
| lofi music | 39 | 36 | 1 | 3 | 4 | 16 |

## 3. Files created/changed
- New, shared: `feed/LocalFeeds.kt`, `feed/LocalFeedSource.kt`, `ui/screens/LocalFeedsUi.kt`
- Changed: `AppServices.kt`, `HomeScreen.kt`, `HomeShelvesUi.kt`, `HomeFeedStore.kt`, `SubscriptionGroupsUi.kt`, `SyncDomains.kt`, `SyncService.kt`, `SettingCopy.kt`
- Tests: `LocalFeedsTest.kt`, `LocalFeedsUiTest.kt`, `LiveLocalFeedRulesTest.kt` (new), `SyncServiceTest.kt`
- `CHANGELOG.md`, `docs/TODO.md` (T11 to confirm; the sentence-to-rules idea is now T41)

## 4. Decisions the spec didn't dictate
- Stored per account as a settings row, like groups. Sync carries them under "Subscriptions and groups", matched by name; their order is not synced. The row scrolls, so no limit on the number.
- Sources: a search per word (up to 5, two pages), the chosen channels' newest videos (up to 10, when there are no words), subscription uploads, and history for feeds about words or channels.
- Newest first; undated (history) videos last.
- A video whose length or age is unknown fails a length or age rule. Shorts are left out.
- Words match when any one of them does; subscriptions and history match on title or channel name, ignoring accents.
- The usual feed filters and blocklist apply, and Home's Filter button narrows the feed.
- "New feed" shows signed out too; "Chips on Home" off hides the feeds; incognito hides them.

## 5. Known issues / unverified assumptions
- Search results come in YouTube's relevance order and cannot be asked for by date, so an age rule on a quiet topic can leave little or nothing (see "kotlin").
- No "load more": a feed ends with what the first load found.
- Age worded in another language ("vor 3 Tagen") is only understood when the source also gives a date.
- A device on an older version ignores synced feeds.

## 6. Manual test checklist
1. Home > New feed: a name and one or two words, Save: the chip opens with matching videos, newest first. "All" returns to Home.
2. Edit: add "At least 20 min" and "A week": the list narrows. Set something impossible: it says nothing matches and offers to change the rules.
3. A feed with only "Only channels…" (pick two): their videos appear. "Never channels…" removes one.
4. Two feeds: "Earlier" / "Later" changes their order; Delete, then Undo.
5. Restart: feeds are there. Sync two devices: they arrive. Incognito: they are gone, and return afterwards.
6. On the phone: the sheet scrolls and the keyboard does not cover Save.
