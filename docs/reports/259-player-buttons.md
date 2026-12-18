# 259 Player controls: one gear menu in every mode, shortcuts per mode, chapters beside the video

## 1. Summary
The gear (Settings) menu was only in the small portrait player, so in fullscreen and on desktop Repeat, Autoplay, Volume boost and Caption style could not be reached. The gear is now in every mode (portrait top bar; bottom row of fullscreen and the desktop window) and holds the complete list in one order. The bottom row keeps only the most used: mute (+ volume on desktop), Autoplay, Comments (phone fullscreen), Captions, Speed, Quality, Gear, Fullscreen. Cast, Audio track and Sleep timer are gear-only. In fullscreen, Chapters open as a side panel like Description and Comments, and the description panel has Save and Share.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| New `PlayerReachabilityUiTest`: fullscreen, desktop window and portrait each have their shortcut buttons, no cast/audio/sleep button, and the gear lists quality, speed, autoplay, repeat, sleep, captions, stats | pass | running (desktop UI tests) |
| `PlayerPolishTest` (utility button sizes, now with Autoplay and Gear in the list) | pass | running |
| Full `:shared:jvmTest :desktopApp:test`, `:androidApp:compileDebugKotlin` | pass (BUILD SUCCESSFUL, 6m41s) | running / compile |
| Fullscreen side panel for chapters, Save/Share in the description panel, on the phone | not tested | compile-only (Android runtime) |
| Cast row shown only with a cast host; Audio track row only with several tracks; Boost only where supported | by reading | not exercised (test fixture has none) |

## 3. Files created/changed
- `ui/player/PlayerView.kt`: `autoplayButton`; bottom row (`menuButtons`) reduced; portrait top bar loses Cast; Settings menu rewritten (Quality, Speed, Autoplay, Repeat, Sleep, Captions (greyed when none), Caption style, Audio, Boost, Cast, Stats), rows tagged `player.settings.*`.
- `ui/screens/VideoScreen.kt`: fullscreen branch gets `onOpenChapters`, autoplay and repeat (they were not passed in fullscreen at all, so they were hidden); panel kind generalised (description / comments / chapters); `chaptersPanel` and autoplay moved above the fullscreen branch; Save and Share chips (`video.fs.save`, `video.fs.share`) above the description and their sheets rendered in fullscreen.
- Tests: `PlayerReachabilityUiTest.kt` (new), `PlayerPolishTest.kt` (tag list).
- `docs/TODO.md`: T72 (cast does not work), T73 (touchpad sideways scroll).

## 4. Decisions the spec didn't dictate
- Layout and gear order as agreed in the plan. Mute stays out of the gear (portrait uses the hardware keys).
- Like and Download are not in the fullscreen description panel (Download's start logic is tied to the split button; Like to the page's rating state). Save and Share are.
- Captions stays in the gear, greyed with "None for this video".

## 5. Known issues / unverified assumptions
- Fullscreen chapters panel closes instantly rather than sliding out vertically (the panel's own exit animation is clipped by the side-panel width animation).
- Autoplay/repeat in fullscreen depend on the same setting/queue state as the page; not exercised in a test beyond the buttons existing.
- A temporary `SCROLLDBG` println remains in `HScrollRow.kt` for T73.

## 6. Manual test checklist
1. Phone portrait: top bar is Minimise, CC, gear; the gear lists everything (scrolls); no Cast button.
2. Phone landscape fullscreen: bottom row is mute, Autoplay, Comments, CC, Speed, Quality, gear, fullscreen exit; all fit. Gear reaches Repeat, Sleep, Caption style, Boost, Stats.
3. Tap the chapter pill in fullscreen: chapters open beside the video; tap a chapter seeks; swipe right to close.
4. Tap the title in fullscreen: description with Save and Share on top; both open their sheets.
5. Desktop window and fullscreen: Autoplay toggle, Speed, Quality, gear in the bottom row; gear lists the same rows.
