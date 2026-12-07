# 247 · The video page's comment preview shows plain text, not HTML

## 1. Summary
- The comments card on the video page showed the top comment's raw text. When the comments come from NewPipe's own reader (the fallback),
  that text is light HTML, so the card showed `&quot;…&quot;<br><br>…` literally.
- The comments sheet was fine because it parses that HTML (`parseDescription`); the card did not.
- The card now runs the text through `plainDescription` (the same cleanup the description teaser uses): tags go, `<br>` becomes a line break, entities decode.
- The unused `CommentItem` in `Components.kt` had the same raw `Text` and got the same fix, so it cannot come back if it is used again.

## 2. Verification
| Check | Result | How |
|---|---|---|
| The screenshot's comment (`&quot;why am i so bad at this?&quot;<br><br>idk man…`) becomes `"why am i so bad at this?"`, a blank line, then the rest | pass | run (`DescriptionTextTest.aCommentPreviewDecodesQuotesAndBreaks`; 8 of 8 in the class pass) |
| Android main compiles | pass | compile-only (`:androidApp:compileDebugKotlin`) |
| The card on a phone | not run | compile-only (the agent cannot run the Android app) |

## 3. Files created/changed
**UI**
- `shared/.../ui/screens/VideoScreen.kt`: the comments card's preview text goes through `plainDescription` (remembered per comment).
- `shared/.../ui/components/Components.kt`: `CommentItem` text goes through `plainDescription`.

**Tests**
- `shared/src/commonTest/.../extractor/DescriptionTextTest.kt`: one test with the comment from the screenshot.

## 4. Decisions the spec didn't dictate
- Fixed at display rather than in the extractor mapping (`ItemMapping.toComment`): the sheet relies on the HTML for bold, italics, strikes and
  link targets, so stripping it at the source would lose those there.
- Blank lines are collapsed in the card only, so a two-line preview never spends a line on a gap; the sheet keeps them.
- The preview stays plain (no links or bold): it is two lines on a card whose tap opens the sheet.

## 5. Known issues / unverified assumptions
- Assumes the bad text came from NewPipe's fallback reader (the app's own parser returns plain text); either way the cleanup leaves plain text unchanged.

## 6. Manual test checklist
1. Open the video from the screenshot (jacksepticeye, "Why am I so bad at this!?") on the phone.
2. The Comments card shows `"why am i so bad at this?"` (real quotes) on line one and `idk man, sounds like a krill issue` on line two; no `<br>` or `&quot;`.
3. Tap the card: the sheet shows the same comment as before (unchanged).
4. Open a video whose top comment has a link or a timestamp: the card shows readable text, no tags.
