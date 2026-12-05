# 231 · Todo: members-only filter, mark as watched, dependency versions

## Summary
Three new items in `docs/TODO.md`: T58 (fix), T59 (feature), T60 (fix). The owner's report about members-only videos was checked
first. The Home filter is applied to every list, but the subscription feed has no members-only information: it comes from the
channel RSS feed, and the `FeedItem` cache has no column for the flag. Newer NewPipeExtractor and yt-dlp releases were confirmed.
No code was changed.

## Verification
| Check | Result | How |
|---|---|---|
| Hide-members step runs on Home main list, YouTube groups, shelves | yes (`rememberFiltered` / `standardFeedPipeline` on each) | code reading |
| Subscription feed source sets `isMembersOnly` | no: `recentUploads` uses RSS first (`NewPipeExtractor.kt:397`), and `RssFeed.kt` has no such field | code reading |
| `FeedItem` cache keeps the flag | no column for it (`FeedItem.sq`) | code reading |
| The RSS feed lists members-only uploads | not measured (assumed, from the owner's report) | - |
| Newest NewPipeExtractor | v0.27.1 (2026-11-10); pinned v0.26.5 | GitHub release API, run 2026-12-05 |
| Newest yt-dlp | 2026.11.23 (2026-11-23); verified 2026.10.26 | GitHub release API, run 2026-12-05 |

## Files created/changed
- `docs/TODO.md`: T58, T59, T60 added, overview updated, next number T61.
- `docs/reports/231-todo-members-watched-versions.md` (this report).

## Decisions the spec didn't dictate
- The version updates went in as a todo item (T60), not done now: v0.27 is a minor version and may change the API.
- Super Productivity: one short Inbox task for each of T58, T59, T60.

## Known issues / unverified assumptions
- Not checked with a real members-only video: whether YouTube's own Home groups get the badge (the innertube lockup check).
- T59 leaves one question open: should sending to YouTube follow the "Tell YouTube what you watch" setting?

## Manual test checklist
1. In Super Productivity, move the three new Inbox tasks (T58, T59, T60) into the Vela project.
2. Optional, to support T58: on the Subscriptions page, note one members-only video that shows with the setting on, and the channel it belongs to.
