# 193 Emoji drawn as outlines on Linux (T07)

## 1. Summary
Cause found and reproduced: for characters the app's font lacks, the system picks a text font with black and white versions (DejaVu Sans in the Flatpak) before the colour emoji font.
Emoji in text that comes from YouTube are now drawn with the colour emoji font by name, on Linux only.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Before, inside the Flatpak: older faces, hearts, ticks, warning sign | outlines; newer emoji in colour | running (temporary rendering test, image looked at) |
| Fallback font chosen there | DejaVu Sans for U+1F600, U+2764, U+2714, U+263A, U+2600 | running |
| Emoji locale on the text | no change | running |
| A fontconfig rule preferring the emoji font | emoji in colour but wide spaces and changed digits; the other form turned all text into boxes. Dropped | running |
| With the new helper, inside the Flatpak | all sample emoji in colour; (C), (R), clubs, plain heart and tick, digits, Japanese and links as before | running (temporary test, image looked at) |
| On the development machine outside the Flatpak, before the fix | only U+263A was an outline | running |
| `allTests test :androidApp:assembleDebug :androidApp:lintDebug` (`ColorEmojiTest` 5) | pass | running |
| The real app window; Windows; the .deb, .rpm and archive builds | not run | not run |

## 3. Files created/changed
- New: `ui/components/ColorEmoji.kt` with an Android and a desktop part, `ColorEmojiTest.kt`
- Applied in: `Carousel`, `ChannelStrip`, `Components`, `MediaRow`, `PlaylistHeader`, `FloatingPip`, `PlayerControls`, `ChannelScreen`, `ChatPanelUi`, `DescriptionSheet`, `LinkedText`, `NotificationsScreen`, `SearchScreen`, `SearchParts`, `ShortsScreen`, `SubscriptionsScreen`, `VideoScreen`
- `CHANGELOG.md`, `docs/TODO.md`

## 4. Decisions the spec didn't dictate
- By Unicode's rules: a heart or tick without the emoji marker stays a text symbol.
- Android unchanged; Windows left alone (not looked into).
- The temporary rendering tests were deleted.

## 5. Known issues / unverified assumptions
- Places not covered stay as before: text fields (typing in search), playlist and group names you type yourself, desktop tab titles, system notifications.
- New YouTube text added later needs `.colorEmoji()` too.
- Without `Noto Color Emoji` installed nothing changes.
- The list of emoji ranges is written from the Unicode data as known, not generated from the file.

## 6. Manual test checklist
1. Linux: open a video with emoji in its title and comments: all in colour.
2. Community posts and live chat likewise.
3. A comment with a link and a timestamp: both still work.
