# 239 · Description links as YouTube has them

## 1. Summary
The owner found the description's clickable parts hacky. I first measured what YouTube's descriptions hold: YouTube's own `next` response for 26
videos, counting every link in `attributedDescription`, plus the YouTube Help pages and NewPipe's description code. Three behaviour bugs came out of it:
- A video chip (it carries `t=0`) sought the current video to 0 instead of opening the linked video.
- A link to another video at a time sought the current video.
- "0:00" comes without a time, so Vela reopened the same video instead of seeking.

Hashtags went to the browser. Links now follow what they point at, are drawn as YouTube draws them, and the same parser serves descriptions,
comments, posts and the channel's About text.

## 2. Verification
| Check | Result | How |
|---|---|---|
| What descriptions hold: 275 timestamps, 260 external links, 42 hashtags, 45 channel chips, 18 video chips (with `t=0`), 2 links to another video's moment, 40+ social chips; "0:00" arrives without `startTimeSeconds`; links blue #3EA6FF (dark) / #065FD4 (light), not underlined | measured | run (innertube `next`, WEB client, 26 videos from 5 searches, 2026-12-05) |
| Parser: 0:00 seeks, a video chip with t=0 opens that video, another video at a time opens there, hashtags, channels, playlists, social chips, YouTube's link text kept, YouTube links never social chips, bold / italic / strike, plain-text hashtags and handles (not e-mails or "#2024"), no timestamps without a player, percent-escaped hashtags | 11 of 11 pass | run (`DescriptionLinksTest`) |
| Existing parser, timestamp, social and YouTube link tests (hashtag expectation changed on purpose) | pass | run |
| Clicking in the real panel: "0:00" seeks to 0 and stays; a video chip opens that video; a hashtag opens the search for "#rust"; nothing goes to the browser | 3 of 3 pass | run (`DescriptionKindsUiTest`, desktop) |
| Channel and social links still open in Vela / the system | 3 of 3 pass | run (`DescriptionLinkUiTest`) |
| All suites: shared jvm 978, shared Android host 682, desktop 343, androidApp 47 (Android main compiles) | all pass | run |
| That the old code failed the chip case | not run against the old code | by reading: the old `timestampSeconds` took any watch link with `t` as a timestamp |
| How chips look on a phone | not run | compile-only |

## 3. Files created/changed
- `shared/.../library/DescriptionText.kt`: rewritten. Kinds: Text (bold, italic, strike), Time, Link, SocialProfile, Channel, Video, Playlist, Hashtag. A small tag scanner replaces the regex passes.
- `shared/.../library/YoutubeLink.kt`: `YoutubeLink.Hashtag`; `ui/nav/Navigator.kt` opens it as `Route.Search("#tag")`.
- `shared/.../ui/theme/YoutubeLinkColors.kt` (new): YouTube's link blue, a brand colour.
- `shared/.../ui/screens/LinkedText.kt`: rewritten as `richText` with `LinkLook` (YouTube's colours) and `LinkedText`, a `Text` that draws rounded chip backgrounds.
- Callers: `DescriptionSheet.kt` (passes the video's id), `CommentsSheet.kt`, `ChannelScreen.kt` (posts and About: no timestamps).
- Tests: `DescriptionLinksTest.kt` (new), `desktopApp/.../DescriptionKindsUiTest.kt` (new), `DescriptionTextTest.kt`, `TimestampsTest.kt`, `SocialLinksTest.kt`, `YoutubeLinkTest.kt`.
- Docs: `docs/TODO.md` (T66), `CHANGELOG.md`.

## 4. Decisions the spec didn't dictate
- **Owner's choices:** a hashtag opens Vela's search for "#tag"; the look is YouTube's; the handling covers descriptions, comments, posts and About.
- **Which video a link is about.**
  - The description panel knows the video. A link to it seeks; a link to any other video opens that video, at its time if it has one.
  - In comments the id is not passed. A link with a time whose text is just a timestamp ("1:23") seeks; anything else opens the video. YouTube's
    comment timestamps are of this shape.
  - In posts and About there is no player, so a bare "1:23" is text and every video link opens the video.
- **Chips only in descriptions.**
  - In the description, videos, channels and playlists are chips with the YouTube icon (" • title" for videos and playlists, " / @handle" for
    channels), and social profiles are chips with the network's icon.
  - In comments and posts they are blue text, as on YouTube.
  - A chip is drawn as a rounded background per line behind its text, and its text does not break inside.
- **Link text:** YouTube's own text is shown, also when YouTube cut it with "..." (before, Vela showed a tidied address instead). A bare address
  shows as typed.
- **Plain text** (the yt-dlp tier, and comments) is searched for "#tag" (at least one letter, so "#1" is not a tag) and "@handle" (3 to 30
  characters, not inside an e-mail address).
- A youtube.com address that is not a video, channel, playlist or hashtag (Trending, say) is an ordinary link, never a "YouTube" social chip.

## 5. Known issues / unverified assumptions
- **Not added:**
  - Snapchat and Tumblr icons (measured once each; they show as ordinary links).
  - The channel's own picture in channel chips (YouTube shows its icon there too in the web description; fetching avatars per mention would cost requests).
- **Not in Vela yet:** the structured parts below a description that YouTube adds (info cards, people mentioned, products, music credits) are
  not text links. They were counted (info cards on 25 of 26 videos, people on 7, products on 9) and left for later.
- **Comments:** a comment from NewPipe whose link to another video has a timestamp as its text would seek the current video. This is the same
  guess as before, now only for that shape.
- **Shorts:** links in Shorts descriptions are not clickable on YouTube (Help 13748639). Vela's Shorts description keeps them clickable.
- **Hashtag search:** a search for "#tag" finds videos using the tag, but not exactly YouTube's hashtag page.

## 6. Manual test checklist
1. Open youtube.com/watch?v=uXuQF_PPg5U in Vela, then Description: the video links are grey chips with the YouTube icon and the title. Tapping one
   opens that video; the one you were watching does not jump to 0:00.
2. Same panel: the "@" channel chips open the channel in Vela.
3. qzK2hSTWCZU: social links are chips with the network's icon and open the app or site. Hashtags are blue; tapping one opens Vela's search for it.
4. A video with chapters: "0:00" seeks to the start, other timestamps seek there, and the panel closes.
5. External links show YouTube's text (cut with "...") in blue without underline, and open the browser.
6. Comments: a "1:23" seeks; an @mention is blue and opens the channel.
7. A channel's community post with a link to a video: it opens the video; a "1:23" in a post is plain text.
8. Light theme: links are the darker blue, and the chips are visible.
9. Android: 1 to 4.
