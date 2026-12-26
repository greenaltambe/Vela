# Vela guide

The one document about Vela: what it is, how it is built, how to build and release it, the bigger features, and the open work.
Features for users are in the [README](../README.md), what changed in each version is in the [changelog](../CHANGELOG.md).

**Contents**
1. [What Vela is](#1-what-vela-is)
2. [How it is built](#2-how-it-is-built)
3. [Build, run and test](#3-build-run-and-test)
4. [Release](#4-release)
5. [Features in detail](#5-features-in-detail)
6. [Open work](#6-open-work)

---

## 1. What Vela is

A YouTube client for **Android** (the main platform) and **Linux**. Windows is experimental. It is a beta: every version below 1.0.0.

Three promises shape every decision:
- **It keeps working.** If YouTube changes something or blocks an address, Vela tries another way to get the video.
- **Local first.** Subscriptions, history, playlists, downloads and settings live on the device and work without signing in. A Google account is optional.
- **Private.** Nothing about you leaves the device unless you switch it on.

Third-party clients may go against YouTube's terms. Vela is not affiliated with YouTube or Google; use it at your own risk, and sign in only with a throwaway account.

---

## 2. How it is built

### 2.1 Modules

| Module | What is in it |
|---|---|
| `shared` | Kotlin Multiplatform: models, database (SQLDelight), feeds, playback session, downloads, sync, backup, accounts, and the Compose Multiplatform screens |
| `androidApp` | Android: Media3/ExoPlayer, background work, downloads, embedded yt-dlp |
| `desktopApp` | Desktop (JVM): windows and tabs, media keys (MPRIS), packaging |
| `extractor-newpipe` | Anonymous YouTube access through NewPipeExtractor |
| `extractor-ytdlp` | The yt-dlp source |
| `innertube-auth` | Vela's own YouTube client: account reads and writes, other app clients |
| `player-mpv` | Desktop playback through libmpv |
| `net-okhttp` | HTTP |
| `sync-lan`, `sync-webdav` | Ways for Sync to reach other devices (a shared folder is the third) |
| `cast-dlna` | Casting to a TV |
| `buildSrc` | The version number |

Platforms: Android 7.0 or later (the release APK is 64-bit ARM). Linux needs libmpv (the Flatpak has it) and uses ffmpeg for downloads.

### 2.2 How playback stays reliable

Sources are tried in this order until one plays (the order is a setting; the account can never be moved earlier by it):

1. NewPipeExtractor, anonymous
2. Other YouTube app clients, anonymous (a source whose addresses YouTube would cut off is skipped)
3. yt-dlp
4. The signed-in account

- **Remember what worked.** A source that keeps failing is skipped for a while, then tried again. An answer about the video itself (age-restricted, private, for members, not in this country) is never remembered (`VideoVerdict`).
- **Age-restricted goes to the account.** Once a source says a video is age-restricted, the account is asked next, if it may be used; the other anonymous sources only follow when it fails.
- **A source that hangs does not hold up the next.** After 5 seconds without an answer the next anonymous source is asked as well, and the first answer counts (`FallbackChain`, `watched` requests: the ones someone is waiting for, never a later page of a list, never the account).
- **The account is a setting:** only when the others fail (default), always, or never. Downloads use it only if allowed.
- **Addresses first.** NewPipe asks YouTube five things in a row for a video; the second answer holds the addresses, the length and the verdict (age-restricted, removed). `NewPipeExtractor.streams` and `duration` stop there (`AddressesOnly`) and read the whole page only when that gave nothing usable; a verdict or a network failure is not asked twice. The details and the related videos come from one shared lookup (`SharedLookup`, kept for a minute, never in incognito), whose independent requests go out at the same time (`AllAtOnce`). After an update of NewPipe, check that the order of its requests is still the same (`QuickLookupTest` covers ours only; the live tests cover YouTube's).
- **A tapped video goes first.** `PacedExtractor` spaces the anonymous requests; a video's streams start past that queue, one at a time.
- **Home goes first at start.** The session check and the start-up reads of the account's history and playlists wait for Home's first answer (`HomeFirst`, 15 seconds at most), because account requests are spaced seconds apart.
- **One yt-dlp run for a video.** The account source gives the streams and the details from the same run (`AuthenticatedYtDlpExtractor`). On Android yt-dlp has its cache in the app's cache folder, and a plugin of ours (`androidApp/src/main/assets/ytdlp/vela_player_cache.py`) makes it keep the prepared half of YouTube's script puzzle there: 11 s of a run on a phone, 1 s when kept. yt-dlp has that built in but switched off, because it never deletes the files; Vela deletes them after ten days. Each yt-dlp version has its own folder. After a yt-dlp update that renames these parts the plugin does nothing, and every run is slow again.
- **One quality of a live video on desktop.** ffmpeg opens every quality of an HLS list before the first picture, so the player's proxy hands it a list with the best one only (`LivePlaylist`).
- **Pacing.** Every account request goes through one governor: hourly and per-minute limits (long listings leave two requests a minute for what someone taps), a cool-down when YouTube asks to slow down, and a switch that stops everything. Nothing may talk to an account around it.
- **One interface.** All YouTube access sits behind the `Extractor` interface (account actions behind their own), so a breakage is fixed in one place.
- **Diagnostics** shows which source served each video and why the others failed.
- Proof-of-origin tokens are not built.

### 2.3 Rules for the code

- **One typed settings schema.** Every option is declared once (key, type, default, scope, label, keywords). The screens, backup and restore, validation and settings search all read it. An option can also say what is wrong with a typed value (`problem`) and which other option it needs (`dependsOn`): its row is then greyed out with the reason, and the stored value is kept. An option only one app reads says so (`onlyOn`): the other app's screens and search leave it out (`AppServices.shownSettings`), while sync and backups treat it like any other. Values live in the SQLite `Setting` table, with a layer for channels and videos; `SettingsResolver` reads and writes them and gives a `flow` per setting.
- **Layered overrides:** global, then per channel, then per video.
- **A video is never a page of the stack.** `Route.Video` is only a request: `Navigator` hands it to the player sheet, which covers the open page. "Is the video open" is `PlayerSheetState.isExpanded`, and `Navigator.current` is always the page under it.
- **One list decides where a page is drawn.** `Route.isSettingsPane()` follows `SettingsPages`, so every page the settings list links to opens beside it on a wide window. `Route.usesShellBar()` and `drawsUnderBar()` (`BarInset.kt`) name every route, so a new page does not compile until it is placed.
- **The page stack outlives the Android activity.** `KeptPages` (in `MainActivity.kt`) holds the `Navigator` and Home's list while the app runs. After the system ended the app, `PagesSnapshot` brings the pages back from the activity's saved state. It never holds a video, a Short or a page visited in incognito, and it is not a setting, so sync and backups do not see it. A new `Route` has to be added there.
- **Feeds are pipelines** of steps (hide Shorts, hide watched, DeArrow titles). A new rule is a new step.
- **One map of what was watched.** `AppServices.watched` (`WatchedMap`) joins this device's history and the account's, one map per account for all windows and tabs (they run in one process). It listens to the two tables, so it does not matter who writes. Screens use `rememberWatched` for the bar and `rememberWatchedRule` for "is it watched", which is always the setting "Counts as watched at". Do not read the history tables for this in a screen.
- **Modules for add-ons.** SponsorBlock, Return YouTube Dislike and DeArrow sit behind a common interface and can each be switched off.
- **Everything visual comes from the theme.** Colours, fonts, corner radius, spacing and icons come from the active theme, never written into a screen. A test (`ThemeSourceScanTest`) fails if a screen contains a raw colour, a fixed corner radius or a font size.
- **One design system**, described by `docs/DESIGN_BRIEF.md` (the look is called Open water). It has four layers, and each reads only the one before it:
  1. settings (`LookSettings.kt`);
  2. `ui/theme`: `Appearance`, the palettes, `VelaTypography`, `VelaShapes`, `Spacing`, `VelaSurfaces`, and `VelaStyles`, which gives each shared component its height, padding and shape from the settings and the platform;
  3. `ui/designsystem`: the shared components (`VelaButton`, `VelaListItem`, `VelaDialog` and so on). They take no colour, size or shape as a parameter;
  4. screens, which only say what they need: `VelaButton("Save", onSave)`.

  To change how buttons look everywhere, change `ButtonStyle` in `VelaStyles.of`. For a new choice in Customize, add one setting and read it there; Text size and Density are examples. Density reaches everything: `Spacing.md` and `VelaTheme.spacing.md` are the same numbers and both follow it (only `Spacing.minTouch` is fixed). `ThemeSourceScanTest` fails on a gap of the scale written as a number. All screens are on the shared components; `SharedWidgetScanTest` lists the few Material ones that stay, such as the player's buttons over the picture.

  **Color schemes.** `ColorPalette` lists them and `ui/theme/Palettes.kt` holds their colours: `keyed` makes a whole scheme from a tint and a few key colours. A scheme that blends accents says so with `blends` and has its colours in `Palettes.blended`. Components never ask for the scheme: main buttons and marks are filled with `Accent.brush` and drawn on with `Accent.onBrush`, progress bars use `Accent.seekBrush`, and text and links stay `primary`. Whatever covers the page, such as a top bar, is painted with `Modifier.pageGround()`, so that the glow runs on under it. `SchemeContrastTest` checks every scheme, along the blends and under the glow. A scheme that goes needs a replacement in `gone`. The YouTube scheme (`YoutubeColorSchemes`) is copied from the `--yt-sys-color-baseline` values in the stylesheet of youtube.com; its buttons, chips and fields are a see-through shade of what they lie on (`Palettes.seeThrough`).

  **Fonts.** Customize > Font is the setting `look.typeface` (`AppFont`); `ui/theme/VelaFonts.kt` maps it to files, and only the chosen one is read. A look may have one font for the titles (display, headline and title styles) and another for the rest, as YouTube style does. To add a font, check that its licence allows shipping it, add it to `tools/fonts.py` (single weights, because phones before Android 8 cannot read variable fonts), and add its licence text and a line in `THIRD_PARTY_NOTICES.md` and in About's open-source parts.

  **Videos** come in two forms, both in `ui/designsystem/Videos.kt`: `VelaVideoRow` in a phone's lists, and `VelaVideoCard` in grids and in the sideways `VelaShelf`. They lie on the page without a card or a channel picture. Customize > Size > Video lists set to Large (`VelaStyles.video.large`) turns the rows into cards: a list one column wide uses `VelaVideoListItem`, which picks the form, and `MediaRow` (History, Downloads, playlists) does the same, laid out in a grid by `mediaItems` in a wide window. Only the queue and a video attached to a post stay `VelaVideoRow`. Home is the model for the other lists: every video list goes through `VideoCollection`, which also brings the matching placeholders and the full-page empty and error states; with `grid = false` it keeps rows in a wide window, for a list whose order counts. `HomePreviews.kt` shows the page in every state. When the last list has moved, `VideoCard`, `VideoCarousel` and the parameter go.
  **Menus and sheets.** What is inside decides the form, not the space that is left:
  - *Things to do with one item* (a three-dot menu): `VelaItemMenu`. With touch it is a floating sheet, with a mouse a menu beside the dots or at the pointer after a right click. Both take the same actions in the same order.
  - *Something to read or fill in, or where several things are changed in one visit*: `VelaInfoSheet`, with at most two buttons. It stays open; its rows are a `VelaActionGroup`. One that is filled in (`form`) has its buttons side by side, the main one on the right, and its list takes the fields along when it scrolls, so that a low screen or the keyboard leaves room for the rows.
  - *Something to read whose lists open in place*, such as About: `VelaPagedSheet`, the same floating sheet with touch and a card in the middle with a mouse. What only tells something is a `VelaFactGroup`, not a row to press.
  - *The account*: `ProfileMenu` is a `VelaItemMenu` with `headed`, so the mouse's menu shows who it is about too and hangs under the picture. `AccountPopupUiTest` writes pictures of it and of About.
  - *Two to six short choices*: `VelaMenu` at the chip or button.
  - *A question*: `VelaDialog`.

  An item's menu has up to four quick actions (tiles on a phone), then groups of at most five rows and about seven rows in all. A list that can grow, such as playlists, gets its own step: give the action a `VelaActionPage`. A step takes the place of the first list on a phone and opens beside it on a desktop; a sheet never opens on top of a sheet. The harsh action is last and the only red one. What can be undone happens at once and offers Undo. Leave out what does not apply. A row about a person or channel has its round picture in place of an icon (`VelaAction.avatar`), with 8 dp around it. A row that stands among rows with icons, such as "Go to channel", has a small one where the icon would be (`VelaAction.pictures`), two one behind the other for a collaboration, and keeps its height and its words in line.

  Room is the same on every side: `SheetStyle` and `MenuStyle` hold one margin, one inner padding and one gap, and `HomeLookUiTest` measures them at three widths, in light and dark, and at twice the text size. A new sheet or menu reads these values and does not add its own. `SheetHandle` is the one pull bar, for sheets and for the panels on the video page, with the same room above and below it.

  **Fields.** There are two: `VelaSearchField` (a pill) for finding something, and `VelaTextField` (a low card, its label inside) for everything that is filled in. Do not use Material's own fields. `FieldStyle` has their sizes, and `FieldsLookUiTest` opens the pages that have fields and measures them.

  **Navigation.** `AppShell` decides what is shown, and `ui/designsystem` draws it:
  - `VelaBottomBar` for narrow windows, full width or floating, with or without its last button set apart; `VelaSideBar` for everything wider. Both are given the same `NavEntry` list. Names that do not fit at the current text size give way: first to the chosen tab's name only, then to icons.
  - Which button is where is a `NavLayout`: the bottom (or side) bar and the top bar, in order. `NavRules` (`core/settings/NavLayout.kt`) has the buttons, the default and the limits of a phone and of a computer, and every change goes through its `place` and `move`, which return a refusal in words when a rule is in the way. The two layouts are two settings, so phones share one and computers another when they sync. A new button is a `NavTab`: add it to the rules, to `NavTab.route()` and to the icons.
  - `NavConfig.of` turns the layout into what a window shows. A phone, also on its side, and a tablet show the phone's layout. A computer shows its own; a narrow window there has the phone's bar, made of the first four of the side bar and Search. The search field of a wide desktop window is always there and is not a button.
  - The first page in the bottom or side bar is where the app opens (`Navigator.openOn`). Without a Home button, `Navigator.homeStandIn` takes Home's place everywhere. One of Home, Subscriptions and Library has to stay at the bottom, because their top bar has the account picture.
  - A press goes through `Navigator.openTab`. A button at the bottom changes the page; Notifications, Downloads and Search in the top bar open above it and have a Back arrow.
  - Shorts are off in two ways: without their button (the layout) or throughout the app (`feed.shortsMode`). While they are off throughout the app the button keeps its place in the layout but takes no room. `CustomizePage("shorts")` offers both.
  - The default on a phone is the floating bar with icons and no names, and Search, the last button, set apart on the right. Get this form right first; the other forms are options. Only the floating bar sets a button apart.
  - Explore has no button of its own on a phone: it is the page of the Search button (`NavConfig.exploreInSearch`), with `VelaSearchButton` at the top. That field, or Search tapped again, opens the typing view. With "Explore in Search" off, Search opens the typing view at once.
  - Search is a tab like any other: same page transition, same bars, no motion of its own. `NavConfig.place` gives the order of the tabs, and so the direction the page moves in.
  - The floating bar is quiet: the chosen tab has a soft tint (`VelaSurfaces.chosen`), not the near black of chips and of the full bar. The tint holds icon and name and stands 4 dp inside the pill on every side. Its places in two neighbouring tabs are 4 dp apart, so tints never overlap. It slides in the time the page takes and never past its place; towards the detached button it fades. A finger on a tab makes the icon a little smaller and paints nothing. Icons cross-fade between outlined and filled, without a hop. The page fades out under the bar, and the bar stands 8 dp above the gesture line (16 dp above the edge where there is none).
  - A solid full-width bar has the page end above it. A floating or see-through bar, and the mini player's card, lie over the page, which gets the room back at the end of its list through `LocalBarInset`. A page with its own list must add that inset.
  - `VelaTopBar` has one height on every page. Do not add a taller or collapsing one.
  - The minimised video is `VelaMiniPlayerContent` in a card, or `FloatingPipOverlay` in the desktop's floating window. `MiniSlot` tells `PlayerSheet` where the card goes. Skipping goes through `PlayerSheetState.skipNext()`, which keeps the video minimised.
  - The sizes are in `TopBarStyle`, `BottomBarSizes`, `SideBarStyle`, `MiniBarStyle` and `FloatingVideoStyle`, and `NavigationLookUiTest` measures them.
  - `NavigationPreview` on the settings page uses the real components, so a new option shows there without more work.
  - A blur must not be added to a bar that is already on screen: the Haze library then never returns. `VelaBottomBar` and the page are made anew with `key` when the see-through setting changes.

  **The video page** lies flat: title, channel, five tiles (`VelaActionTiles`), then one card (`VelaLinkCard`) whose rows open something, then the queue and Up next.
  - `videoPageLayoutFor` picks the layout: `UPRIGHT` (one column), `SIDEWAYS` (a window under 480 dp high: the page beside the picture) and `WIDE` (from 1000 dp: two columns). `VideoScreen.kt` works out where the picture and the columns stand once, in pixels; the sheet that opens and minimises the page only clips and moves them. The pieces are in `VideoPageParts.kt`.
  - About, Comments, Chapters, Chat and, in full screen, Next share one `VelaPanel` with a switch. Its form follows the place: `UNDER` the picture with a pull bar, `BESIDE` it, a `COLUMN` that is always there on a wide window, and a dark floating `CARD` in full screen. Each part is a plain list that takes the room to keep (`AboutPart`, `CommentsPart`, `ChaptersPart`, `ChatPart`). A new part is a new `VideoPart`.
  - On a wide window the strip under the picture is low, so it has only the beginning of the description (`VideoDescriptionCard`). The card and the title open About in the column, or in the panel of the wide view.
  - A part that is switched off, or that the video does not have, is missing from the switch and from the card. On a live video Chat stands in the place of Comments.
  - The side bar folds by itself beside an open video on a wide window and leaves the setting alone. It keeps its room in the layout (`MiniSlot.reclaimed`), so the page under the video is not laid out again.
  - What is rarely needed (download options, the original title, Contribute) is in the three dots beside the title. Holding the Download button, or a right click on it, opens the download options too, here and in the menu of a Short (`VelaAction.hold`).
  - Menus of the page: the subscription (the bell's three levels, Unsubscribe last), Share, Save, the three dots and a running download are action sheets. Save opens the same playlists as the three dots do (`playlistRows`), straight away. Download options are one too, with the quality as a list inside it (`VelaAction.stays` leads back to the choices) and one filled button at the bottom (`main`). The channels of a collaboration are a bottom sheet. On a phone held sideways an action sheet is a card at the end of the screen. Deleting a download, a new playlist and sending a contribution are dialogs. An action with `checked` is a switch and leaves its menu open, such as "Start at" in Share.
  - `SubscribeControl` is one button that keeps its place, height and shape: near black to subscribe, then in the tiles' quiet colour with a bell for the level. Where a long name needs the room, the word gives way to an arrow.
  - A highlight reaches the same distance past its content on every side and never covers another control. A line with a switch at its end, such as Autoplay, has no highlight: the whole line switches and the knob shows the press.
  - A collaboration shows two pictures and "A and B" or "A and 2 more". The row and Subscribe open `ChannelsSheet`; About lists every channel. Where a list did not carry the channels, the page asks `Extractor.videoChannels`, without the account.
  - `VideoPageUiTest` checks all of this at each size and writes pictures of it.

  **The player** is plain white icons on a soft shade. Only Play has a circle. Icons, time and progress line begin on one edge (`PlayerStyle`), and a button that cannot be used is left out.
  - Touch has the way out, captions and the gear on top, previous, play and next in the middle, and the time, the chapter and full screen at the bottom. Full screen adds the title, Comments and Speed. Beside an open panel fewer buttons are left.
  - A mouse has everything in one line under the progress line, and a click on the picture pauses. A narrow window drops the volume slider first, then the chapter, Speed, and previous and next.
  - While the line is dragged everything else goes away and a small picture with its time and chapter stands over the thumb. Hidden controls leave a thin line, except in full screen.
  - Captions go at once when the picture is swiped (`PlayerSheetState.dragged` on the page, `fsSwiped` in full screen) and wait for the finger to lift, also when the video is back at full size. The mini player has none, and out of full screen they wait until the window has turned. There is no fade.
  - The gear is one list in every mode (`PlayerSettings`), with what is chosen now in each row and what is rarely changed under More. `VelaPagedMenu` gives it its form: an action sheet upright, a dark card at the right in full screen, and a card over the gear with a mouse. Its lists open in place, also with a mouse, because they go two steps deep. A list of short values in it, such as speeds and caption sizes, is `VelaChoiceTiles`; the Shorts menu has the same lists. Captions begins with Caption style, above the languages, because that list can be very long.
  - The skip button of SponsorBlock never shares a place with another control: above the row of buttons where there is room, and in a small picture in that row, where the chapter gives way to it. `PlayerLookUiTest` checks it in ten layouts.
  - The wide view (the button or the T key, `Navigator.wideVideo`) gives the picture the whole width of a two-column window. The panel then opens beside it from a button in the player.
  - The straight progress line is the default; the other styles are in Customize. A new style is a `ProgressStyle` with its drawing in `ProgressShapes.kt`; it has to show chapters, markers, the buffered part and dragging, which `ProgressShapesUiTest` checks. `PlayerLookUiTest` checks every mode and writes pictures of it.

  **Subscriptions** (`SubscriptionsScreen.kt`; the rules without drawing are in `feed/SubscriptionDays.kt`) is for what is new, and "Channels" (`AllChannelsScreen.kt`) for finding a channel.
  - The order is: group chips, the row of channels (`VelaFaces`), then the videos under their day. The header scrolls away with the list. The place at the end of the row stays in view: All channels, or Edit with a group chosen.
  - What stands between the videos (day headings, Shorts, the "up to date" line) is worked out by `feedMarks` and handed to `VideoCollection(marks)`. In a grid, a day with fewer videos than a row shares its heading with the next, so no row is left half empty for it.
  - `SubscriptionVisits` keeps where the last visit ended. A visit ends after 30 minutes away. Only `saw` writes, and it must not be called in incognito. The value stays on the device.
  - `Subscription.newestAt` is noted at each refresh. It is for "Newest 3 days ago" and the sort order, which the feed alone cannot answer once old videos have left it.
  - A channel has one menu everywhere on these pages (`ChannelMenu`), from a hold, a right click or its dots. What has no dots of its own gets its menu with `Modifier.onHold`.
  - Where the page was (group, place in the list) is in `Navigator.subscriptionsStore`, because a page is forgotten when another one opens over it.
  - `SubscriptionsLookUiTest` checks the page and writes pictures of it, with channels and pictures that are invented (`DrawnPictures`).

  **Library** (`LibraryScreens.kt`) is three shortcuts (History, Downloads, Watch later), the Recently watched shelf, a sync line (signed in only) and the playlists.
  - Watch later is a shortcut and not a row of the list, because it is the one list everyone has; Liked videos stays first among the rows. A playlist is a row with a stacked cover and a count badge on a phone and a card in the grid on wider windows.
  - **History** shows this device's watches and the account's as one list (`mergeHistory` in `library/HistoryMerge.kt`). The account's rows come from `AccountHistoryService`; YouTube names their day, never the time, so they keep YouTube's order within the day. A video missing from days that were read to their end was removed on YouTube and goes. Removing here calls `AccountActions.removeFromHistory` once Undo has had its time, because YouTube has none; it needs one read of the account's history first (`removesOnYouTube`). "Clear all" never touches YouTube. A read goes on until it passes the newest day of the last complete read, so a known video near the top or a failed page leaves no gap; `loadOlder` goes on past the limit of 1,000. A removal waiting for its Undo belongs to `UndoToasts`, not to the page, and is noted in the store, so it is carried out even when the app closes. Watched marks use `furthestMs`, how far a watch ever got. Sync does not carry the account's rows, since every device reads its own; it carries what was removed on YouTube (`HistoryRemovedDomain`) and when the list was last cleared (`HistoryClearedDomain`).
  - A playlist has one menu (`VelaItemMenu`: Play all, Shuffle, Download, Share, then Rename and Sync settings, then Delete last), from its dots, a hold or a right click. Delete still asks first.
  - New playlist and Rename are `VelaInfoSheet(form = true)`. The sync line reads "Synced with YouTube 5 minutes ago" with Sync now, which is the same action as before and keeps the account's safety limits.
  - `LibraryLookUiTest` writes pictures of it (phone, dark, 200% text, desktop, menu, new playlist).
  - **History, Downloads and playlist pages** use `LibraryScaffold` with `selectionBar` (`designsystem/SelectionBar.kt`, a floating bar that takes the bottom bar's place while rows are chosen), rows use the shared `VideoMenu` with `before` and `last` groups for page actions, and `PlaylistHeader(compact = true)` on a phone. `ListsLookUiTest` writes pictures.

  **Shorts** (`ShortsScreen.kt` for the feed and the page, `ShortsPage.kt` for its pieces, sizes in `ShortsStyle`) have three layouts:
  - A phone upright: the picture starts under the status bar and the bottom bar stands in the dark room below it. On a screen too short for both, the bar lies over the picture and everything on it keeps above the bar. Shorts and their bar are dark there in every theme.
  - A phone sideways: the words and the buttons stand beside the picture and the side bar goes away.
  - A wide window: the picture is a card on the page's own colour with round buttons (`VelaRoundButton`) beside it. With a mouse over it, it has pause and volume, and there are arrows for the previous and next Short. They stay beside an open panel; where that would make the picture smaller they stand at its left. The Shorts keys work beside a panel too, but not in a menu or while the search field is typed in.
  - About and Comments are one `VelaPanel`: `FLOATING` under the small picture, a `CARD` at the side, or a `COLUMN`. The menu is a `VelaItemMenu`.
  - A video surface on Android cannot be clipped, so round corners are painted over it (`cornersIn`).
  - A list opens a Short with `Navigator.openFrom(list, video, ShortsFrom(...))`: a swipe up goes through the other Shorts of that list in its order, then on to more. `ShortsFrom` is what the way back, in the bar's place, says. A new list that can hold Shorts must do the same (`VideoCollection` has `shortsFrom`).
  - A page that takes the bottom bar's place for a while sets `LocalBarCover`. `ShortsLookUiTest` checks every layout and writes pictures of it.
- **A Shorts shelf stays low.** Its pictures are 2:3 (`VideoStyle.shortRatio`) and 120 dp wide on a phone (`CardSizing.shelfShort`), so a picture is about as tall as a video's in a shelf. Grids of Shorts alone keep 9:16.
- **Motion is short and can be switched off.** Every animation takes its numbers from `VelaMotion` and `LocalMotion`; nothing loops except loading placeholders. `LocalMotion.current.reduced` is true with the Reduce motion setting or Android's "Remove animations": then nothing slides and placeholders stay still. `Modifier.easeSize()` does this for a block that changes its height.
- **Platform and window are two questions.** `LocalVelaPlatform` says touch or mouse (menus at the pointer, denser controls); `LocalWindowSize` says how much room there is. A tablet is wide and still touch.
- **Named components** with stable IDs, so screens can be customised by tapping and reordered later.
- **Effects behind one wrapper** (blur, gradients) that can be turned down on weak devices.
- **Per-account storage** for subscriptions, history and downloads from the start.
- **The player is behind an interface** (Media3 on Android, libmpv on Linux), so other backends can be added.

### 2.4 Privacy rules

- **Incognito:** any new feature that records, logs or uses the account must check `AppServices.isPrivate` (or the `PrivateRequest` coroutine marker). `IncognitoJourneyTest` guards the database and the log.
- Credentials stay in the platform's secret store (libsecret, an encrypted file, or Windows DPAPI) and never reach logs, backups or reports. Sync carries sign-ins only if the viewer switches that on.
- Telling YouTube what you watch is off unless the viewer switches it on.
- Tests use throwaway accounts and invented data. No screenshot of a real account, cookie, keystore or personal data goes into the repository (`.gitignore` and the CI secret scan back this up).

### 2.5 Security reports

Report vulnerabilities privately (see `SECURITY.md`). What counts: credential leaks into logs, backups or the network; the secret store; the yt-dlp updater's signature and checksum checks; signed remote configuration; the release pipeline.

---

## 3. Build, run and test

### 3.1 What you need

- **JDK 21** to run Gradle (the Gradle daemon asks for Azul Zulu 21 and downloads it if missing).
- **Android SDK** with platform 37 and build-tools, `ANDROID_HOME` set, licences accepted (`yes | sdkmanager --licenses`). Needed for the Android app and for `:shared`'s Android target.
- **Linux desktop:** libmpv (`mpv-libs` on Fedora, `libmpv2` on Debian/Ubuntu 24.04; Ubuntu 22.04 has `libmpv1`), ffmpeg recommended, `xvfb` for UI tests without a display.
- **Packaging:** `rpmbuild` for `.rpm`, `dpkg-deb` and `fakeroot` for `.deb`, WiX Toolset 3 on Windows for `.msi`.

### 3.2 Commands

| Goal | Command |
|---|---|
| Debug APK | `./gradlew :androidApp:assembleDebug` |
| Install the debug APK on a connected phone | `./gradlew :androidApp:installDebug` |
| Release APK (unsigned unless signing is set up) | `./gradlew :androidApp:collectReleaseApk` → `androidApp/build/release/` |
| Run the desktop app | `./gradlew :desktopApp:run` |
| Smoke test (no window, no network) | `./gradlew :desktopApp:smokeTest` |
| Offline tests (UI tests need a display: prefix `xvfb-run -a`) | `./gradlew allTests test` (plain `test` skips `:shared`; use `:shared:jvmTest :desktopApp:test` for a quicker run) |
| Version tests | `./gradlew -p buildSrc test` |
| Linux app image | `./gradlew :desktopApp:createDistributable` |
| Linux `.deb` and `.rpm` (with runtime dependencies) | `./gradlew :desktopApp:packageLinux` → `desktopApp/build/linux-packages/` |
| Portable archive | `:desktopApp:portableTarball` (Linux) or `:desktopApp:portableZip` (Windows) |
| Flatpak (CI does this) | on Ubuntu 24.04 `packaging/flatpak/bundle-libs.sh out`, then `packaging/flatpak/stage.sh <version> <tarball> out`, then `flatpak-builder --user --install --force-clean build-dir packaging/flatpak/io.github.greenaltambe.Vela.yml` |
| Windows `.msi` | `./gradlew :desktopApp:packageMsi` (on Windows, with WiX) |
| Licence notices | `./gradlew generateThirdPartyNotices` (rewrite) or `checkThirdPartyNotices` (verify) |
| Live tests (real network and tools, never in CI) | `./gradlew :extractor-newpipe:liveTest :extractor-ytdlp:liveTest` and the other modules' `liveTest` |

**Memory.** On a Linux desktop use `./tools/gradle.sh` in place of `./gradlew`, with the same arguments. It puts Gradle, Kotlin and the tests of every build started this way under one shared limit (`velabuild.slice`), marks them as the first to go when memory runs out, and does not start (exit code 75) while too little is free. `VELA_BUILD_MEMORY=<MB>` changes the limit. Plain `./gradlew` and Android Studio get the smaller heaps and two workers of `gradle.properties`, but no hard limit. GitHub's builds set their own, larger values in `GRADLE_OPTS`.

Run `./gradlew generateThirdPartyNotices` after changing dependencies; CI checks that `THIRD_PARTY_NOTICES.md` matches. Screenshot tests write to `desktopApp/build/screens`. Tests that only draw pictures and check nothing start with `picturesOnly()` and are skipped unless you ask: `./gradlew :desktopApp:test -Ppictures --tests '*ScreenshotsTest'`. `./gradlew :desktopApp:test --tests '*DesignSystemUiTest'` draws every shared component there, in light, dark, pure black and large text, for phone and desktop; Android Studio shows the same in `ui/designsystem/Previews.kt`. Big builds can use a lot of memory: run them in a limited scope.

### 3.3 Versions

`version.properties` holds `VERSION_NAME`, the single source of truth. It is three plain numbers:
- `0.x.y` is a beta; `1.0.0` will be the first official release.
- A bigger release raises the middle number (`0.8.0`); a small one raises the last (`0.8.1`). Endings such as `-beta.2` are refused.
- Android `versionName` is that string; `versionCode` = `major*1,000,000 + minor*10,000 + patch*100`.
- Desktop packages carry the same version. Release builds take it from the tag (`v0.8.0`); the workflow fails if the tag and `version.properties` differ.

### 3.4 Android signing

Keys never go in the repository. The release build reads the environment or an untracked `keystore.properties` in the repository root:

```
ANDROID_KEYSTORE_PATH or ANDROID_KEYSTORE_BASE64   ANDROID_KEYSTORE_PASSWORD   ANDROID_KEY_ALIAS   ANDROID_KEY_PASSWORD
keystore.properties:  storeFile=...  storePassword=...  keyAlias=...  keyPassword=...
```

Without them the APK is built **unsigned** (`...-unsigned.apk`). Make a key with `scripts/generate-keystore.sh` (it writes outside the repository and prints the CI secrets). **Back the key up in two places: if it is lost, nobody can update the app.** Check an APK with `apksigner verify --print-certs <apk>`. R8 minification stays off (NewPipeExtractor, the embedded Python and the JNI libraries would need keep rules that are hard to test).

### 3.5 Desktop packaging notes

- The app image is built with `includeAllModules = true`; a trimmed runtime lost `java.net.http`.
- `packageLinux` wraps the app image with `jpackage`: `Depends: libmpv2 | libmpv1` (`.deb`), `Requires: mpv-libs` (`.rpm`), and the menu entry from `packaging/linux/vela.desktop`. ffmpeg is recommended. yt-dlp is found or managed by the app.
- `vela --smoke-test` (or the `smokeTest` task) starts the real runtime without a window and exits 0 within 30 seconds, or with a message. `VELA_SMOKE_LOG=<file>` also writes the lines to a file (a packaged Windows exe has no console).
- The app and window icons come from `packaging/icon/`.

### 3.6 Windows

The Windows package must play and merge downloads, so the release workflow downloads **pinned, checksum-verified** builds into `desktopApp/appResources/windows-x64/` before packaging (the folder is empty in the repository):

| What | Source | Pin |
|---|---|---|
| `libmpv-2.dll` | shinchiro/mpv-winbuild-cmake, release `20261021`, `mpv-dev-x86_64-20261021-git-e471496c56.7z` | SHA-256 `efc719eff3dc5954b4a5efc800632808bcec01cc9034940dd14e5eb7fe9ea633` |
| `ffmpeg.exe` | gyan.dev "essentials" (GPLv3) via GyanD/codexffmpeg, release `9.1`, `ffmpeg-9.1-essentials_build.zip` | SHA-256 `b9bbbb3acece000cbeec994f856649354e52c773807841e78908374b24d658fd` |

mpv and this ffmpeg are GPL; their source is available from those projects. The release ships `LIBMPV-SOURCE.txt` and `FFMPEG-LICENSE.txt`. To change a pin, change `LIBMPV_URL`/`LIBMPV_SHA256`/`LIBMPV_VERSION` or `FFMPEG_URL`/`FFMPEG_SHA256`/`FFMPEG_VERSION` in `.github/workflows/release.yml` and this table together.
To build locally on Windows, put `libmpv-2.dll` and `ffmpeg.exe` in that folder, then `./gradlew :desktopApp:packageMsi :desktopApp:portableZip`. The app also finds `libmpv-2.dll` next to `vela.exe`, on `PATH`, or through `-Dvela.libmpv=` or `VELA_LIBMPV`; it looks for ffmpeg on `PATH` first.

Windows specifics: data in `%LOCALAPPDATA%\vela`; credentials in a DPAPI-protected file (sign-in is off if DPAPI is missing); no MPRIS or `notify-send`; programs found as `<name>.exe` (also winget/scoop/chocolatey shims); the yt-dlp updater uses the `yt-dlp.exe` asset with SHA2-256SUMS verification.

### 3.7 Where dependencies come from

`google()` (only `androidx`, `com.android`, `com.google`), `mavenCentral()`, `gradlePluginPortal()` (plugins only) and JitPack (only `com.github.TeamNewPipe`, so it cannot shadow anything else). The Gradle wrapper is pinned with `distributionSha256Sum`, and CI validates `gradle-wrapper.jar`.

### 3.8 Common errors

- *"SDK location not found"*: set `ANDROID_HOME` (or `sdk.dir` in `local.properties`).
- *`NoClassDefFoundError` in a packaged desktop app*: a module is missing from the runtime; the smoke test exists to catch it.
- *Desktop UI tests fail with a headless error*: run them under `xvfb-run -a`.
- *libmpv not found*: install `mpv-libs` or `libmpv2`, or set `VELA_LIBMPV`; the app runs without playback and says so.

---

## 4. Release

Only the owner releases. The workflows never push, tag or publish by themselves: a tag starts a build, and the result is a **published** release anyone can download.

### 4.1 Checklist

1. `main` is green on CI (Linux tests, Android build and lint, Windows compile and tests, licence notices, workflow lint, secret scan).
2. Bump `version.properties`. Check `./gradlew -p buildSrc test`.
3. Update `CHANGELOG.md`: move the `[Unreleased]` entries under a new `## [x.y.z]` heading (the workflow takes the release notes from it and fails without it) and update the links at the bottom.
4. If dependencies changed: `./gradlew generateThirdPartyNotices` and commit.
5. Commit, then **dry run**: Actions > `release` > Run workflow on `main`. It builds the APK, Linux packages, Flatpak and Windows packages, runs the smoke tests and uploads the files; it creates no release. Download and try them.
6. Tag and push: `git tag vX.Y.Z && git push origin vX.Y.Z`. The tag must be `v` + `VERSION_NAME`, or the workflow stops at its first job.
7. The `publish` job creates a **published** release (titled "(beta)" below 1.0.0, never marked pre-release) with all files, `SHA256SUMS` and build provenance attestations.
8. Check the release: file names (`Vela-<version>-android-arm64.apk`, `-linux-amd64.deb`, `-linux-x86_64.rpm`, `-linux-x64.tar.gz`, `-linux-x86_64.flatpak`, `-windows-x64.msi`, `-windows-x64.zip`), that the APK is **signed** (not `-unsigned`), and `sha256sum -c SHA256SUMS`. The attestation step is best effort: if it warns (seen: "error fetching tlog entry (404)"), re-run `publish` or say in the notes that there is no provenance.
9. **Rollback:** never take away users' ability to update. If a release is bad, mark it "pre-release" on GitHub (the app then stops offering it) or delete the release, and publish a fixed version with a higher `VERSION_NAME` (Android refuses downgrades). Note it in the changelog.

### 4.2 In-app updates

The app looks at this repository's releases (`UPDATE_REPO` in `AppRelease.kt`) and offers the highest version newer than its own; drafts and pre-releases are ignored. An update therefore needs: a tag `v<VERSION_NAME>`, the file names above, `SHA256SUMS`, and an APK signed with the **same key** as the installed one. To try a build without offering it to anyone, mark its release pre-release.

### 4.3 Secrets used by the release workflow

| Secret | Content |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | the release keystore, `base64 -w0 <file>` |
| `ANDROID_KEYSTORE_PASSWORD` | store password |
| `ANDROID_KEY_ALIAS` | key alias |
| `ANDROID_KEY_PASSWORD` | key password |

Without them the workflow signs with a key made for that run, so a later release could not update it (Android asks to uninstall first).

### 4.4 Setting up the repository (once)

1. Settings > Actions > General > Workflow permissions: **Read repository contents**. Keep secrets unavailable to fork pull requests (the default).
2. Settings > Secrets and variables > Actions: add the four secrets above.
3. Settings > Code security: enable **Dependabot alerts** and security updates, **Secret scanning** with **Push protection**, and **Private vulnerability reporting** (needed for `SECURITY.md`).
4. Settings > Branches: protect `main`, requiring the `ci` checks (test-linux, android, windows-compile, licences, actionlint, secret-scan).
5. Before making a repository public, check its **history**, not only its files, for personal data. (Open item T49 below: old commits still hold files that should not be public.)

GitHub Actions are pinned by commit SHA. CI runs offline tests only, never live tests.

---

## 5. Features in detail

### 5.1 Signed remote configuration

Changes client profiles, switches a broken profile off, and changes the health-check videos **without a new build**. It can change nothing else.

**One-time setup**
1. `scripts/sign-remote-config --gen-key ~/vela-config-key.pem` (needs openssl 3). Keep the key private and out of the repository.
2. Put the printed public key line in `innertube-auth/src/main/resources/remote-config-pubkey.txt` and rebuild. While that file has no key, the URL setting does nothing.
3. Host the signed file over **https** (GitHub Pages, a gist raw URL, any static host) and put its URL in Settings > Advanced > "Remote configuration URL". Empty means bundled data only.

**Publishing a change**
1. Write `payload.json`:
   ```json
   {"version": 2, "issuedAt": "2026-10-28T00:00:00Z", "expiresAt": "2026-12-28T00:00:00Z",
    "disabledProfiles": ["IOS"], "canaryVideoIds": ["dQw4w9WgXcQ"],
    "profiles": [ { "name": "ANDROID", "clientNameId": 3, "enabled": true, "userAgent": "...", "client": { "clientName": "ANDROID", "clientVersion": "20.10.38" } } ]}
   ```
   `profiles` is optional (same shape as `innertube-profiles.json`; if present it replaces the bundled list). `disabledProfiles` applies to bundled and remote profiles.
2. `scripts/sign-remote-config ~/vela-config-key.pem payload.json signed.json`, then upload `signed.json`.

**What the app enforces:** https only; at most 64 KiB; an Ed25519 signature under the bundled key; `version` strictly higher than the last accepted one (so raise it every time); not expired; not issued more than a day in the future. Anything else is refused and the last good configuration (or the bundled one) stays. The app asks once per start; Diagnostics shows the result. Android 13+ checks Ed25519 natively; older Android ignores the feature.

### 5.2 Digital wellbeing

Settings > Digital wellbeing gathers the options that help people stay in control of how they watch.

**Why.** People mostly object to *losing control*, not to watching. They want control when they come with a specific intention and are happy to hand it over when they come to pass the time (Lukoff et al. 2021, a study of 13 YouTube users, https://arxiv.org/abs/2101.11778). So Vela does not force strictness: the viewer chooses. The main pulls found in research on YouTube use: recommendations everywhere (home, under and after the video), weak feed controls, autoplay removing the stopping point, Shorts, late-night viewing, opening out of habit, not knowing where the time went, and reminders that are too easy to wave away. Most studies are self-reported and about the US or students; treat numbers as a guide.

**Decisions (owner, 2026-11-30)**
1. Passive viewing counts: listening with the screen off or Vela out of view counts towards limits like watching.
2. The viewer chooses how strict, separately for each limit.
3. Incognito time counts. Limits use their own counter that holds only time per day (no video, channel or title); statistics include it in day totals only.

**Strictness levels** (for the break reminder, the Shorts limit and bedtime)

| Level | When a limit is reached |
|---|---|
| Remind | A message; carry on with one tap |
| Delay | Playback pauses and a wait comes before more time (1, 2, 4, 8, 16 minutes, longer each time that day) |
| Lock | No more until the break, the day or the night is over |

With Delay or Lock, loosening or switching off a limit takes effect only the next day (bedtime: after tonight); tightening applies at once.

**The features** (numbers are used in code comments)

| ID | Feature | Status |
|---|---|---|
| W1 | Wellbeing menu: one page that also gathers autoplay, Home, Explore, Shorts, break reminder, DeArrow | built |
| W2 | Hide related videos (under and beside the player, and when a video ends) | built |
| W3 | Hide comments | built |
| W4 | Calm Home: only Continue watching, Watch later and new videos from subscriptions | built |
| W5 | Search first: Vela opens on an empty search page | not built |
| W6 | Focus mode: a switch or a daily schedule that hides related videos, comments and the full Home (each optional) | built |
| W7 | Stop after N videos: playback and the queue stop after 1, 2 or 3 videos that start by themselves, then ask; choosing a video restarts the count | built |
| W8 | Caught-up line on Subscriptions | built |
| W9 | Pause before the feed (a few seconds with "never mind") | later |
| W10 | Intention at start (something specific, or relaxing) | later |
| W11 | Daily time limit for all watching | later |
| W12 | Strictness levels (above) | built |
| W13 | Shorts by count | later |
| W14 | Bedtime: in chosen hours a reminder, no autoplay, optional Focus mode and sleep timer | built |
| W15 | Watch statistics: time per day and week, late-night viewing, top channels (all from this device's history) | built |
| W16 | Time by place (Home, search, subscriptions, Shorts) | later |
| W17 | "Was it worth it?" after a long session | later |

**Limits of this design.** Limits only cover Vela; clearing the app's data or reinstalling undoes a strict lock. History keeps one row per viewing with the time watched, so the hour is approximate and nothing records where a video was opened from. Open question: whether a limit counts across synced devices (today each device counts its own).

---

**Search.** On a phone Search is a page that opens with the cursor in its field; the rows of recent searches and suggestions are flat (`SearchTextRow`) and end through `VelaRowEnd`. On desktop the top bar's pill is the field (`DesktopSearchPill`, tags `nav.searchField`, `nav.searchPanel`): a click or `/` puts the cursor in it, at the same width, and lists the recent searches, then suggestions; Enter opens the results page. Explore's topic chips are the Home chip (`VelaChip`) with an icon. Not built: the few videos under the suggestions drawn in the mock-up (each keystroke would be an extra search request). `SearchPillUiTest`, `SearchLookUiTest`.

**Channel page.** Tabs are `VelaChip`s in `ChipRow` (tags `channel.tab.<kind>`, `channel.tabs`). Videos in any tab use `VelaVideoRow` on a phone and `VelaVideoCard` in rows of `videoColumns` on a wide window, the same cards as Home; keep it that way so the later feed style setting (T79) changes them in one place. In an expanded window (a medium one has the phone's header over a grid) `ChannelIdentityColumn` stands beside the list and does not scroll, so the page's own bar is solid there even with translucent bars, and has no name or Subscribe of its own; the list's header item is only the banner (`WideBanner`), which is there, empty, before the banner is known, so that the list opens at it. `ChannelRhythm.kt` reads the upload dates of the videos already loaded (none shown under 10 videos). `channelTint` is the scheme's accent (`Accent.seek`), never a mix of two accents, which can come out grey, and on a wide window `channelGround` paints its wash behind the whole page, bar and pinned tabs included. A post's comments (`PostComments.kt`) open in a `VelaPanel` beside the posts on a wide window or with a mouse: a `COLUMN` while the posts keep 480 dp (the identity column makes room first), else over the end of the list. Elsewhere they are a sheet with the post on top. `ClosesFirst` lets an open panel take Escape before the page does. `ChannelLookUiTest`, `PostCommentsUiTest`, `ChannelRhythmTest`, `ChannelRowEdgesUiTest`. `SharedWidgetScanTest` freezes the count of Material or older widgets (`TextButton`, `DropdownMenu`, `Switch`, `VideoCard`, ...) per file outside `designsystem`: a count can only go down, so migrate a file's widgets and lower its number there; a new screen starts at zero. Every page's overflow menu is `PageMenuButton` (the action menu), and `ChipRow(state = ...)` plus `bringIntoView` keep a chosen chip on screen.

**Search results.** `SearchFilterSheet` (length chips, order radio rows, `Show N results`) opens from `FilterTuneButton(count)`; `SearchFilters.activeCount` is the number on it. Channels are `ChannelResultRow`s. The filtered-empty page has the tag `search.filterEmpty`. Tests: `SearchFiltersUiTest`.

**Notifications.** `NotificationsScreen` is a `LibraryScaffold` page (its `endSide` column holds the shortcuts on a wide window). `noteRows` folds bursts (`FOLD_AT` = 3); `NotificationLine`/`StackLine` are the rows, ending in `VelaRowEnd` like every list row. Remove goes through `DeferredRemoval` (Undo). `NotificationsUiTest`, `NoteRowsTest`.

**Row edges (a rule).** In every list the picture starts as far from the window's left edge as the last thing in the row ends from the right edge. The last thing of a row (the three dots or a round button) always goes through `VelaRowEnd` (`designsystem/Videos.kt`), which `MediaRow` already does for its `trailing`; never put a bare `IconButton` or a padded `Box` at the end of a row, and never add room on one side only. `RowEdgesUiTest` measures History, Watch later, playlists, Downloads and Library (History also at 200% text) and fails when the two sides differ or when anything cuts the dots' press highlight (the end of a row stays outside the row's own clip). A video card is the exception with a mouse: its own highlight and that of its dots show together, so the dots move in until their circle is inside the card's (`MenuSlot`; `HomeLookUiTest` measures it).

## 6. Open work

The one list of open work. **How to keep it:** one entry per item with the next free number (`T81` is next; numbers are never reused); **What** (enough to start without asking), **Notes** (what is known, measured or decided; say what was measured and what is only assumed). A finished item is removed. An item that is built but untested stays under "To confirm" until the owner has tried it. Anything for later goes in the Super Productivity Inbox too, as a short task.

### 6.1 Fixes

**T49 · Remove private material from the git history**
- **What:** old commits still hold files that should not be public. Rewrite the history without them, force-push the branch and tags, and check the releases and the in-app update afterwards.
- **Notes:** not started. Hard to undo: keep a full copy of the repository first. The owner does every push.

**T58 · Members-only videos not hidden in the subscription feed**
- **What:** with "Hide members-only videos" on, such videos still show in Home's "New from subscriptions" shelf and on the Subscriptions page. Make the setting hold everywhere.
- **Notes:** read in the code, not measured live. The filter runs on every Home list, so it is not skipped. The cause is the data: the subscription feed comes from the channel RSS feed (`NewPipeExtractor.kt`), which has no members-only mark, so `isMembersOnly` is always false; and the `FeedItem` cache table has no column for it, so even the Videos-tab fallback loses the flag on reload. Possible fix: a flag column in `FeedItem` plus a lookup for new uploads.
- **Where:** `feed/FeedSteps.kt` (HideMembersOnly), `feed/FeedService.kt`, `home/HomeSources.kt`, `FeedItem.sq`.

**T72 · Cast to a TV does not work**
- **What:** casting from the player (`:cast-dlna`) does not work with the owner's TV. Find out why: is the TV found, does it accept the stream URL, what does SetAVTransportURI answer.
- **Notes:** not investigated. The Cast row is in the player's Settings menu only.

### 6.2 Features

**T52 · Digital wellbeing menu**
- **What:** one menu in Settings with all wellbeing options.
- **Notes:** W1, W2, W3, W4, W6, W7, W12, W14, W15 are built (section 5.2). Left: W9 to W11, W13, W16, W17. Open: whether a limit counts across synced devices.

### 6.3 To confirm (built and tested on desktop or by compile; not yet tried on a device)

**Home's new look:** scrolling stays smooth on a low-end phone (Android 11 or 12), the three-dot buttons and "See all" are easy to hit with a thumb, and Android's "Remove animations" stops Home's motion after coming back to the app. Drawn and tested at phone, tablet and desktop sizes only.

**The redesign on a phone, and the update from 0.8.7:** install over 0.8.7 and check that the account, playlists, downloads and settings are there. Then look at Sync, Accounts, Backup, Downloads, the playlist questions and the channel page, in both densities and with the largest text. A database with the layout of 0.8.7 and every setting of it changed came through the update complete on desktop (22 December 2026); the installed app itself was not updated.

**Android keeps your place:** open a channel from the Library, then change the font size: the same page is there and a playing video goes on. With "Don't keep activities" on (developer options), leave the app and come back: the page is there and nothing starts by itself. In incognito the second one opens on Home. The page list is tested, the restart itself is not.

**Android system media players (T51):** quick settings, lock screen and a launcher's player show picture and channel; play, pause and next work, also with the screen off. Tested in simulated Android and the desktop harness only.

**NewPipeExtractor 0.27.1 and yt-dlp 2026.11.23 on Android (T60):** videos, Shorts, search and channels still load and play; the app installs yt-dlp 2026.11.23 by itself; an age-restricted video plays signed in. Desktop measured; Android compile-only.

**YouTube's history in Vela's, removal on both sides and "Not interested" (0.9.4):** on a phone, the History list after "Update from YouTube account", a removal there and one from Continue watching, and "Not interested" on Home. The calls worked on a test account (`LiveHistoryRemovalTest`) and the screens in desktop tests; the app on a phone was not tried.

**Mark as watched reaches YouTube's history (T59):** signed in, it appears in the account's history on youtube.com; with Undo nothing reaches it. Tested against a fake server only.

**Digital wellbeing on Android (T53, T64):** the page, Hide related, Hide comments, Stop after N videos (also with the screen off), Watch statistics, Calm Home, Focus mode, Bedtime, Remind/Delay/Lock. Desktop UI tests pass; background counting and the pause with the screen off are untested.

**Desktop playback survives a failed DNS lookup (T61):** the proxy retries a failed request (1, 3, 8 s). Tested against a local server that drops requests; needs a new Flatpak build to reach the installed app.

**Sorting for your own playlists and the Library (T62):** sort chips (playlist order, added, title, channel, shortest, longest, not watched first; Library: oldest/newest, A–Z, most videos). Display only. Android compile-only.

**Desktop minimise (T63):** Ctrl+M or swiping down on a wide video page shrinks it from the left column without jumping first.

**List rows (T65):** in rows with the thumbnail on the left, the title starts level with the thumbnail's top.

**Description links (T66):** video links open that video, "0:00" seeks, hashtags open search, links are YouTube's blue, videos/channels/social profiles are chips. Not done: Snapchat and Tumblr icons, channel pictures in chips, the panels under a description.

**Watched progress bars on every list (T71):** related videos, channel tabs and shelves, the search row, post attachments, finished downloads; lists update when the player writes the history. Shorts shelves show none.

**Channel sort with members-only videos, share without time, History search (T70)** and **"Most popular" playlist sort, Shorts prefetch, keys and one Short per scroll (T69)**; scroll thresholds not tuned on real hardware.

**Chip backgrounds, Calm Home grid, description beside the video (T67).**

**T74 · Card size and Interface size (Settings > Customize > Size).** Try Small to Extra large: Home columns, carousels and channel shelves follow; playlist pictures in channel shelves are full card width; the channel page uses more width on big windows. Interface size (90–150 %) scales text, buttons and cards on desktop only. Phone portrait stays one column. Desktop tested; Android compile-only.

**T75 · Player controls in every mode.** Redrawn; section 2 describes them. The gear holds the complete list: Quality, Speed, Captions, Sleep timer, Autoplay, and under More Repeat, Audio track, Volume boost, Caption style, Cast and Stats for nerds. In fullscreen, the title, Comments and Chapters open one dark panel beside the video, with Next in it too and the page's five tiles under the title in About. Guarded by `PlayerReachabilityUiTest` and `PlayerLookUiTest`.

**T76 · Phone landscape.** Sideways, the phone shows a slim scrollable rail (icon over name, no fold button) instead of Material's wide rail; a video opened while sideways goes straight to fullscreen; the close button leaves fullscreen but stays sideways, with the video on the left and the page on the right and no rail.

**T77 · Video three-dot menu and sheets.** A floating action sheet on a phone and a menu beside the dots or the pointer on a desktop (`VelaItemMenu`, see section 2.3), with Play next, Queue, Watch later and Download first. "Go to channel" on a collaboration opens the list of its channels, the uploader first. Most YouTube lists carry it (`VideoSummary.channels`); where one does not (NewPipe's lists, RSS, history, downloads, a channel's page), `Extractor.videoChannels` asks for it when the menu opens, without the account and for the owner's fields of the watch page only. Every bottom sheet has a round drag handle. Bottom sheets are compact: portrait bottom sheet, landscape side panel, desktop card next to the click; Quality, Sleep timer, Boost and Speed are chip grids; fullscreen description and comments panels animate and can be swiped away (video grows as the panel shrinks). Desktop video cards show a tooltip with the full title on hover.

**T78 · Desktop touchpad and wheel on rows.** Vertical wheel or swipe never moves a sideways row; shift + wheel and mouse drag do, and so does a sideways swipe. Java on Linux reports that swipe as mouse buttons 4 and 5; `SidewaysWheel` (desktopApp) turns them into Shift + wheel events, and drops the few sideways steps inside a vertical swipe.

**T80 · Faster video start and Home.** Built and tested on desktop, Android compile only. To try: a normal, a live and an age-restricted video start as before, only sooner; Home at start shows last time's videos and then the new ones, also after scrolling at once and without a network; "Mark as watched" changes an open list at once. Finding a video took 0.28 s instead of 1.23 s (median, five videos after the first, on a laptop without an account), and click to moving picture 0.7 s instead of 1.8 s (median of five). While timing, YouTube refused some addresses with 403 after many starts in a row: 4 of 14 from the whole lookup and 2 of 14 from the short one, so the short one is not the cause. Start on a phone was not timed.

**T81 · The slow spots of the check of 2026-12-26.** Built and tested on desktop, Android compile and unit tests only. Measured on a laptop: details 0.5 to 1.1 s (were 1.6 s), live videos 1.9 to 2.6 s and one of five 5.0 s (were 4.5 to 11 s), version checks at start 0 ms from the second start on. On a phone, signed in, two age-restricted videos took 26.4 and 23.9 s to find (32.5 s before), each with its details from the same run. About 11 s of that was YouTube's script puzzle, solved again for every video. The plugin of section 2.2 keeps its first half since then; it was checked with yt-dlp 2025.11.12 and 2026.10.21 and a stand-in for the JavaScript program. On the phone, with yt-dlp 2026.11.23, the account's part then took 16.5 and 16.2 s (26.0 and 23.6 s before). Both videos had the kept half, because the trial run after a yt-dlp update already prepares it. **Open:** after such an update the version in Diagnostics stays the old one until Vela is restarted (`ytDlpLabel` in `PlaybackRuntime` is read once). To try on both: a live video, and Home's next videos right after the start.

**T79 · Feed style setting (later).** A setting will switch the video feeds between the current Home list and a large-thumbnail list. Keep every feed on the shared `VideoCollection` and the shared video card, so the switch is made in one place and no screen draws its own card. Explore, Subscriptions, Search and Home already use `VideoCollection`.
