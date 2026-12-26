# Changelog

All notable changes are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow [Semantic Versioning](https://semver.org/)
(everything below 1.0.0 is a beta; up to 0.6.1 betas were numbered `-beta.N`).

## [Unreleased]

## [0.9.6]

### Changed
- On a phone, signed in, age-restricted videos start sooner from the second one on: Vela keeps the part of YouTube's player script that took longest to prepare. It is prepared again when YouTube changes the player.
- History shows at the top how many videos are saved in all. It showed only how many the page had read so far. Older history on this device now comes by itself as you scroll; the button at the end is only for older history from YouTube.

### Fixed
- The videos under "Recently watched" in the Library have the three-dot menu that videos have elsewhere, with "Remove from watch history" in it. So do "Continue watching" and "Watch later" on Calm Home, where "Continue watching" now also leaves out blocked channels.
- On a phone, Diagnostics and the Health page show the new version of yt-dlp right after an update. They showed the old one until the next start, and with automatic updates on, Vela could download the same update again.

## [0.9.5]

### Added
- "Load older from YouTube" at the end of History goes past the latest 1,000 videos of your YouTube history.
- After you sign in, Vela offers to copy the history you had without an account to the new one.

### Changed
- Signed in, Vela reads your YouTube history when the app starts. Until now it waited for you to ask. A video you remove from History is then removed on YouTube too, as the message says. "Read my YouTube history" in the settings changes this; a choice you made there stays.
- A video counts as watched by how far you got in it. Playing the same minute again and again no longer adds up to a watched video.
- Videos start about a second sooner. Vela plays as soon as YouTube has sent the video's addresses, and reads the description and the related videos meanwhile.
- A video you open no longer waits behind other loading, such as a refresh of your subscriptions.
- Signed in, Home shows the videos of last time at once when the app starts, until the new ones are there, and asks for the new ones before anything else. Not in incognito.
- What counts as watched is the same everywhere: the share you set at "Counts as watched at", in this device's history or in your YouTube history once Vela has read it. This goes for the bars on the pictures, "Hide watched videos", "Unwatched" and the suggestions on Home, "Not watched first" in playlists, and removing watched videos from Watch later. Home counted a video as watched after a few seconds, and Home and playlists did not look at your YouTube history.
- Refreshing your subscriptions asks YouTube for less: finding out how long the new videos are takes two short requests for each instead of five.
- The description, the likes and the related videos come in about half the time. Vela asks YouTube for the parts of the page at the same time instead of one after the other.
- Live videos start in 2 to 3 seconds on a computer, most of them. They took 5 to 11, because the player opened every quality first.
- Signed in, an age-restricted video goes to your account at once instead of trying the sources that cannot play it first, and its description comes with it instead of after a second round. On a phone it still takes about 25 seconds to start.
- On a computer the window shows sooner, from the second start on.

### Fixed
- What you remove from History, Downloads, a playlist or the notifications stays removed when you leave the page before the Undo message is gone. Undo works from the next page, too. A removal from History is also finished at the next start if Vela is closed before that.
- Searching History looks through all of it, not only the latest 500 watches.
- Sync between your devices no longer deletes the oldest videos of a history with more than 10,000. All your devices need this version for that.
- Sync no longer counts the time of a video several times when it runs while you watch.
- With Sync and YouTube history both on, a video you remove on one device also leaves the YouTube videos in the History of your other devices, and so does everything when you use "Clear all". Until now it came back there as "Watched on YouTube".
- "Clear all" no longer stops Sync when the next sync comes more than 15 minutes later, for example because you were offline.
- With Sync on, a device you no longer use does not bring removed videos back after 90 days, Undo reaches your other devices even when a sync ran in between, and a video you watch again after removing it stays when a device's clock is wrong.
- Lists that are open follow at once when a video is marked as watched, or when Vela has read your YouTube history. They did so only after a reload.
- Reading your YouTube history no longer leaves videos out for good. That happened when you had watched an older video again, or when an earlier read had stopped partway. The first read after this update fills such gaps, up to the usual 1,000 videos.
- On a computer, thumbnails are kept in your cache folder. They were in the folder for temporary files, which on many systems takes up memory and is emptied at every restart.
- A video you open while Vela is getting the last one back after a lost connection is no longer replaced by it. Closing the player ends the attempt, too.
- A download is no longer marked as complete with a cut-off file when joining its picture and sound failed or was interrupted. Losing the connection no longer stops the joining.
- Pausing and resuming a download quickly no longer runs it twice at once.
- The loading picture no longer stays over a video that went on by itself after a long wait.
- Sync between your devices no longer deletes the oldest of more than 1,000 searches. All your devices need this version for that.
- After you switch to another profile of your account, Home no longer shows the videos of the one before.
- "Open setting" on an age-restricted video opens the switch for such videos. It opened the list of all settings. The video plays when you come back to it with the switch on, and the button is there in full screen, too.
- After an age-restricted video, the other videos start as fast as before. For a quarter of an hour they were loaded through the slow way that only the restricted one needs, which took 5 to 15 seconds on a phone.
- When a source for videos, search or channels does not answer, Vela asks the next one after 5 seconds. It could wait for up to a minute.
- Signed in, the next videos on Home no longer wait for up to 15 seconds shortly after the start. Reading your YouTube history used up the requests that Vela allows itself in a minute; two of them are now kept for what you open.

## [0.9.4]

### Added
- Signed in, History is one list: what you watched on YouTube elsewhere stands among this device's videos, on the day YouTube gives, marked "Watched on YouTube". Choose "Update from YouTube account" in the History menu, or let Vela read it by itself with "Read my YouTube history" in the settings. A video you removed on YouTube leaves the list at the next read.
- Once Vela has read your YouTube history, removing a video from History or from Continue watching removes it on YouTube too, after the time for Undo has passed. "Clear all" clears the list in Vela only; your history on YouTube stays.
- Signed in, "Not interested" on Home also tells YouTube, after the time for Undo has passed.

### Changed
- The note before you add a Google account is much shorter and calmer. It still says that Google could limit or close the account, and that a spare one is safer.

### Fixed
- On a desktop, typing in the search field with a video page open no longer pauses, seeks, mutes or closes the video. A click on the page, or Escape, takes the cursor out of the field, and the keys are the video's again.
- Captions no longer stay over the picture while the video gets smaller: they go the moment you swipe it, stay away in the mini player, and come back when the page is open again. While your finger is down they stay hidden even if you drag the video back up, so a short swipe hides them for a moment.

## [0.9.3]

### Added
- A YouTube color scheme, with the colors of youtube.com in the light and the dark theme: black or white buttons, grey chips, blue links, and the red progress bar that ends in pink.
- Hold the Download button of a video or a Short to choose the quality, sound only or subtitles first. With a mouse, a right click does the same. A tap still downloads with your settings.

### Changed
- A new app icon on Android, Linux and Windows: the boat has its hull instead of a wave, a thicker mast, and stays clear at small sizes. The logo in the app and the notification icon match.
- The side bar of a wide window has the page's own color, in every color scheme, instead of a shade of its own.
- On a computer the thin lines that separate the side bar, the top bar and the chips from the page look the same: one soft color and one width, at any display scale.
- The soft color behind a channel's header is the color scheme's own accent, on phones too. It was mixed from two accents, which came out grey in Sakura for some channels. On a wide window it lies behind the whole top of the page, not only the channel's column.
- The opening animation is about half as long. The ship starts where Android's start screen shows it, in the same red with every color scheme, and sails off as soon as the app is ready. A tap skips it, and Reduce motion turns it off.

### Fixed
- "Most popular" in a playlist orders the whole list. In Watch later, Liked videos and your other YouTube playlists it sorted only the few videos whose view count was known. The missing counts are now read when you choose it, and a line says how many videos have none.
- Every tab of a channel page loads its next items by itself as you near the end: Videos, Shorts, Live, Playlists, Posts and the search in the channel. They stopped after the first page.
- On a desktop, the arrows for the previous and next Short stay while About or Comments is open, and the keys work there too: Space and K play and pause, Up and Down change the Short. In a small window the arrows move to the left of the picture.
- Typing in the search field on the Shorts page no longer pauses, mutes or changes the Short. A click on the Short takes the cursor out of the field, and the keys are the Short's again.
- The Shorts tab plays when it is opened from a Short of a list. The page that was left stopped it, and Space and K did nothing.
- A tab and its window are named after the Short on screen, not the first one that was opened.
- On Linux, a two-finger sideways swipe on a touchpad scrolls the rows that go sideways: Continue watching, Shorts, the topic chips, channel shelves, tabs and the rest. The arrow buttons stay, and an up or down swipe still scrolls the page.
- With a mouse, a video's full title appears after the pointer has rested on it for a moment, and goes as soon as the video moves. It popped up on every video that passed under the pointer, and scrolling a row with it open could break the window.
- The account popup closes when you choose Settings or Add account from it. With see-through bars it stayed open over the new page.
- On a desktop the description has room to be read. It opens in the column beside the video, as high as the window, instead of the low strip under the picture. "About" is there next to Up next and Comments, also in the wide view.
- Opening Vela without an account no longer waits two seconds behind the opening animation.
- On a desktop the comments of a channel's post open in a column beside the posts, as high as the page, instead of a small box over the post that showed the post again. Another post's Comments button shows its comments there, and Escape closes them.
- Channel pages on a computer with see-through bars: the tabs no longer cover the top of the channel's column. The banner is whole and wide above the tabs, the videos use the full width of the window, there is one Subscribe button instead of two, and the about text is no longer cut by rounded corners and starts in line with the name. In a narrower window the whole header stands above the tabs, as on a phone.
- On a desktop, Speed in the menu of a Short opens its slider and speeds. It opened as a thin, empty strip. Caption style under Captions opens too; pointing at it closed the list.
- With a mouse, the round highlight of a video's three dots stays inside the highlight of the video. It stuck out at the right.
- On a desktop, pressing / to search no longer types a "/" into the search box, and the box stays the same width while you search.
- With Autoplay on, a queue no longer skips every second video, and "Stop after videos in a row" counts each video once.
- On a desktop, the break reminder, the Shorts limit and Bedtime reach videos that play in a tab behind the one in front. After a Delay, "Keep watching" plays on what the limit had paused.
- When the daily Shorts limit has locked Shorts, the break reminder and Bedtime still work for the rest of the day.
- On Android, a limit that pauses a video while Vela is out of view always says so in a notification. It sometimes did not.

## [0.9.2]

### Added
- Fourteen color schemes: Aurora, Neon, Emerald, Royal, Berry, Midnight, Fjord and Clay, and the soft pastels Lavender, Rose milk, Peach, Mint, Powder blue and Butter.
- Many schemes blend two or three accent colors on the chosen tab, main buttons, the logo and the progress bar, with a soft glow at the top of the page. "Two-color accents" in Settings > Customize turns this off.

### Changed
- Vela red, Ocean, Twilight, Sunset and Gold are redrawn: clearer accents and richer pages. Gold's buttons are gold in the light theme too.

### Removed
- The color schemes Classic and Forest. Whoever used Classic gets Open water, and Forest becomes Emerald.

### Fixed
- Warnings no longer appear behind the status bar. The signed-out or paused account, "Playback may be broken" and "YouTube wants to check that you are not a robot" now start below the clock on every page, and the empty gap under them is gone. The Google sign-in page keeps clear of the status bar too.
- Settings stay where you were. Going back from a page of settings returns to the same place in the list, with your search still in the field, also on the pages inside other pages.

## [0.9.1]

### Added
- Settings > Customize > Navigation: choose where each button is. Home, Shorts, Subscriptions, Library, Search, Notifications and Downloads can be in the bottom bar (up to five), in the top bar (up to two beside your picture) or off, in any order. On a desktop the side bar takes the place of the bottom bar, has no limit, and Explore is a button there. Vela opens on the first page, and Ctrl+1 to 9 follow the order: the side bar first, then the top bar. The preview shows both bars, the blur and the moving icons.
- Settings > Customize > Navigation > Shorts: remove only the Shorts button, or turn Shorts off throughout the app.
- Settings > Customize > Size: Video lists can be Small (as before) or Large. Large puts a full-width picture above each title wherever videos are listed: Home, Subscriptions, Search, Explore, channels, playlists, History, Downloads and Up next. In a wide window History, Downloads and playlists become grids. The queue stays small, so it is easy to reorder. The choice stays on the device when you sync.
- Settings > Customize > Progress bar: eight new styles. Block, Dots and Sound wave stand still; Comet, Neon, Equalizer, Liquid and Heartbeat move while a video plays. All of them show chapters and SponsorBlock colours.
- Settings > Customize > Font: choose the letters of the whole app. YouTube style has narrow, heavy titles over Roboto, like YouTube's new look (YouTube's own font may not be shipped, so the titles are in Archivo). The others are Roboto, Inter, Nunito, Atkinson Hyperlegible, Literata and your system's font. Figtree stays the default.

