# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Vela is a YouTube client for Android (the main platform) and Linux desktop; Windows is experimental. It is Kotlin Multiplatform with Compose Multiplatform (Material 3 Expressive).

`docs/GUIDE.md` is the one document about the project: design rules, build, release, bigger features and open work (the `T…` items in section 6). Read the relevant section before a larger change, and keep it up to date. User-visible changes go in `CHANGELOG.md` under `[Unreleased]`.

## Commands

```bash
./gradlew :androidApp:assembleDebug            # debug APK
./gradlew :androidApp:installDebug             # install on a connected phone
./gradlew :androidApp:lintDebug                # Android lint (existing issues are in a baseline)
./gradlew :desktopApp:run                      # run the desktop app (needs libmpv)
./gradlew :desktopApp:smokeTest                # start the real runtime without a window or network

./gradlew allTests test                        # all offline tests; plain `test` skips :shared
./gradlew :shared:jvmTest :desktopApp:test     # quicker run
./gradlew -p buildSrc test                     # version-number tests (needs a full JDK, not a JRE)

# One test class or method
./gradlew :shared:jvmTest --tests '*ThemeSourceScanTest'
./gradlew :desktopApp:test --tests '*CompactSheetsUiTest'
./gradlew :androidApp:testDebugUnitTest --tests '*IncognitoAndroidTest'

./gradlew generateThirdPartyNotices            # after any dependency change; CI checks the result
```

- Gradle runs on JDK 21 (it downloads Azul Zulu 21 for its daemon). The Android SDK is needed even for `:shared`.
- Desktop UI tests need a display; without one, prefix the command with `xvfb-run -a`.
- `liveTest` tasks use the real network and tools. They are not part of `check` or CI.
- On a Linux desktop, run builds and tests as `./tools/gradle.sh ...` in place of `./gradlew ...`. All builds started this way share one memory limit, so they cannot take the computer down. If it answers "Not started" (exit code 75), too little memory is free: wait and try again, do not go round it. Run the Android build and the desktop tests one after the other.

## Architecture

Almost everything, including all screens, lives in `shared/src/commonMain` (package `com.greenaltambe.vela`). The other modules supply implementations of interfaces declared there, and the two apps wire them together.

**Wiring.** There is no DI framework. Each platform entry point builds one `AppServices` and passes it to `App()`, then `AppShell`. Android does it in `MainActivity` with `playback/PlaybackRuntime`, desktop in `main.kt` with `DesktopWiring`. Optional constructor parameters are null where a platform lacks a feature, and the UI hides it. A new feature adds a field to `AppServices`, not a parameter to every composable.

**Extraction.** All YouTube access goes through the `Extractor` interface. `FallbackChain` tries the tiers in order: NewPipeExtractor, other anonymous app clients (`AltClientExtractor` in `innertube-auth`), yt-dlp, then the signed-in account. It skips tiers that keep failing and records every attempt in `DiagnosticsLog`. Tiers are assembled separately in `PlaybackRuntime` and `DesktopWiring`, so a tier change usually touches both. A new method on `Extractor` must also be forwarded by the chain and the hand-written wrappers, such as `IncognitoExtractor`: most methods default to "not supported", so a missed one compiles and fails quietly.

**Accounts.** Account reads and writes sit behind `AccountReads`, `AccountActions` and related interfaces, implemented in `innertube-auth`. Every request that carries credentials must go through the `AccountGovernor` (rate limits, cool-down, kill switch, audit log). Never call around it.

**Playback.** `PlaybackSession` is the shared logic: it resolves streams, selects them (`StreamSelector`), and recovers from failed or slow streams. It drives a `PlayerController`, implemented with Media3 on Android and libmpv in `player-mpv`. Features that react to playback, such as SponsorBlock, are `PlaybackAddon`s. The queue and what plays next live in `Navigator` and the video screen. Android has one app-wide player; on desktop each tab has its own (`TabPlayer`).

**Settings.** Each option is declared once as a typed `Setting` in `core/settings` (`Settings.kt`, or `LookSettings.kt` for appearance) and added to the `all` list there. The settings screens, search, validation and backup read that registry; `SettingsPages.kt` decides which page shows it, and a test fails if no page does. Values resolve global, then per channel, then per video. Composables follow changes by collecting `settings.revision`.

**Feeds.** Feeds are `FeedPipeline`s of `FeedStep`s (hide Shorts, hide watched, blocklist). A new rule is a new step.

**Database.** SQLDelight, in `shared/src/commonMain/sqldelight`. A schema change needs both the `.sq` edit and a new numbered `.sqm` migration, because installed apps upgrade in place.

**Navigation.** `Route` is a sealed interface and `Navigator` a hand-written back stack, both in `ui/nav/Navigator.kt`. `AppShell` maps routes to screens and draws the bottom bar or side rail, top bar and mini player.

## UI rules

- New or changed UI uses the shared components in `ui/designsystem`, which read their sizes and shapes from `VelaStyles`; if one is missing, add it there with a preview.
- Styling comes from the theme in `ui/theme`: Material colour roles, shapes and typography, `ExtraColors`, `Spacing`, and icons through `IconSlot`. `ThemeSourceScanTest` fails on raw colours, fixed corner radii or font sizes in `ui/` outside `theme`, `look` and `debug`.
- `Appearance` holds the whole look as one value and `AppTheme` applies it. Components read the theme, never `Appearance` directly.
- Branch layouts on `LocalWindowSize` (`COMPACT`, `MEDIUM`, `EXPANDED`), not on ad-hoc dp checks. Ask `LocalVelaPlatform` only for touch against mouse.
- The strings in `ComponentIds` are stable identifiers: never change one that has shipped.
- New icons go in `IconSlot` and `MaterialShapes`; `tools/icons.py` converts SVG paths and regenerates the other icon themes.
- UI tests for the shared screens are in `desktopApp/src/test/.../ui`. `UiHarness.kt` has `buildFixture`, `AppUnderTest` and fake data; tests find nodes by `testTag`, so keep tags when restyling. Screenshots are written to `desktopApp/build/screens`.

## Privacy rules

- Anything that records, logs or uses the account must respect incognito: check `AppServices.isPrivate`, or the `PrivateRequest` coroutine marker below the UI. `IncognitoJourneyTest` guards this.
- Credentials stay in the platform secret store and never reach logs, backups or reports.
- Tests and committed files use invented data only, never a real account, cookie or screenshot of one.

## Versions and releases

`version.properties` is the only source of the version: three plain numbers, no suffix. Only the owner pushes, tags and releases; the checklist is in section 4 of the guide.
