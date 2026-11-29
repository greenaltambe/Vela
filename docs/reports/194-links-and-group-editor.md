# 194 YouTube links in comments, posts and About; group editor (T16, T17, T18)

## 1. Summary
A YouTube link in a comment, a community post or a channel's About opens inside Vela. The group editor can show only the selected channels, and its search ignores accents.
Offline tests, the Android build and lint pass; nothing was tried in the running app.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` | everything passed except one new test, which checked the wrong thing (a video opens in the player sheet) | running |
| `:desktopApp:test` after correcting it | 281 tests, 0 failures | running |
| A YouTube link in a comment opens in the app; another site goes to the system (`CommentLinkUiTest`) | pass | running (desktop harness, fake extractor) |
| Links in community posts and About | same handler, no test of their own | compile-only |
| A link with a time to the video already open seeks it | changed, not tested | compile-only |
| "Show selected only": lists members, an unticked row stays until switched off, Save visible at 360x640; screenshot looked at | pass | running (`GroupEditorSearchUiTest`) |
| Search without accents; Japanese marks kept | pass | running (`SubscriptionGroupsTest`, JVM and Android host) |
| Android device, desktop window | not run | not run |

## 3. Files created/changed
- New: `ui/screens/InAppLinks.kt`, `feed/Accents.kt` with Android and desktop parts, `CommentLinkUiTest.kt`
- Changed: `CommentsSheet.kt`, `ChannelScreen.kt`, `VideoScreen.kt`, `SubscriptionGroupsUi.kt`, `SubscriptionGroups.kt`, two tests, `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- A link opened from a post's sheet or from About closes that sheet.
- "Selected only" is a snapshot of the members at the moment it is switched on.
- Accents of Latin, Greek and Cyrillic are ignored; o with a stroke, l with a stroke and d with a stroke are mapped by hand.
- The video page restarts its start-up step when a link's time changes, so the same video seeks instead of ignoring it.

## 5. Known issues / unverified assumptions
- The same link with the same time tapped twice in a row does not seek the second time.
- Other searches in the app still treat accents as different letters.

## 6. Manual test checklist
1. Open a comment with a YouTube link: it opens in Vela, Back returns.
2. A channel's About with another YouTube channel among its links, and a community post with a video link: both open in Vela.
3. A comment linking to the same video with `&t=60`: it jumps to 1:00.
4. Edit a group, "Show selected only", untick one, tick it again, Save.
5. Type a name without its accent in the group search.
