# 245 · Personalized related videos; the Shorts tab keeps your Shorts

## 1. Summary
- **Related videos** were always read without the account (`FallbackChain`: related is never an account call), so they were the same as for a signed-out
  visitor. Measured on four videos, the signed-in and anonymous lists share only 0 to 2 of about 18 videos.
  - When you are signed in, the video page and "Next" now use YouTube's suggestions for the account: the `next` call youtube.com makes when a video opens.
  - The anonymous list remains for incognito, with the new setting off, and when that read fails or the browse budget is used up.
- **Shorts tab** (owner's second question): it did ask the account first. In the owner's log of 2026-12-05 13:04 UTC, the account's browse
  budget (6 a minute) was used up, so its Shorts read was refused. `ShortsFeed` then switched to anonymous Shorts for good, and the feed is kept
  between visits to the tab. It now asks the account again a minute later.
- **Parser fix found on the way:** in the newer lockup layout the view count reads "119K" and only its label says "views", so it was dropped.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Signed-in vs anonymous related, 4 videos (throwaway test account) | signed 17/20/19/17 videos vs anonymous 20 each; shared 0, 2, 1, 0; 0.9 to 1.6 s per call; never the signed-out page; the video itself never listed | run (`LiveRelatedTest`, 2026-12-05) |
| Fields of the signed-in list after the parser fix | views, published, duration, channel, thumbnail on every entry (before the fix: views on none); watched progress on 0 to 7 entries | run (same) |
| Reading the suggestions as the account adds no watch-history entry ("Me at the zoo", history read before and 20 s after) | not listed; first entry unchanged | run (same) |
| Why the Shorts tab was anonymous: owner's `~/.local/share/vela/vela.log` | 13:04:39 `BROWSE refused decision=BUDGET` ×2, then "your account's Shorts could not be read; using YouTube's Shorts without your account"; 6 of 41 account browse calls in the log were refused for budget | read (log searched locally; no ids or titles copied) |
| Account Shorts read works now (test account) | 44 Shorts over 3 pages, no switch | run (`LiveShortsFeedTest`) |
| Parser and read: secondary column only, no playlists, not the video itself, views from the label, signed-out answer → none without signing the account out, budget used up → none at once (no wait) | 4 of 4 pass; the views case fails without the fix ("expected 119000 but was null") | run (`RelatedReadsTest`) |
| Video page: account list when signed in; anonymous when switched off, when the read fails, and in incognito (account not asked) | 4 of 4 pass | run (`PersonalRelatedUiTest`) |
| Shorts: an unreadable account is asked again after a minute with a new sequence; failing again starts another minute; a source that had nothing more is not asked again | 16 of 16 pass (3 new) | run (`ShortsSourceOrderTest`) |
| That the new Shorts tests fail on the old code | not run (the old class has no clock to inject) | by reading: the old code had no way back to an earlier source |
| All suites: shared jvm 984, shared Android host 686, desktop 356, innertube 203, androidApp 47 (Android main compiles) | all pass | run |
| Android | not run | compile-only |

## 3. Files created/changed
- `shared/.../auth/Accounts.kt`: `AccountReads.related` (default: none).
- `innertube-auth/.../InnertubeAccountReads.kt`: `related` (signed-in `next`, no waiting for the budget).
- `innertube-auth/.../InnertubeParsers.kt`: `related`; a lockup's view count is also read from its label.
- `shared/.../AppServices.kt`: `related(videoId)`, the account's list or the anonymous one.
- `shared/.../ui/screens/VideoScreen.kt`, `ui/nav/PlaybackStart.kt`: use it.
- `shared/.../core/settings/Settings.kt`: `account.personalizedRelated` (on).
- `shared/.../shorts/ShortsFeed.kt`: an unreadable source is asked again after `RETRY_AFTER_MS` (60 s).
- **Tests:**
  - `innertube-auth/.../RelatedReadsTest.kt` (new), `liveTest/.../LiveRelatedTest.kt` (new, live only).
  - `desktopApp/.../PersonalRelatedUiTest.kt` (new), `ShortsSourceOrderTest.kt` (+3).
- `CHANGELOG.md`.

## 4. Decisions the spec didn't dictate
- **Setting on by default** (the owner asked for it), on the Account safety page with the other account switches.
- **Cost:** one account browse call per video page opened, from the same budget of 6 a minute as Home and Shorts. The read never waits for the budget, so
  when Home or Shorts used it up the page shows the anonymous list at once and takes nothing they need. The page cache (one read per video) is unchanged.
- **Not personalised:** Home's "Because you watched" shelf (it reads related lists of several videos at once and would use most of the budget) and the
  NewPipe and yt-dlp tiers. "Next" from the notification uses the page's cached list, else the same choice as the page.
- **YouTube's topic chips** above the signed-in list (All, Related, For you, Watched, …) are not shown yet.
- **Shorts:** a source left because it had nothing more or kept repeating itself is not asked again (that would bring repeats). The way back starts a
  new sequence; Shorts already shown are never shown twice.

## 5. Known issues / unverified assumptions
- **Not measured on your account:** the overlap was measured on the throwaway test account. Its history is small, so your lists may differ even more.
- **Budget:** with the default of 6 calls a minute, quick browsing (Home pages, chips, Shorts pages, video pages) will sometimes give the anonymous list.
  Raising "Account browse/sync calls per minute" trades that against how much the account is used.
- **Signed-out detection:** a watch page whose answer looks signed out gives the anonymous list but does not mark the account as needing a new sign-in
  (only Home and history do that).
- Android is compile-only.

## 6. Manual test checklist
1. Signed in, open a video you would not normally watch: the related list should look like your youtube.com suggestions for it, not a generic list.
   Compare with the same video in incognito.
2. Settings > Account safety > "Personalized related videos" off: the list for a newly opened video is the generic one again.
3. Shorts tab, signed in: they should match your taste like the Home Shorts shelf. If you see generic Shorts after browsing quickly, scroll on for a
   minute; they should turn personal again (the diagnostics log notes the switch back to "your account's Shorts").
4. Related rows show view counts ("119K views").
5. Android: steps 1 and 3.