### Changed
- The last button of the floating bar can stand apart, whichever it is, in place of the choice between Search and Downloads. With the full-width bar all buttons stand in the bar. The choices you made in 0.9.0 are carried over.
- On a phone Explore is always a part of Search, and the switch "Explore in Search" says so: Search opens on topics and live streams, or, when off, ready to type. If you used the full-width bar, its Explore button is gone: put Search in the bar to have it there.
- When you sync, phones and tablets share one layout of the buttons and computers another. Whether the side bar is folded stays on the device.
- The account popup is redrawn: a floating sheet on a phone, a menu under your picture on a desktop. Your other accounts are listed straight away, so one tap switches. Incognito is a switch, and while it is on the accounts are left out. Sign out is last, in red.
- About is redrawn: the logo, the version and updates on top, a link to the source code, and the open-source parts in a list of their own.
- Settings > Customize > Progress bar is tidier: the chosen style plays on a dark strip at the top, and the styles are short rows in two groups, Simple and Animated, with their pictures lined up.
- The Wave (classic) progress bar is gone. If you used it, you now have Wavy (Material).

### Fixed
- Turning subtitles on no longer freezes the picture for a moment, in videos and in Shorts. Opening a transcript has the same fix.
- "Tell YouTube what I watch" and "Mark as watched" reach your YouTube history again. YouTube had started to refuse the request Vela made first, so nothing was sent.

## [0.9.0]

