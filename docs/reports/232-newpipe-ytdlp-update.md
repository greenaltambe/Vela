# 232 · NewPipeExtractor 0.27.1 and yt-dlp 2026.11.23 (T60)

## 1. Summary
NewPipeExtractor goes from v0.26.5 to v0.27.1, and the verified yt-dlp goes from 2026.10.26 to 2026.11.23. On Android, the app installs this
yt-dlp by itself. NewPipe 0.27 is built for Java 17, and Gradle refuses it in a Java 11 module, so every module now targets Java 17 (CI and the
build already run on JDK 21). NewPipe removed its Android and iOS clients: Vela's user-agent branches for their stream URLs are gone. Its
`Description` is now a record with a `Type` enum (only tests used the constants).

## 2. Verification
| Check | Result | How |
|---|---|---|
| Newest releases | NewPipeExtractor v0.27.1 (2026-11-10), yt-dlp 2026.11.23 (2026-11-23) | GitHub release API, run 2026-12-05 |
| yt-dlp download | checksum matches `SHA2-256SUMS` | run |
| v0.27.1 in a Java 11 module | refused: "only compatible with JVM runtime version 17 or newer" | run |
| `:extractor-newpipe:test` on v0.27.1 | 51 of 51 pass | run |
| `:extractor-newpipe:liveTest` on v0.27.1 | 24 of 24 pass (after the test fix in section 4) | run (real YouTube) |
| `:extractor-ytdlp:liveTest` with 2026.11.23 | 14 tests: 13 pass, 1 skipped (age-restricted through an account: needs a signed-in account) | run (real YouTube) |
| `LiveUpdaterTest` (real install of 2026.11.23 from GitHub, then a video) | Updated; 16.3 s in all, canary 3.9 s, 41.2 MB | run |
| Full offline suites | `allTests` 939 JVM + 646 Android host, `:desktopApp:test` 326, `:innertube-auth:test` 198, `:extractor-ytdlp:test` 114: all pass | run |
| `:androidApp:testDebugUnitTest` (compiles the app with v0.27.1 and Java 17) | 47 of 47 pass | run (JVM unit tests) |
| `generateThirdPartyNotices` | NewPipeExtractor v0.27.1, protobuf-javalite 4.36.2, jsoup 1.24.1 | run |
| Android app with the new NewPipe and yt-dlp | not run | compile-only |

## 3. Files created/changed
- Versions: `gradle/libs.versions.toml` (`newpipe-extractor`, `newpipe-released`, `ytdlp-verified`), `THIRD_PARTY_NOTICES.md` (generated).
- `shared/src/commonTest/.../ExtractorHealthTest.kt`: `ageAloneNeverWarns` had the old release date built in (74 days to 2026-10-28); it now counts from the bundled release.
- Java 17: `build.gradle.kts` of `:shared`, `:androidApp`, `:extractor-newpipe`, `:extractor-ytdlp`, `:innertube-auth`, `:player-mpv`, `:net-okhttp`, `:cast-dlna`, `:sync-lan`, `:sync-webdav`.
- Code: `extractor-newpipe/.../StreamMapping.kt` (Android and iOS user agents removed).
- Tests: `StreamMappingTest.kt`, `ItemMappingTest.kt` (`Description.Type`), `LiveNewPipeTest.kt`, `LiveUpdaterTest.kt` (installs 2026.11.23).
- `CHANGELOG.md`, `docs/TODO.md`.

## 4. Decisions the spec didn't dictate
- All modules target Java 17, not only those that need it, so the project has one target.
- `LiveNewPipeTest.foreignTokenFailsCleanly` checked an error message the code no longer gives ("continuation from a different tier"). It failed
  before this change too: the extractor code is unchanged. It now checks that the error is `TokenNotMine`.
- `scripts/bump-newpipe.sh` was not used: it runs Gradle without the memory limit this machine needs, and it would have stopped at the Java 17 error.

## 5. Known issues / unverified assumptions
- Android: Java 17 bytecode from the library is converted by D8. That this works at run time on old devices (minSdk 24) is assumed, not run.
- Android installs yt-dlp 2026.11.23 by itself at the next start (`verifiedMinimumToInstall`). Its embedded Python and QuickJS were not run with
  this version. The release notes list no new requirement (YouTube changes: STS workaround, `ios_producer` client).
- In the NewPipe live run, the trending kiosks answered HTTP 403 and "Could not get Now or Videos trending tab". This is printed by a measuring
  test and does not fail it. Whether it is new with 0.27 was not compared.
- yt-dlp fixtures (`extractor-ytdlp/src/test/resources/fixtures`) are still the 2026.10.26 captures. The live tests passed on 2026.11.23, so they were not recaptured.

## 6. Manual test checklist
1. Android: open a few videos, a Short, search and a channel; all play and load.
2. Android: Settings > Health and diagnostics shows NewPipeExtractor v0.27.1, and yt-dlp 2026.11.23 after the first start.
3. Android: play an age-restricted video signed in (the skipped live test).
4. Desktop: same as 1; the profile menu's About says "NewPipeExtractor v0.27.1; yt-dlp (checked 2026.11.23)".
