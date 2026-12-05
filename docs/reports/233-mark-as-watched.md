# 233 · Mark as watched (T59)

## 1. Summary
Every video's menu (⋮, the same menu on desktop and Android) has "Mark as watched". It adds a watch that ends at the end to this device's
history at once, so Hide watched, the watched bar and Continue watching treat the video as seen. Undo takes back only that watch. When signed in,
Vela also tells YouTube the video was watched, using the same pings as YouTube's own player (playback, then a final watch-time ping covering the
whole video). This is sent 6 s later, after the Undo toast has gone, because a YouTube history entry cannot be taken back from here. Not offered in incognito.

## 2. Verification
| Check | Result | How |
|---|---|---|
| History: 100 %, off Continue watching, Undo restores the earlier watch, unknown length still counts | passes | run (`LibraryRepositoriesTest`) |
| Account pings: player request, then playback ping, then one final watch-time ping (`st=0`, `et`/`cmt`/`len` = length, one cpn, YouTube's own parameters kept) | 4 of 4 pass | run (`MarkWatchedTest`, fake transport) |
| Length from the player answer when the card has none | passes | run (same) |
| Signed out: nothing sent; no tracking address: a reason and no ping | passes | run (same) |
| Menu: history at once, account call only after the Undo window, none after Undo, signed out local only | 3 of 3 pass | run (`MarkWatchedUiTest`, desktop) |
| All suites after the change | see report 232 (all pass) | run |
| YouTube really adds the video to the account's history | not measured | needs a real account |
| Android | not run | compile-only |

## 3. Files created/changed
- `shared/.../auth/Accounts.kt`: `AccountActions.markWatched` (default: not available).
- `innertube-auth/.../InnertubeAccountActions.kt`: `markWatched`, `markWatchedPings`; `InnertubeClient.kt`: `ping`.
- `shared/.../data/LibraryRepositories.kt`: `HistoryLibrary.markWatched`.
- `shared/.../ui/screens/Common.kt`: the menu item and `markAsWatched`.
- Tests: `innertube-auth/.../MarkWatchedTest.kt`, `desktopApp/.../MarkWatchedUiTest.kt`, `shared/.../LibraryRepositoriesTest.kt`.

## 4. Decisions the spec didn't dictate
- The YouTube part does not follow "Tell YouTube what you watch" (`account.reportActivity`, off by default). Choosing "Mark as watched" while
  signed in is an explicit request to tell the account. It still needs a signed-in, verified profile, and incognito never offers the item.
- Undo is local only, so the account is told after the toast ends (6 s, one second past its 5 s).
- The watch-time ping claims the whole video was played (`rt` = the length). A shorter claim might not count as watched; whether YouTube checks
  `rt` against the real time between pings is not known.
- The item is in the ⋮ menu. Video cards have no separate right-click menu; that menu is the one both platforms use.

## 5. Known issues / unverified assumptions
- Not tried against YouTube: whether a viewing that "lasts" a few milliseconds is added to the account's history. If it is not, the ping needs a delay or a different shape.
- Lists already on screen (Home with Hide watched) update the next time they are filtered, not at once.
- "Mark as unwatched" is not built.

## 6. Manual test checklist
1. Signed in, choose ⋮ > Mark as watched on a Home video you have not watched. The toast says "Marked as watched, also on YouTube".
2. Wait 10 s, then open youtube.com > History in a browser: the video is there.
3. Do 1 again on another video and press Undo: after 10 s it is not in YouTube's history, and Vela's History does not list it.
4. Signed out: the toast says "Marked as watched"; the video shows the full watched bar and leaves Continue watching.
5. Android: the same from a card's ⋮ menu.
