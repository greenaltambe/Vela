# 240 · Chip backgrounds, Calm Home grid, description beside the video

## 1. Summary
Three fixes from the owner's screenshots.
- **Chip backgrounds** (report 239): the rounded backgrounds were drawn a few characters off, and one landed behind a hashtag. The cause: Compose
  Desktop's layout counts an inline icon as one character, whatever its alternate text ("Instagram", 9 characters), so each icon shifted every
  later chip.
- **Calm Home:** subscription videos are now Home's grid of cards. In a wide window they were rows with a picture half the window wide.
- **Description beside the video:** with related videos hidden, a wide video page shows the description in the otherwise empty right column
  (owner's choice). There it has no handle or close button and cannot be dragged. Before that fix, a swipe "closed" it while it stayed shown,
  leaving it halfway down the column (owner's second screenshot).

## 2. Verification
| Check | Result | How |
|---|---|---|
| Cause of the chip offset: chip at string offset 118 reported on a line starting at 112, 141 at 129 (6 per "YouTube" icon, 12 after two) | measured | run (layout probe in a scratch desktop test, deleted) |
| Each of 6 chips is drawn on its own line, none on the hashtag's line | passes; fails with the old alternate text ("chip 0 on one line expected 1 but was 2") | run (`ChipPlacementUiTest`) |
| Rendered chips look right (one rounded pill per chip, hashtag plain blue) | checked by eye | run (rendered to an image, then deleted) |
| Calm Home at 1600 px: every card under 600 px wide, several on one row | passes | run (`WellbeingLimitsUiTest`) |
| Related hidden at 1400 px: the description shows in the right column, without a close button; with related shown it does not | passes | run (same) |
| Resting description: no handle, and a 400 px swipe on its header leaves it where it was | passes; with the drag left on it fails ("expected 0.0 but was 382.0") | run (`WellbeingLimitsUiTest`) |
| Description links, wellbeing, minimise morph tests | pass | run |
| All suites: shared jvm 981, shared Android host 683, desktop 349, innertube 199, androidApp 47 (Android main compiles) | all pass | run |
| Android | not run | compile-only |

## 3. Files created/changed
- `ui/screens/LinkedText.kt`: one-character alternate text for chip icons; a slightly larger gap between chips on neighbouring lines.
- `ui/screens/CalmHome.kt`: `LazyVerticalGrid` (adaptive, 280 dp) with vertical cards; the note and carousels span the row.
- `ui/screens/VideoScreen.kt`: `descriptionResting` (wide window, related hidden, empty queue) shows the description panel; comments or chapters open over it and return to it.
- `ui/screens/DescriptionSheet.kt`: `closable` parameter (no close button, no handle, no drag).
- Tests: `desktopApp/.../ChipPlacementUiTest.kt` (new), `WellbeingLimitsUiTest.kt` (+2).

## 4. Decisions the spec didn't dictate
- The icons' alternate text for screen readers is now "￼" (the object replacement character), not the network's name. The chip's text
  (" / handle") still reads; the network name is not announced.
- The description rests in the column only while the queue is empty. With a queue the column shows "Up next", as before.
- In the resting state the panel has no close button and no handle, and cannot be dragged. Its top keeps the rounded corners.

## 5. Known issues / unverified assumptions
- **Found while looking, not changed:** the horizontal video row means its thumbnail to be "36 % of the row, at most 168 dp". The modifier order
  (`fillMaxWidth(0.36f)` before `widthIn(max = 168.dp)`) makes the cap ignored, so on wide windows those rows have very large thumbnails (channel
  Videos tab, search, playlists of channels). Recorded as T68 in `docs/TODO.md`. Fixing it changes every list on desktop, so it waits for the
  owner's choice of size.
- Android is compile-only. Phones never use the two-column layout.

## 6. Manual test checklist
1. Open the Sidemen video from the screenshot, then its description: each "/ @…", Instagram and X chip has one rounded background, and
   "#sidemensunday" has none.
2. Calm Home on, in a wide window: "New from your subscriptions" is a grid of cards like Home's.
3. Hide related videos on, in a wide window: the right column shows the description. Open comments: they cover it; close them: the description is back.
4. With a queue (Play all on a playlist): the right column shows "Up next".
