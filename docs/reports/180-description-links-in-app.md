# 180: YouTube links in descriptions open inside Vela

## 1. Summary
A video, playlist or channel linked in a description now opens in Vela instead of going to the system, which on the owner's phone led to the other (release) copy of Vela.
Named channel addresses (`@handle`, `/c/`, `/user/`, old `/Name`) are looked up and then shown. Offline tests and the Android compile pass.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| NewPipe resolving `/Zerkaa`, `/ZerkaaPlays`, `/W2S`, `/SidemenReacts`, `/KSI`, `/Vikkstar123HD`, `/@Sidemen`, `/user/KSIOlajidebtHD`, `/c/Defunctland` | all gave a `UC` channel id with 30 videos, 0.4-1.4 s | running, live, 2026-11-28 (temporary test, removed) |
| A name that does not exist | fails ("Not found", 404) | running, live |
| Named addresses read; YouTube's own pages and other sites not taken for channels | pass | running (`YoutubeLinkTest`) |
| Tapping a channel link opens its page; another site goes to the system; a failed lookup offers the browser | pass | running (`DescriptionLinkUiTest`, desktop harness, fake extractor) |
| `:androidApp:compileDebugKotlin`, `allTests test` | pass; an earlier run was cut off when the Gradle daemon disappeared (memory short), rerun with one worker | running |
| In the app | "works" (2026-11-28; platforms and checklist steps not reported) | owner, by running |

## 3. Files created/changed
- Shared: `library/YoutubeLink.kt` (`NamedChannel`), `ui/nav/Navigator.kt` (`Route.ChannelLink`), `ui/screens/ChannelLinkScreen.kt` (new), `DescriptionSheet.kt` (`onOpenLink`), `VideoScreen.kt`, `ShortsScreen.kt`, `ui/AppShell.kt`.
- `extractor-newpipe/UrlIds.kt` (named addresses).
- Tests: `YoutubeLinkTest`, `DescriptionLinkUiTest` (new).
- Docs: `CHANGELOG.md`, this report.

## 4. Decisions the spec didn't dictate
- Links in descriptions only. Links in comments, posts and a channel's About still go to the system.
- The description closes when a link opens in Vela.
- A single path segment that is not one of YouTube's own pages (and has no dot) is treated as a channel name; if the lookup fails, "Open in browser" is offered.
- A side effect: such channel addresses shared to Vela or given on the desktop command line now open too.

## 5. Known issues / unverified assumptions
- The list of YouTube's own pages is from memory; a missing one would show "could not be opened here" with the browser button.
- Resolution was checked with NewPipe only; the other sources do not resolve names.
- Old handles with a dot in a bare `/Name` address go to the browser.
- "Open in browser" on Android can still land in another installed app that claims YouTube links.

## 6. Manual test checklist
1. `./gradlew :androidApp:installDebug`, open the debug app, open a Sidemen video's description: tap "zerkaa": the channel opens in the same app; Back returns to the video.
2. Tap an Instagram or X chip: the browser or that app opens.
3. Tap a video link in a description: it plays in Vela.
4. The same on desktop (`./gradlew :desktopApp:run`, not the installed Flatpak), and in a Short's description.
