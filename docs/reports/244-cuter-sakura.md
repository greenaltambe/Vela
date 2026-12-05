# 244 · A cuter Sakura pink

## 1. Summary
The owner wanted the Sakura theme cuter and chose "colours only" (no layout or decoration). Before, the page was almost white (5 % pink) and the accent a
muted rose. Now:
- **Light:** a blush page with clearly pink cards, a raspberry-rose accent, bubblegum containers, orchid for the selected tab, and mint as the third accent.
- **Dark:** the page and cards are plum, not grey, with candy-pink accents.

## 2. Verification
| Check | Result | How |
|---|---|---|
| Every text/background pair in light, dark and AMOLED at 4.5:1 or more (`RedSchemeContrastTest`, all palettes) | passes | run |
| Values tuned before writing: the rose accent on the pinkest card 4.80:1, white on the accent 6.31:1, secondary text on the pinkest card 5.01:1 | measured | run (a scratch script with the test's formula, kept in the scratchpad) |
| Look of Home (light, dark), Settings and the video page at 1280×800 | checked by eye; the first dark render had a heavy violet selected tab, so secondary was changed to orchid and rendered again | run (a scratch render test, deleted) |
| Other theme tests (AMOLED, media accent, look settings, source scan) | pass | run |
| All suites: shared jvm 981, shared Android host 683, desktop 352 | all pass | run |
| Android | not run | compile-only |

## 3. Files created/changed
- `shared/.../ui/theme/Palettes.kt`: new Sakura values; `Spec.lightSurfaceTint`, a factor for how pink the light theme's surfaces are (1 for every other palette, 2.6 for Sakura).
- `CHANGELOG.md` (Unreleased, Changed).

## 4. Decisions the spec didn't dictate
- **The accent is darker than the preview's #D6457F:** that pink fails 4.5:1 as text on the pinker cards and under white text (4.18:1). #AD2C66 is the lightest rose that passes everywhere.
- **The secondary is orchid, not lilac:** Material uses it for the selected nav tab and selected chips. Lilac looked out of place there, a heavy violet in the dark theme.
- **Peach dropped:** a scheme has three accent roles (rose, orchid, mint). The peach in the preview had no role left.
- **The surface factor applies to light only:** the dark theme gets its plum from a deeper tint (`darkTint`) at the usual strength.

## 5. Known issues / unverified assumptions
- Thumbnail placeholders (before an image loads) are now pink rather than near-white in light Sakura.
- The look was judged at one window size on desktop; Android is compile-only.

## 6. Manual test checklist
1. Settings > Customize Vela > Color scheme > Sakura pink, light theme: the page is blush and the cards are a clearer pink; buttons are raspberry rose.
2. The selected tab in the nav bar is orchid; "Sign in" and "Save" are rose.
3. Switch to Dark: the page is plum, the accents candy pink, and the selected tab a dark orchid.
4. Turn on "Pure black in dark theme": the page is black, and text stays readable.
5. Android: steps 1 and 3.
