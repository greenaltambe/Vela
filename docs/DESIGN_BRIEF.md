# Vela design brief

- **Who and when:** People who want to move away from Google without missing out on features. Vela respects their privacy, works with or without an account, and is their main YouTube app on both phone and desktop. They use it every day, for quick checks of new videos and for long viewing sessions.
- **Main content:** Media first. Most pages are scrolling lists and grids of videos around a player, with few forms and no dashboards. Pictures lead, and the interface stays out of their way.
- **Configuration:** Heavy, with over 100 options on 20 pages, so people can shape Vela to their taste without being overwhelmed. Good defaults mean nobody has to open the settings. The settings themselves are dense, grouped, easy to scan and searchable, and everyday screens stay simple.
- **Feeling:** Calm, dependable, personal.
- **Hard limits:** Material 3 conventions, with the same look but denser controls on desktop. One-handed use on phones: main actions within reach of the thumb. The library and downloads work offline and without an account. Touch targets of at least 48 dp, and readable text at 200% size. Smooth scrolling on low-end phones, with blur and heavy animation reduced there; Vela installs on Android 7 and later, and the slow test phone runs Android 11 or 12.

## Visual direction: Open water

Chosen on 18 December 2026. Quiet and open: plain pages, few containers, and the videos bring the colour.

| | Rule |
|---|---|
| **Seed colour** | Sail red `#B3261E`, from the Vela logo. It marks progress, live and small highlights (a lighter red, `#D93A30`, over pictures). Main buttons and selected items are near black `#1B1716`, or near white in the dark theme. |
| **Typeface** | Figtree, bundled in four weights. Bold page titles, semibold section and item titles, regular body and details, nothing under 12 sp. Scripts Figtree does not cover use the system's font. |
| **Shape** | 14 dp thumbnails, 18 dp cards, 24 dp sheets and dialogs. Buttons, chips, the search field and floating bars are pills. |
| **Surfaces** | Light: a white page. Dark: a warm near black, `#151110`. Video lists sit flat on the page, without cards. Settings are grouped in lightly tinted cards with a thin outline. The desktop side bar has the page's own color and a thin edge line, the same line as under the top bar and the chips (Greenal, 23 December 2026). Only floating parts (bottom bar, sheets, menus, toasts) have a shadow. |
| **Motion** | Short and subtle. Nothing loops outside loading, and no blur is needed. |
| **Density** | The same look everywhere. Buttons are 48 dp and rows 56 dp with touch, 40 dp and 44 dp with a mouse. |

- The other palettes and Material You (Android 12 and later) replace only the colours. Type, shape and surface rules stay.
- Text contrast is at least 4.5:1 in every palette, light, dark and pure black. A test checks it.
- On a phone the bottom bar is a floating pill with four icons without names (Home, Shorts, Subscriptions, Library) and a detached round Search button on the right. Search opens Explore with a search field above it. The full-width bar, names, and Downloads or nothing as the detached button are options.
- The open page is marked by a soft tint in the floating bar, a near-black pill in the full-width bar and a tinted row in the side bar. Every page has one top bar height.
- The minimised video is a card of its own with the page visible around it, not a part of the bar. Its corners are 24 dp, so that it goes with the round bar under it, and the picture's follow them 8 dp further in (16 dp).
- Mock-ups: <https://claude.ai/artifact/FVP7H7jwutfFvZLMTrCfJt>
