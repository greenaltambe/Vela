# 178: Social handles in video descriptions are links again

## 1. Summary
NewPipe returns each handle ("Twitter: someone") as a link with the real profile address; Vela's mapping turned the description into plain text first, which dropped those addresses.
The mapping now keeps YouTube's HTML, so the existing link and chip rendering gets it. Offline tests and the Android compile pass.

## 2. Verification
| check | result | verified-by |
|---|---|---|
| Raw NewPipe description (`fTGa8HIsoyg`, the plan's sample channel) | `<a href="https://twitter.com/defunctland">Twitter: defunctland</a>`; the old mapped text had no address | running, live, 2026-11-28 |
| After the fix, three videos of that channel: Patreon, Facebook, Twitter, Reddit | all resolve to the real profile address | running, live |
| yt-dlp 2026.11.23, same video | plain text with full addresses (already clickable) | running, anonymous |
| Named links kept, `\r` removed, chip handle and network found; mapping keeps HTML | pass | running (`DescriptionTextTest`, `StreamMappingTest`) |
| `./gradlew allTests test :androidApp:compileDebugKotlin` | pass | running |
| The links in the app | "links do work" (platform not stated); icons looked wrong, see report 179 | owner, by running |

## 3. Files created/changed
- `extractor-newpipe/StreamMapping.kt` (description kept as HTML).
- Shared: `extractor/DescriptionText.kt` and `library/DescriptionText.kt` (carriage returns removed), `downloads/OfflineCollector.kt` (chapters read from plain text).
- Tests: `DescriptionTextTest`, `StreamMappingTest`.
- Docs: `CHANGELOG.md`, the plan's status, this report.

## 4. Decisions the spec didn't dictate
- Option 1 of the plan (keep the links); no guessing of addresses from "Network: handle" text.
- YouTube's carriage returns beside line breaks are removed (28 across the three sampled descriptions' raw text).
- "Copy description" copies the text as shown, without the hidden addresses (as before).

## 5. Known issues / unverified assumptions
- Downloads made before this keep the stored plain text, so their handles stay unlinked offline.
- The alternative client's descriptions were not sampled.
- A temporary live test was used for the sampling and removed.

## 6. Manual test checklist
1. Open "Defunctland: The History of Tomorrowland 1955", open the description: Patreon, Facebook, Twitter and Reddit show as chips; each opens the right page. Phone and desktop.
2. Open a video with timestamps in the description: tapping one still seeks, and chapters still show on the seek bar.
3. Line spacing in a few descriptions looks normal.
4. Copy a description and paste it: no HTML tags.