### Added
- Search results and Explore now draw their videos with the same cards and rows as Home (before they still used the older cards and menu). On the results page the Shorts and channel shelves, the Shorts tiles, headings, back button and the clear-searches question use the shared components too.
- Search results: the Channels tab is flat rows with Subscribe at the end, the top channel on a phone stands on the page without a card, and the filter button shows how many filters are on (on a wide window it is a button called Filters). The filter sheet uses the app's chips and radio rows and ends in a button that says how many results are left. When filters leave nothing, the page offers Load more results and Clear filters.
- Notifications: flat rows like Home and Library, with a dot and a bold name for unread ones. Chips narrow the list (All, Unread, Videos, Downloads, Alerts). Three or more videos from one channel on the same day fold into one row that opens in place. The three dots open the shared action menu (mark as read or unread, go to the channel, that channel's bell, remove), swiping a row removes it with Undo, a failed download has Try again and a health alert has Open Health, and on a wide window shortcuts to the notification settings stand beside the list.
- Channel pages: the tabs are the same chips as Home, and the videos are Home's rows on a phone and Home's grid on a wide window. A soft wash of a colour picked for the channel sits behind the header, and once a channel has ten or more videos loaded a line says how often it posts, with a bar for each of the last twelve weeks. The folded bar keeps Subscribe. On desktop the channel's identity stays in a column beside the tabs.
- Explore uses Home's video rows too.
- Channel pages now use the app's own controls everywhere: sort chips and their menu, the page menu (an action menu, as on other pages), Shorts cards, Subscribe, the bell, the automatic-download switch, playlist and Shows rows (their left and right margins are equal now), and the Community buttons. The comments of a post open in a sheet about three quarters high, not full screen, and the chosen tab's chip scrolls into view when you swipe between tabs.
- Desktop Explore has a page title, and its topic chips start at the same edge as the video cards.
- Desktop search: the search pill in the top bar is the field itself. A click or the slash key grows it, and the recent searches, or suggestions while you type, drop under it. Up and Down move through them, Enter searches and Escape closes it. Phone: recent searches and suggestions are flat rows whose crosses and arrows line up with the page margin. Explore's topic chips look like Home's.
- Downloads on a wide window shows Quality and Size in columns.
- History, Downloads, Watch later and playlists are redrawn. Choosing videos shows a bar at the foot with Save, Download and Remove, under your thumb. A video's three dots open the same menu as everywhere else, with Remove from playlist, Move and Delete download at its end. Downloads has a storage card, a short line about why nothing moves, what needs you first, and one round button in the same place on every row. Playlists have a small cover beside the name and notices in one line. Watch later has a clock cover and Remove videos you finished.
- Library is redrawn: three shortcuts (History, Downloads, Watch later), the Recently watched shelf, and playlists as rows with a stacked cover on a phone and as cards on a big screen. Each playlist has one menu with Play all, Shuffle, Download, Share, Rename, Sync settings and Delete. New playlist opens as a sheet, and the sync line says when your account was last synced.
- Color schemes "Open water" (the new default) and, on Android 12 and later, "Material You", which takes its colours from your wallpaper.
- Settings > Customize > Size: Text size (Small to Very large, on top of the system's) and Density (comfortable or compact: lower rows and narrower margins, still big enough to tap). Both stay on the device when you sync. Card size and Interface size are there now too.
- Reduce motion (Settings > Customize > Layout): pages and lists change without sliding and loading placeholders stay still. It is also on when Android's own "Remove animations" is.
- A video's menu has "Go to channel" on every page. For a collaboration it lists every channel with its picture and subscribers, the uploader first.
- A video's menu can save to Watch later with one tap and has "New playlist". On a desktop, a right click on a video opens it at the pointer.
- Settings > Customize > Navigation: the bottom bar can be the floating one or the full-width one, with or without names, and the round button beside the floating bar can open Search, Downloads or nothing. A small picture on the page shows every choice as you make it.
- The side bar of tablets and desktop windows has History, Downloads, Watch later and your playlists, with Settings at the bottom. This can be switched off.
- The minimised video has previous and next on wide windows, and they change the video without opening its page.
- On a phone, Explore is now inside Search: the Search button shows the topics and their videos under a search field. Tap the field, or Search again, to type.
- Desktop: a wide view for the video page, with a button in the player or the T key. The video takes the whole width, and comments and chapters open beside it when you want them.
- A click on the picture with a mouse pauses and plays.
- Shorts: Subscribe beside the channel's name, and a progress line you can hold and drag.
- Shorts on a desktop: pause and volume on the picture, and arrows for the previous and next Short.
- Subscriptions: "You are up to date" stands where your last visit ended. An incognito visit does not move it.
- Subscriptions: hold a channel in the row, or right-click it, for its notifications, its groups and Unsubscribe. Hold a group to edit or delete it.
- The list of all your channels can be sorted by name, by the newest video, or by who has been quiet for long, and each channel says when its newest video came out.
- A setting that does nothing at the moment is greyed out and says what it needs, such as Pure black with the light theme. Your choice is kept.

### Changed
- On a wide window, the blocklist, the automatic downloads and the watch statistics open beside the settings list, like every other settings page.
- The Library opens faster when you have many or long playlists.
- Density (Settings > Customize > Size) now changes the spacing on every screen. Before, some pages only followed it at their edges.
- Playlist questions, YouTube feeds, your own feeds, automatic downloads, the blocklist, Health, the profile menu, About, updates and the break and bedtime reminders use the app's own controls. A new download rule is picked from a list you can search when it is long.
- Sync, Backup, Accounts, Account activity and the questions they ask use the app's own buttons, cards, dialogs and menus. Empty pages and errors look the same everywhere, and a long error is no longer cut off.
- A channel's playlist and the Recently watched shelf use the same video rows and cards as every other page. In a wide window a row's picture keeps its size.
- A channel's sort is one chip that names the order and opens a small menu, with Members only as its own on/off chip beside it. The two work together. Showing only public videos is in the same menu (Hide members only).
- Settings that do nothing in the app you are using are no longer shown: mobile data quality, the swipe gestures, volume boost, Wi-Fi only downloads, background checks and system notifications on desktop, and the yt-dlp location on Android. Their values are kept, and sync and backups treat them as before.
- "Tell YouTube what I watch" is on the Privacy page (before: Account safety).
- The menu of Customize says "Reset all of Customize", which is what it does, and it resets the minimised video's style too.
- A live video with a chat has its comments too, after the chat.
- The Shorts menu has Copy link again, and the description of a video has Copy description again.
- "Sync now" in Library says how many new videos came in.
- Recent searches have the arrow again that puts one in the search field to edit it. The desktop's search pill has it too, also on suggestions.
- A new look: white or warm near-black pages, near-black buttons, and red kept for progress, live and highlights. Text is set in Figtree and corners are rounder. Vela red and the other schemes are still in Settings > Customize.
- Home is redrawn. On a phone the feed is a list of rows, so more videos fit on the screen, under a large Continue watching; on wider windows it is a tighter grid, and a row of videos is always full before Shorts or another group starts. Every section has a clear title, the filter sits next to "All", and cards show no channel picture: click the channel's name on desktop, or use the video's menu.
- The three-dot video menu is redrawn. On a phone it is a floating sheet with Play next, Queue, Watch later and Download on top and the rest in two groups; on a desktop it is a menu beside the dots. Playlists, and hiding or blocking a channel, have their own step with a way back. The pull bar has the same room around it on every sheet.
- "Go to channel" in that menu shows the channel's picture, or two, one behind the other, for a collaboration.
- The Shorts among the videos on Home are smaller, so they no longer take up most of the screen.
- Navigation is redrawn. On a phone the bottom bar is a pill that floats over the page, with icons only and a round Search button on the right; a soft highlight slides to the tab you choose. Tablets, desktop and a phone held sideways share one side bar.
- The video page is redrawn. Under the title are the channel, five buttons that all fit on the screen (Like, Dislike, Save, Share, Download) and one card that shows the top comment and the current chapter. About, Comments and Chapters, or the chat of a live video, open in one panel under the picture, and you switch between them without closing it.
- The player is redrawn: plain icons on a soft shade, one round Play button, and a straight progress line with gaps between the chapters. While you drag, only the line and a small picture with the time and chapter are left. The other progress bar styles are still in Settings > Customize.
- The player's settings are one list in every mode and show what is chosen now. Quality, autoplay and the sleep timer are there; what is rarely changed is under More. In full screen the list is a card beside the film.
- On a desktop all player buttons are in one line.
- Subscribe on the video page keeps its place and shape when you press it. It then shows a bell; a tap opens the notification choices and Unsubscribe.
- Save, Share and the download options on the video page are redrawn like the other menus. Save shows the same list of playlists as the three-dot menu. Share opens as a small sheet, or as a menu on a desktop.
- A collaboration names its channels on the video page. A tap lists them all, each with its own Subscribe, and About shows each one with its picture.
- The page's less common actions, such as choosing a download's quality and Contribute, are in the three dots beside the title.
- Download on the video page starts at once with your download settings; "Change" in the message picks another quality or the sound only. The button shows how far it is, and a tap pauses or cancels.
- Your queue stands above Up next on the video page, with a handle to move each video, Shuffle and Clear. The Autoplay switch is there too.
- A phone held sideways and not in full screen shows the video on the left and the rest of the page on the right.
- Desktop: the side bar folds by itself beside an open video. Up next, Comments and Chapters share the right column, and the description opens under the title.
- In full screen, About, Comments, Chapters and Next are in one dark panel beside the video. About has the page's own buttons: Like, Dislike, Save, Share and Download.
- Shorts are redrawn. On a phone nothing lies on the bottom bar any more, the buttons are plain icons, and a tap on the title shows what the Short is about. About and Comments share one panel, and the three dots open the same menu as for other videos, with captions and speed in it. Sideways and on a desktop the buttons stand beside the picture.
- A Short opened from a list, such as search results, a playlist, your history or the row on Home, is followed by the other Shorts of that list. Where the bottom bar was, an arrow leads back, with the list's name and what comes next.
- Subscriptions is redrawn. The videos stand under Today, Yesterday, This week and Earlier and begin much higher on the page, with the Shorts after the first few. Channels with something new come first in the row and have a ring. "All" at its end opens every channel, and with a group chosen it is Edit.
- All channels is a place to find one: the search and the list come first. Sync, import and the notifications for all are in the three dots, or beside the title on a desktop. A tap on a bell turns that channel off or on. While the channels are fetched from YouTube, the page says so.
- Unsubscribing from the channel list happens at once and can be undone, with the notification level it had. Deleting a group works the same way.
- The group editor has the group's channels on top and Save under your thumb.
- Coming back to Subscriptions, the page is where you left it.
- Desktop: Subscriptions says when it last looked for videos, beside its refresh button. The floating button is gone there.
- Text fields and search fields are the same on every page: a search field is a pill in the colour of the chips with a clear button, a text field is a rounded card with its label inside. The one in use has a dark outline.
- Speed, caption style, volume boost and the download menus follow the new design.
- The Skip button for sponsors and other segments has a place of its own in every size of the player. It is there in full screen too.
- The replies of a comment have a small, even highlight, and "Show more comments" is a clear button under the last one.
- Links and times in descriptions and comments are in the theme's red.
- Every page has a top bar of the same height, with the title in line with the page. On a phone it no longer shows the Vela mark.
- The minimised video is a card that stands just above the bar, with the title, the channel and bigger buttons.
- Desktop: the floating video shows only the picture until the mouse is on it. It can be resized from any edge, and it remembers its corner and size on this device.
- Home says in the middle of the page when the feed could not be loaded, with Retry and Browse Explore together.
- The settings pages are redrawn: related options share one outlined card, and long descriptions are no longer cut off after three lines.
- A server address or source order that cannot work is refused when you save it, with the reason. Restoring a backup skips values this version cannot use and says how many, instead of resetting those settings.

### Fixed
- Android no longer goes back to Home when the system ends the app in the background, or when you change the font size, display size or language: the pages you were on come back. Nothing starts playing by itself, and pages visited in incognito are never kept.
- Deleting a backup and clearing the account activity ask first, and deleting a download rule can be undone.
- Changing the caption size, background or creator style in Settings, in another tab or by sync now reaches a video or Short that is already open.
- The settings search finds every setting by the title it has on screen.
- The Backup page no longer promises per-channel and per-video settings, which cannot be made yet.
- Transcript in the description did nothing in the desktop's wide view while the panel beside the video was closed. It opens the panel now, and Back closes it.
- The press highlight of a row's three dots was cut at the right edge in History, playlists, Downloads and the Library's playlist list. It is whole now, as on Home, and a test checks it.
- In History, Watch later, playlists, Downloads and the Library's playlist list the three dots stood much further from the right edge than the pictures from the left. Both sides now match, and a test keeps it so.
- A channel that YouTube lists without a name takes it from its videos at the next refresh.
- New videos show as soon as they are found, not only after their lengths are looked up.
- Channels brought in while Subscriptions was refreshing get their videos right after it, not at the next refresh.
- Hold the captions button, or right-click it, and Caption style is the first row above the languages. It was only under More in the player's settings. Shorts have it in the same place.
- A link to a Short from another app opens in the Shorts player, followed by more from that channel. It opened as a normal video.
- Shorts in your history and playlists open in the Shorts player. This works for those added from this version on.
- Beside a video that does not fill the player there is only black, also when the app opens with a paused video. The thumbnail could show there.
- The progress line of the minimised video is its lowest edge, with no pale line under it, and it hides as soon as you drag the video open.
- Back from full screen, the video page is where you left it instead of scrolled down a little.
- When the next videos cannot be loaded, the video page says so and offers Retry.
- Android: a menu opened while the phone is sideways is a card at the side of the screen, not the desktop's, and the Interface size setting no longer scales phones.
- Android: the clock and signal icons in the status bar are readable on Shorts, on the incognito bar, and when Vela's theme differs from the phone's.

## [0.8.7]

### Added
- Settings > Customize > Layout: Card size (Small to Extra large) and Interface size (90 to 150 %, desktop). Home, carousels, channel shelves and the channel page follow the card size; playlists in channel shelves are tall cards.
- The player's Settings (gear) is in every mode and holds every option in one order: Quality, Speed, Autoplay, Repeat, Sleep timer, Captions, Caption style, Audio track, Volume boost, Cast, Stats for nerds. The bottom row keeps the most used buttons, including an Autoplay switch.
- Fullscreen on a phone: Chapters open beside the picture like the description and comments; the description has Save and Share.
- Desktop: a sideways wheel or Shift + wheel scrolls rows, and video cards show the full title as a tooltip.

### Changed
- Phone landscape has a slim, scrollable navigation strip, and a video opened while the phone is sideways goes straight to fullscreen.
- The three-dot video menu is roomier, with shape-changing quick buttons; every bottom sheet has a round drag handle.
- The documentation is now one guide, `docs/GUIDE.md`.

## [0.8.6]

### Added
- Fullscreen: tap the title to open the description beside the picture, and a Comments button in the bottom row opens the comments the same way. The picture shrinks with a transition; swipe the panel sideways to close it. The title and channel are shown in the top bar.
- Menus open as a side panel in landscape, and as a card next to your click on desktop. Submenus have a Back arrow; right-click the captions button (or use the new Captions row in the player's Settings) to open captions without holding.

### Changed
- The top-left button of the player is now Minimise (it was Back). From landscape fullscreen it minimises, or closes the video, without turning the phone upright.
- Menus are more compact: Quality, Sleep timer, Volume boost, Playback speed and Caption style show their options as chips; Share is one row of tiles; Save to starts with New playlist; the video's three-dot menu has a row of four quick actions.

### Fixed
- Red watched bars were missing on older videos (for example synced from another device) because only the newest 500 history rows were read.

## [0.8.5]

### Added
- Hold the profile picture in the top bar to get a list of your accounts (tap one, or slide onto one and let go); swipe it up or down to switch to the next or previous account. The picture slides to the new account and its name shows briefly.
- Personalized notifications are real when you are signed in: Vela reads your YouTube notification inbox and notifies (in the app and in the system) only for the uploads YouTube picked for you.

### Changed
- Channel bells are now the same as on YouTube: changing one in Vela changes it on your account, and "Sync from account" brings in YouTube's bells. Setting every channel at once asks first, since each channel uses one account write.
- Signed out, the Personalized bell is shown as "In app only" (a row in Notifications, no system notification), which is what it always did. Every bell choice now says what it does.
- Every page change uses the same fade-and-slide, including tabs and the search page.

### Fixed
- The video page's comment preview showed raw HTML (`&quot;`, `<br>`) for some comments.

## [0.8.4]

### Added
- Settings > Playback & quality: "Swipe for brightness" and "Swipe for volume" turn the fullscreen edge swipes on or off, each on its own (both on by default; Android). A side that is off behaves like the middle of the picture, so a swipe down there leaves fullscreen.

## [0.8.3]

### Added
- Related videos are personalized when you are signed in: the video page shows what YouTube suggests to your account (Settings > Account safety > "Personalized related videos", on by default; never in incognito).

### Changed
- Sakura pink is cuter: candy pastel pinks, a blush page with clearly pink cards, an orchid selected tab, mint accents and a plum dark theme.

### Fixed
- The Shorts tab stayed on anonymous Shorts for the rest of the visit after one failed read of your account's Shorts (for example when the account's per-minute budget was used up); it now goes back to your Shorts a minute later.
- View counts were missing on some lists read from YouTube's newer layout (the count there carries no "views").
- The watched-progress bar now shows on related videos, channel pages, the search "From <channel>" row, post attachments and finished downloads, and lists update after you watch something.

## [0.8.2]

### Added
- Playlists: a "Most popular" sort (by views as YouTube last gave them).
- Desktop Shorts: Space/K, M, Up/Down, Left/Right and J/L keys.
- "Mark as watched" in every video's menu: the video counts as watched in the history at once (with Undo). When you are signed in, YouTube is told as well, a few seconds later, once the Undo has gone.
- Settings > Digital wellbeing: one page with "Hide related videos", "Hide comments" and "Stop after videos in a row", plus autoplay, the break reminder, Shorts, Home, Explore and DeArrow (which stay on their own pages too).
- Hide related videos: nothing recommended under or beside the video, and nothing recommended starts when it ends (also not from the notification's Next). Your queue still plays.
- Hide comments: no comments on the video page or on Shorts, and none are loaded.
- Stop after 1, 2 or 3 videos in a row: when the queue or autoplay would start one more, Vela stops and asks.
- Watch statistics (Digital wellbeing > Watch statistics): time today and in the last 7 days, compared with the week before, late-night watching, and the channels watched most. Kept on this device.
- Sorting for your own playlists: a playlist's videos can be shown by date added, title, channel, length or "not watched first". Each playlist keeps its own choice, and Play all follows it. The playlist itself, and its order on YouTube, stay as they were.
- The Library's list of playlists can be sorted by date created, name, number of videos or last video added. Watch later and Liked videos stay first.
- Digital wellbeing: Calm Home shows only Continue watching, Watch later and new videos from your subscriptions.
- Digital wellbeing: Focus mode, switched on or on a daily schedule, hides related videos and comments and calms Home (each can be left out).
- Digital wellbeing: Bedtime. In the hours you choose nothing plays by itself, Vela asks once whether to stop (with "Save for tomorrow"), and it can turn on Focus mode and a sleep timer.
- Digital wellbeing: how strict each limit is (break reminder, Shorts limit, bedtime). Remind asks; Delay pauses and makes you wait a little longer each time; Lock stops until the break, the day or the night is over. Loosening a Delay or Lock takes effect the next day.

### Changed
- Sharing a video: "Start at" is off by default.
- Shorts start faster: the next ones are looked up while the current one plays.
- Desktop Shorts: one wheel notch or touchpad swipe moves exactly one Short.
- Digital wellbeing counts time where the video plays: background listening on Android counts, and so does incognito (as time only, added to the statistics' day totals).
- Descriptions, comments and posts show links as YouTube does: blue without underline. In a description, videos, channels and social profiles are chips with an icon, and bold, italic and struck-through text keeps its style.
- A hashtag opens Vela's search for it, instead of the browser.
- Rows with the thumbnail on the left (channel videos, playlists, related videos, search, history, downloads): the title starts at the thumbnail's top edge instead of being centred beside it.
- NewPipeExtractor 0.27.1 (was 0.26.5) and yt-dlp 2026.11.23 (was 2026.10.26): Android installs the new yt-dlp by itself. The app now needs Java 17 to build (Gradle already runs on 21).

### Fixed
- Channels with members-only videos: Popular and Oldest are back, and the sort and "Members only" / "Public" can be combined (choosing Latest after a filter did nothing).
- History: the search button brings the search field into view with the cursor in it.
- Desktop: the rounded backgrounds of description chips no longer drift onto the wrong words (one sat behind a hashtag).
- Calm Home: new videos from subscriptions are a grid of cards, not rows with a huge picture.
- With related videos hidden, a wide video page shows the description in the right column instead of leaving it empty; it stays put (no drag).
- A link to another video in a description no longer jumps the current video to 0:00: it opens that video (at its moment, if it names one). A "0:00" timestamp seeks to the start instead of reloading the video.
- Desktop: minimising the video page in a wide window (Ctrl+M or swiping down) no longer makes the video grow to the window's width first. It now shrinks from where it is into the mini player, with the related videos fading in their column.
- Desktop: a video no longer stops with "chunk request failed" when one name lookup or connection to YouTube's video server fails. Vela tries again after 1, 3 and 8 seconds while the buffer keeps playing.

## [0.8.1]

### Added
- Android: the picture-in-picture window has a music button that closes it and keeps playing in the background. It follows the chosen icon theme.
- Android: the notification, lock screen and quick settings players have a Next button: the queue's next video, else the first related one.

### Fixed
- Android: the system's media players showed no thumbnail and no channel name.
- Android: play, pause and next did nothing from other apps' media players, such as a launcher's.

## [0.8.0]

### Added
- Icon themes: Customize has "Icons", with Material (as before, and the default), Material Rounded, Fluent and Phosphor, the last in four line weights.
- Home can be hidden (Customize > Navigation bar): Vela then opens on Subscriptions, and Home's feed is not loaded.

### Fixed
- Settings that arrived through Sync, or from a restored backup, only took effect after a restart or another change.
- In a narrow desktop window with translucent bars, the page's refresh button sat under the bottom bar.

### Changed
- Translucent bars now show the page through them almost everywhere, not only on Home, Explore and Subscriptions: under the bottom bar on every list page, under the headers of channels, History, playlists, Downloads, Search and Settings, and under the desktop's top bar.
- The app is smaller: it carries only the icons it uses instead of Google's whole icon library.

## [0.7.1]

### Added
- A custom YouTube feed's "Edit" also has "Change what it shows": change its description and YouTube picks the videos again (it may rename the feed).

## [0.7.0]

### Added
- Signed in, Home can make a custom feed on YouTube from your description ("New feed" > "On YouTube"), and rename or delete your custom feeds ("Edit" beside the open one).
- Your own feeds on Home: "New feed" in the chip row makes one from search words, channels to include or leave out, length, age, live only and hide watched. They work signed out, are carried by backup and Sync, and are hidden in incognito.

### Changed
- Simpler version numbers: this is 0.7.0, shown as "beta"; 1.0.0 will be the first official release. The "Offer beta versions" switch is gone: every release is offered.

### Fixed
- Linux packages: an installed .rpm or .deb did not update from one beta to the next, because they all had the same package version.

## [0.6.1-beta.9]

### Added
- Android incognito: a second share entry, "Vela (incognito)", opens a shared link in incognito; the screen is left out of the recent-apps view; the keyboard is asked not to learn from what you type.
- Videos removed from Continue watching stay removed on your other devices too, with Sync's "Watch and search history".
- "Sync from your account" can also remove channels you no longer follow on YouTube ("Also remove unfollowed channels", off unless you switch it on). A backup is made first, and nothing is removed if the list from YouTube looks incomplete.

### Changed
- The start-up animation is about half as long: about a second when the app is ready, about two at most.
- Desktop uses less memory: video is decoded with at most six threads, and on Linux memory that has been freed is handed back to the system after a video is closed and every few minutes.

### Fixed
- A YouTube link in a comment, a community post or a channel's About opens inside Vela, as description links do.
- New group and Edit group can show only the selected channels, and their search ignores accents ("pokemon" finds "Pokémon").
- Blocking a channel also takes its newest Shorts out of the Shorts rows already on Home.
- Incognito: Home no longer shows "Continue watching", "New from your subscriptions" or their Shorts; a card says so, with Search and Explore.
- A video could stop after about a minute: one of Vela's sources gave addresses YouTube cuts off, and they were used all the same. Vela now checks them first and goes on to the next source.
- Desktop: a video could stop with "command seek failed" when something skipped ahead while it was still opening, such as SponsorBlock at a segment right at the start.
- Adding many videos to a synced playlist: when YouTube refused part of them, the ones it had already taken were removed here too until the next sync, and could be sent twice.
- Android: a waiting playlist change could be sent twice, adding a video twice on YouTube.
- A synced playlist deleted while the hourly limit was reached came back at the next sync and stayed.
- Incognito: scheduled playlist sync, the history read, waiting playlist changes, background downloads and the background feed check no longer use your account while it is on.
- Opening the search field on a results page (with "/" or the search pill) puts the cursor after the query, not before it.
- Linux: emoji in titles, channel names, descriptions, comments, community posts and live chat are drawn in colour; many came out as black and white outlines.
- Sync: closing Vela while a sync was writing changes could later overwrite a newer change from another device, or stop Sync with its data protection warning. The next sync now finishes the writing.
- Android: a sync running in the background makes the same safety backup first as one in the app.

## [0.6.1-beta.8]

### Added
- Continue watching: a card's "..." menu also has "Remove from watch history" (with Undo), which deletes every watch of that video on this device.
- Incognito. While it is on, no history, searches or resume positions are saved, nothing is told to YouTube about what you watch, and no request uses your account; it does not hide your IP address.
  - Turn it on for the whole app from the profile menu. It stays on, also after a restart, until you turn it off.
  - Android: "Open in incognito" on a video turns it on and plays the video; a bar with Exit shows on every screen, and coming back after 30 minutes asks whether to stay.
  - Desktop: "Open in incognito tab" and Ctrl+Shift+P open incognito tabs, marked in the tab row; other tabs carry on as usual.
- A YouTube video, playlist or channel linked in a description opens inside Vela, including `@handle`, `/c/`, `/user/` and old-style channel addresses (which now also open when shared to Vela).
- Updates from inside the app. Vela asks GitHub at most once a day whether a newer release exists and says so; "Download and open" saves the file for your system, checks it against the release's checksums and opens it. Android asks you to allow installing and to confirm; on desktop you install the package or unpack the archive. A copy installed with Flatpak or run from source gets a link to the release. Settings > Updates switches the check or beta versions off; About has "Check for updates".
- New group and Edit group have a search field for your channels. Ticks stay while you search, "Select shown" ticks only what the search found, and a group's channels are listed first.

### Fixed
- Watched progress in History and playlists, in the mini player and in the floating player has the same colour as on video cards and the seek bar (red in Classic).
- Signed in, subscribing and unsubscribing from a channel page, from the channel card in search and from the channel list now reach YouTube too, as from the video page; a refusal puts the list back.
- Account changes held back by the hourly limit (subscriptions and ratings) are kept when Vela is closed, are sent for the account they were made on, and say so if YouTube keeps refusing them. "Sync from your account" no longer brings back a channel that is waiting to be unsubscribed.
- A link with a timestamp opens the video at that time, also when it was not playing yet.
- A video removed from Continue watching no longer comes back because the player was closed after a restart. A video that was loaded but never played adds nothing to the history.
- Continue watching no longer loses an unfinished video after many later ones, and leaves out videos of up to 3 minutes (Shorts among them), blocked channels and words, and what was hidden from Home.
- Continue watching and resuming agree: a video counts as finished in its last 10 seconds, or past 90 % with 3 minutes or less left.
- Social handles in video descriptions ("Twitter: someone" and the like) are links to the profile again, shown as chips with each network's own icon; they appeared as plain text.
- Android: a video could fail to play through your account with "Requested format is not available"; Vela now asks YouTube a second way when the first offers nothing to play.
- The player's error message and its buttons are readable over any thumbnail and stay inside the picture, and the account's reason is no longer cut off inside a word.

## [0.6.1-beta.7]

### Added
- A YouTube playlist opens with a header: cover, title, owner, number of videos and views, and the description; Play all, Shuffle, Download all and Share; and a menu with "Add all to a playlist", "Open in browser" and "Refresh". On a wide window the header stands beside the list. Playlists in your library have the same header.
- Save somebody else's playlist to your library, on this device or, with "Sync with my YouTube account", in your YouTube library too. It follows the original: the owner's changes arrive when you open it or sync, you cannot edit it, and your copy stays if the original disappears. Removing it can remove it from your YouTube library as well. Playlists you save on youtube.com appear at the next sync, and leave when you remove them there. Saved playlists are in backups and device sync.
- Play all queues the later pages of a long playlist as they arrive; Shuffle, Download all and Add all read the whole playlist first and ask before going on with only part of it.

### Changed
- The sheet that saves several videos at once can make a new playlist.

### Fixed
- The icons of the bottom bar and the side rail were drawn black, so they could not be seen in the dark theme.
- Syncing with YouTube brought other people's playlists from your library in as your own, editable ones; they are saved playlists now, and any already brought in are converted at the next sync.
- Syncing with YouTube read no videos from Liked videos and from other playlists in YouTube's newer page layout; both layouts are read now, with their further pages. A page Vela cannot read is reported as a failed sync instead of an empty playlist.

## [0.6.1-beta.6]

### Added
- Home shows YouTube's own groups (rows about a game, rows of Shorts and the like) as titled rows where YouTube puts them, in All and in every chip. Settings > Home > "YouTube's groups on Home" hides them (synced and backed up); rows of Shorts follow the Shorts setting instead.
- Customize > Progress bar > Lightning: a seek bar drawn as an electric arc from the playhead.
- A "Gold" colour scheme.
- The health screen checks YouTube's Shorts feed.
- The chosen "Region for content" shows as a small code beside the app's name (on Home; on every page in the desktop bar).

### Changed
- The Shorts tab shows YouTube's recommended Shorts: your account's when signed in, the general ones when not, and Shorts from channels if neither can be read. A Short tapped in a row on Home plays the rest of the row and carries on from there. Blocked channels, words and keyword rules are applied, and blocked Shorts are passed over.
- A Short starts without waiting for its channel name, which appears a moment later.
- Signed in, Vela's own Shorts shelf on Home gives way to YouTube's rows of Shorts.

### Fixed
- Videos in YouTube's groups are no longer mixed, untitled, into your Home feed.
- Signed in, Home follows "Region for content"; it always asked for the United States. Changing the region reloads Home and Shorts.
- Videos in your history that had a title but no channel get their channel.
- The colour scheme cards showed light colours in a dark theme on Linux.

## [0.6.1-beta.5]

### Added
- Explore is a tab (Home, Shorts, Subs, Explore, Library). Its pills have icons: Gaming, Podcasts, Music, News, Sports, Movies, Learning, Cooking, Tech and Live (last). Gaming, Podcasts and Live show YouTube's own lists; the rest are searches.
- Home shows YouTube's own chips for your feed (All, your custom feeds, topics, Live, Recently uploaded, Watched, New to you, ...), each with its own endless list. A Filter button (Unwatched, Under 10 min) narrows whichever list is open. Settings > Home can turn YouTube's chips off.
- Customize > Navigation bar: a switch for Explore in the bar, a link to the Shorts setting, names under the icons on or off, animated tab icons (the tapped icon pops and settles), and "Translucent bars": the page scrolls under the top bar, Home's chips, the mini player and the bottom bar, blurred (Android 12+ and desktop; older Android gets a tint).
- Signed out, Home shows the shelves that work without an account and a sign-in card.

### Changed
- Signed in, Home is your account's feed only and scrolls without end; Trending is no longer added to it. The "Home shows" setting is gone.
- Ctrl+1..9 follow the visible tabs, so with Explore on Ctrl+4 is Explore and Ctrl+5 Library (turn Explore off to get the old numbers).
- Vela now includes the Haze library (Apache-2.0) for the blur, and Compose Multiplatform is 1.12.2.

### Fixed
- Videos from your subscriptions (Home's "New from your subscriptions" and the Subs page) show their length.
- "Trending" only ever showed live streams, because YouTube no longer has a Trending page; that list is gone and Live now shows real live streams with their LIVE badge.

## [0.6.1-beta.4]

### Added
- Playlists are one thing now: each is either on this device only or synced with your YouTube account, chosen by one box ("Sync with my YouTube account") when you create a playlist and in its "Sync settings". Synced playlists work both ways: saving or removing a video here is sent to YouTube, and changes made on YouTube come here. Changes the hourly limit holds back are kept and sent later, even after a restart.
- One Watch later. It stays on this device until you tick the box on it; then both lists are merged and everything ends up in both places. The separate "Watch later (YouTube)" copy is gone.
- YouTube holds 5000 videos per playlist. Videos that do not fit stay here, marked "Not on YouTube", and one button adds them to another synced playlist or to a new one.
- Settings > Playlists & YouTube: when synced playlists are read from your account (off, on request, at start, every 6 hours) and whether new playlists start synced.
- Adding or removing a video from a playlist shows a toast with Undo.
- Liking or un-liking a video updates your Liked videos list straight away.
- Desktop: on a results page the top bar's search box shows what you searched; clicking it or pressing `/` opens the search page with that text ready to edit.

### Changed
- "Sync account playlists" is now "Sync with YouTube". Playlists synced with your account are no longer part of Sync between devices (they come from YouTube), and the backup keeps only the videos that never reached YouTube from them.
- Old copies of account playlists become synced playlists. Nothing is deleted when updating; videos saved here that YouTube may not have are sent on the first sync. A backup of the database is kept next to it before it is updated.

## [0.6.1-beta.3]

### Added
- A floating video window as an alternative to the mini bar (Settings > Playback > Minimised video: Automatic, Mini bar, Floating window). It can be dragged (it settles into the nearest corner) and resized, shows its buttons on hover, and opens into the video page with the same animation as the mini bar. Automatic is the bar on a phone and the floating window on a computer. The choice is kept on each device and is never synced or backed up.
- Desktop: Ctrl+X closes the video (playing or paused, in the mini player or on the video page) with an Undo, and the video page's top bar has a cross beside the back arrow that does the same.

### Fixed
- Playlist pictures in Search were far larger than on the channel page on a wide window; both are now capped at the same size.
- A channel's Playlists tab shows its sort choices as pills (like Videos) instead of a dropdown.

## [0.6.1-beta.2]

### Added
- Continue watching: a card's "..." menu has "Remove from Continue watching" (with Undo). The video stays in your history and comes back to the shelf when you watch it again and leave it unfinished.

### Fixed
- Windows: downloads that merge video and audio failed because ffmpeg was missing. The Windows package now includes ffmpeg, and the "ffmpeg not found" message names the right install command for your system.

## [0.6.0-beta.2]

### Changed
- Desktop: Ctrl+1-9 open the navigation items (and minimise a playing video); jumping to a window tab moved to Alt+1-9. The plain number keys jump to a tenth of the video again.

### Fixed
- Video keys: Ctrl, Alt or Meta combinations (Ctrl+K, Ctrl+F, Ctrl+Left...) no longer trigger the player's plain-key shortcuts.
- Release workflow: a failure of GitHub's attestation service no longer stops the release (it now only warns).

## [0.6.0-beta.1]

### Added
- Sync between your devices (Settings > Sync between devices): subscriptions and groups, playlists and Watch later, watch and search history, the blocklist, settings and look, and (optional, off by default) your Google sign-in with each account's own data. Connect over the same Wi-Fi (no extra app), through a shared folder (Syncthing, Dropbox, Nextcloud...) or through online storage (WebDAV: Koofr, Nextcloud, Synology...). Everything is encrypted with a sync code before it leaves a device. Choose how often it syncs and "Only on Wi-Fi"; a failed sync retries by itself.
- Automatic backups (Settings > Backup & restore): a daily copy, one before the first sync and one before a large sync change, optionally also to a folder of your choice, with a list to restore from.
- Cast to a TV (DLNA/UPnP) from the player.
- Desktop shortcuts: Ctrl+M minimises the video to the mini player and brings it back, Ctrl+H opens History, Ctrl+1-9 open the matching item of the navigation bar (and minimise a playing video; Alt+1-9 jump to a tab). A "/" key hint in the top search bar.

### Changed
- Shorts has two choices, Hide or Show (the old "Separate tab" became Show).
- Desktop: the channel search result and the channel page use YouTube-like wide layouts; the search page is a centred column that opens with a short cross-fade; the video page picture has softly rounded corners.
- The "on" state of the caption, cast and sleep-timer buttons over the video is red in Classic and readable in every colour scheme.
- Desktop file pickers (sync folder, cookie file, download folder, backup) use the system's native dialog when available.
- Ctrl+1-9 used to jump to a window tab; that is now Alt+1-9, so Ctrl+1-9 can open the navigation items. The plain number keys still jump to a tenth of the video.

### Fixed
- Backups no longer contain this device's own sync and backup folder settings.

## [0.5.0-beta.4]

### Fixed
- Flatpak: videos did not play ("command loadfile failed: invalid parameter"): the bundled mpv is older than the one on Fedora; loading a video now also works with mpv before 0.38.

## [0.5.0-beta.3]

### Added
- Linux: a Flatpak bundle (`Vela-<version>-linux-x86_64.flatpak`) in every release.
- Desktop: every tab has its own player, like a browser; tabs show what is open in them, and a tab keeps its pages (no refetch) when you come back.
- Desktop: a top bar on every page (menu, Vela logo to Home, search, notifications, profile), a rebuilt side bar, and a Classic (YouTube-like) colour scheme.
- Desktop: real full screen for videos, Ctrl+R to refresh any page, "/" to search, number keys 0-9 and Home/End to jump in a video, round scroll arrows on every horizontal list.
- Tell YouTube what I watch (Settings > Privacy, off by default): adds what you watch to your YouTube history. Not yet tried against a real account.
- Social links in video descriptions with icons, and selectable description text.

### Changed
- Sakura and the other pink colour schemes are softer. Creator-styled captions (a chat shown at the side) are placed on the right, as YouTube does.
- Horizontal lists no longer take the vertical scroll away from the page.
- Choosing Home or a channel that is already open under the video page now minimises the video.

### Fixed
- Keyboard shortcuts keep working after the player's controls fade away.
- A black strip at the bottom of a window restored as maximised.

## [0.4.0-beta.1]

### Added
- Color schemes under Customize: Vela red, Sakura pink, Ocean, Forest, Twilight and Sunset, each in light, dark and pure black.
- Hide-on-scroll options: Home's filter chips (on by default), the bottom bar and a channel's tab row slide away while scrolling down and return on scrolling up.
- Members-only videos: a "Members only" badge, and a setting (per channel too) to hide them.
- Channel pages: videos and playlists as YouTube-style rows with a three-dot menu, a full-width Subscribe button, and refresh that keeps the chosen sort.
- Subscriptions: "Sync from your account" on the Channels page.
- Keep the screen awake while a video plays (Android and Linux).
- Search start page shows only recent searches, each with an arrow that puts it in the search field.

### Changed
- The dark theme is livelier: surfaces carry the scheme's tint, and Vela red's dark theme has a brighter accent.
- Channel and profile pictures are round again; filter pills no longer show a check mark (no more width jumps).
- "N hidden by your filters or blocklist" on Home is now a short toast after a refresh.
- After a restart the last video stays in the mini player, paused, instead of playing by itself. Toasts (such as Undo for a closed player) can be dismissed.

### Fixed
- Opening a channel from Home no longer says "This channel could not be found" for feed videos without a channel link.
- Notifications are only made for videos published in the last three days from channels already followed, not for a new channel's old videos.
- Comments show placeholders while another sort order loads.

## [0.3.0-beta.1]

### Added
- Play queue: "Play next" and "Add to queue" in a video's menu, an "Up next" list on the video page that you can reorder by dragging, remove from or clear (with Undo), and Shuffle; Shuffle also on playlists; a Repeat switch in the player.
- Seek bar previews: dragging the seek bar shows the picture for that moment.
- Player gestures in fullscreen: swipe the left side for brightness (past the bottom returns to the system's auto brightness) and the right side for volume; pinch to zoom the picture to fill the screen.
- Caption style: size, background (outline, shade or solid) and a switch for the creator's own style. Captions now keep their creators' colours, bold and position, so chat-style captions (a streamer's Twitch chat, say) appear where they were authored.
- Volume boost (Android): +3, +6 or +9 dB for quiet videos.
- Take a break reminder and a daily Shorts limit, both off by default.
- One blocklist for channels and title words, applied to Home, Search, Explore, Subscriptions, Related, the Shorts player and notifications; copy and paste it to share.
- Subscription groups: filter the Subscriptions page, its channel strip and its Shorts by a group; add a channel to groups from its page.
- Shorts player: a three-dot menu (also by holding the picture) with Description, Captions, Playback speed, Save to, Copy link, Go to channel; Shorts opened from a channel now play that channel's Shorts in order.
- Channel pages: @handle and video count, a clearer open tab, a calm "Vela can't show this tab yet" state with Open in browser instead of an error, and animated swiping between tabs.
- Mini player: swipe it down or sideways to close it (with Undo); tapping the tab you are on scrolls to the top.
- Pure black (AMOLED) theme switch under Customize.

### Changed
- Thumbnails that run edge to edge are square, others use smaller corners; LIVE and SHORT badges are readable in dark theme; unselected chips have an outline.
- The Shorts player's buttons and captions are easier to read.

### Fixed
- Videos opened from a link had no title in Continue watching, History, the mini player and notifications; they are looked up now and old entries are repaired.
- Topic ("Artist - Topic") channels showed no content: their albums are listed as playlists.
- Channel sort chips did not show which one was selected; "Joined Joined" in About; the Store tab that could never load is gone.
- Scrubbing a long video could crash the app.

## [0.2.0-beta.1]

### Added
- Material 3 Expressive throughout: one red theme (light, dark or system), expressive navigation bar and rail, large collapsing app bars, segmented lists, morphing buttons and chips, wavy progress and loading indicators.
- Redesigned Settings (two panes on wide windows), Library, History, Downloads, playlists, Search (result types, filters sheet, a mixed "All" page with a channel card and Shorts blocks), Subscriptions (the Following strip, an All channels page with a bell per channel), the video page, description sheet, player controls, comments and the Shorts player.
- Notifications: a bell in the top bar opens a feed of new videos from your subscriptions, finished downloads and health alerts; each channel has an All / Personalized / None bell next to Subscribe; a background check runs every few hours on Android.
- Wavy (Material) seek bar, the new default; the earlier styles remain in Settings > Customize.
- A new app icon.
- Downloads waiting for Wi-Fi now explain why and offer "Use mobile data" and a shortcut to the download settings.
- Download is a split button on the video page (start now, or choose quality).

### Changed
- Palettes, fonts, icon packs, shapes and glass settings were removed in favour of the single Material 3 Expressive look (the theme and progress bar choices remain).
- Switching tabs is a quick cross-fade; the player sheet and the mini player redraw far less while playing, dragging or paused.
- Opening Shorts clears the mini player instead of leaving it docked.
- Video descriptions from sources that return HTML now show plain text with real links.
- Release builds from CI are always signed (see docs/GUIDE.md) and the release is published, not left as a draft.

### Fixed
- Playback failed with a 403 for signed-in users because yt-dlp picked a client whose links need a PO token; Vela now asks for the web_safari client.
- Search results opened scrolled down because the list anchored on its footer.
- The comment placeholder looked like a video card.

## [0.1.1-beta.3]

### Added
- Keyboard: `j` / `l` seek 10 s back / forward, `k` play/pause, `c` captions (with the existing `m`, `f`, Escape, space and arrows).
- Desktop: a refresh button (bottom right) and Ctrl+R on Home, Explore and Subscriptions, which have no pull to refresh there.
- Dragging the mini player up pulls the video page up with your finger; its picture grows from the mini player's picture as you drag (a tap animates it).

### Fixed
- The Linux .rpm/.deb carried the default Java icon (jpackage replaced it); it now ships the Vela icon.
- Keyboard shortcuts keep working after the player's buttons fade out (focus is taken back).
- Desktop: the playback keys (Space, j/k/l, m, c, f, arrows) only act on the video page, not while the mini player or PiP is showing over another page.
- Desktop fullscreen: the controls hide again after a moment and a tap toggles them (the hidden pointer made Compose replay a hover event that showed them again).
- Desktop fullscreen: the mouse pointer hides together with the controls and returns when the mouse moves.
- Desktop: holding Space for fast playback works in fullscreen and on the video page (a clicked button no longer takes the key; X11's key-repeat release/press pairs no longer end the hold), and "2× speed" shows while it is held, for the keyboard as for a screen hold.

## [0.1.0-beta.2]

### Added
- Channel Videos can be sorted by Latest, Popular or Oldest over the whole channel (sorted by YouTube), not just the loaded videos.
- Setting "Region for content" (Home page of Settings).
- Share in every video's three-dot menu; on desktop it copies the link ("Copy link"), as does Share on the video page.
- YouTube links open in Vela: Android "open with" and share, `vela <link>` on Linux (a running Vela receives it), and pasting a link into Search.

### Fixed
- Desktop: the player's menu buttons (volume, captions, quality, speed, sleep, fullscreen) were missing in the windowed player.
- Desktop: the window class is now `Vela`, so the dock shows the Vela icon instead of the Java one; all icon sizes are sent.
- The play/skip buttons no longer overlap the buffering spinner.

### Changed
- The video page grows out of the mini player when it is opened from it.

## [0.1.0-beta.1]

First public beta. Android is the primary platform, Linux is supported, Windows is experimental.

### Watching
- Home (account recommendations or Trending), Explore (Trending and topics), Search (videos, channels and playlists, with length and sort filters, suggestions), channels (Home, Videos, Shorts, Live, Playlists, About), playlists, Shorts player, live streams with chat and replay.
- Playback with Media3 (Android) and libmpv (desktop): quality and codec choice, captions, audio tracks, speed, sleep timer, chapters, previous/next, autoplay, mini player (card or picture-in-picture), fullscreen, Picture-in-Picture.
- SponsorBlock, Return YouTube Dislike and DeArrow as separate, switchable modules.

### Reliability
- A fallback chain of sources for every video: anonymous NewPipeExtractor first, an alternate client, yt-dlp, and a signed-in account only last. The chain remembers what works, shows which source served a video and why the others failed (Health and diagnostics), and runs health checks.
- yt-dlp on desktop is found on the system or kept up to date by the app (SHA2-256SUMS verified, rolled back if the check fails); on Android it is embedded.
- Signed remote configuration to adjust client profiles and canary videos without a new build (off until a URL is set).

### Accounts and safety
- Optional Google accounts (cookie import or web login), several accounts, per-account data. A governor paces every account request, budgets writes, and a kill switch pauses the account. Credentials are kept in the platform secret store (Android keystore-backed storage, libsecret or an encrypted file on Linux, DPAPI on Windows).
- Age-restricted playback is off by default.

### Offline and data
- Downloads with quality choice, queue, pause/resume, storage cap and automatic download rules; history, subscriptions, playlists and watch later stored per account on the device; backup and restore.

### Customisation
- Looks: colour palettes, light/dark/pure black, several icon packs, fonts, corner radius, glass effects, bar styles, tab selection and order, performance mode.
- Keyboard shortcuts and media keys (MPRIS) on desktop.

### Packaging
- Android APK (arm64-v8a), Linux .deb, .rpm and portable tarball, Windows .msi and portable zip (experimental).

[Unreleased]: https://github.com/greenaltambe/Vela/compare/v0.9.6...HEAD
[0.9.6]: https://github.com/greenaltambe/Vela/compare/v0.9.5...v0.9.6
[0.9.5]: https://github.com/greenaltambe/Vela/compare/v0.9.4...v0.9.5
[0.9.4]: https://github.com/greenaltambe/Vela/compare/v0.9.3...v0.9.4
[0.9.3]: https://github.com/greenaltambe/Vela/compare/v0.9.2...v0.9.3
[0.9.2]: https://github.com/greenaltambe/Vela/compare/v0.9.1...v0.9.2
[0.9.1]: https://github.com/greenaltambe/Vela/compare/v0.9.0...v0.9.1
[0.9.0]: https://github.com/greenaltambe/Vela/compare/v0.8.7...v0.9.0
[0.8.7]: https://github.com/greenaltambe/Vela/compare/v0.8.6...v0.8.7
[0.8.6]: https://github.com/greenaltambe/Vela/compare/v0.8.5...v0.8.6
[0.8.5]: https://github.com/greenaltambe/Vela/compare/v0.8.4...v0.8.5
[0.8.4]: https://github.com/greenaltambe/Vela/compare/v0.8.3...v0.8.4
[0.8.3]: https://github.com/greenaltambe/Vela/compare/v0.8.2...v0.8.3
[0.8.2]: https://github.com/greenaltambe/Vela/compare/v0.8.1...v0.8.2
[0.8.1]: https://github.com/greenaltambe/Vela/compare/v0.8.0...v0.8.1
[0.8.0]: https://github.com/greenaltambe/Vela/compare/v0.7.1...v0.8.0
[0.7.1]: https://github.com/greenaltambe/Vela/compare/v0.7.0...v0.7.1
[0.7.0]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.9...v0.7.0
[0.6.1-beta.9]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.8...v0.6.1-beta.9
[0.6.1-beta.8]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.7...v0.6.1-beta.8
[0.6.1-beta.7]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.6...v0.6.1-beta.7
[0.6.1-beta.6]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.5...v0.6.1-beta.6
[0.6.1-beta.5]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.4...v0.6.1-beta.5
[0.6.1-beta.4]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.3...v0.6.1-beta.4
[0.6.1-beta.3]: https://github.com/greenaltambe/Vela/compare/v0.6.1-beta.2...v0.6.1-beta.3
[0.6.1-beta.2]: https://github.com/greenaltambe/Vela/compare/v0.6.0-beta.2...v0.6.1-beta.2
[0.6.0-beta.2]: https://github.com/greenaltambe/Vela/compare/v0.6.0-beta.1...v0.6.0-beta.2
[0.6.0-beta.1]: https://github.com/greenaltambe/Vela/compare/v0.5.0-beta.4...v0.6.0-beta.1
[0.5.0-beta.4]: https://github.com/greenaltambe/Vela/compare/v0.5.0-beta.3...v0.5.0-beta.4
[0.5.0-beta.3]: https://github.com/greenaltambe/Vela/compare/v0.4.0-beta.1...v0.5.0-beta.3
[0.4.0-beta.1]: https://github.com/greenaltambe/Vela/compare/v0.3.0-beta.1...v0.4.0-beta.1
[0.3.0-beta.1]: https://github.com/greenaltambe/Vela/compare/v0.2.0-beta.1...v0.3.0-beta.1
[0.2.0-beta.1]: https://github.com/greenaltambe/Vela/compare/v0.1.1-beta.3...v0.2.0-beta.1
[0.1.1-beta.3]: https://github.com/greenaltambe/Vela/compare/v0.1.0-beta.2...v0.1.1-beta.3
[0.1.0-beta.2]: https://github.com/greenaltambe/Vela/compare/v0.1.0-beta.1...v0.1.0-beta.2
[0.1.0-beta.1]: https://github.com/greenaltambe/Vela/tag/v0.1.0-beta.1
