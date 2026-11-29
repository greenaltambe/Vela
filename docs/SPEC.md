# Vela: project spec

What Vela is and the rules its code follows. Features are listed in the [README](../README.md), open work in [TODO.md](TODO.md), and the evidence for what is claimed here in [reports/](reports/).

## 1. Goals and constraints

- A YouTube client for Android (the main platform) and Linux; Windows is experimental.
- **Reliability comes first:** playback must keep working when YouTube changes something or blocks an address.
- **Local first:** subscriptions, history, playlists, downloads and settings live on the device and work without signing in. A Google account is optional.
- Third-party clients may go against YouTube's terms. Releases are public betas; version 1.0.0 will be the first official release.

## 2. Modules

| Module | Holds |
|---|---|
| `shared` | Kotlin Multiplatform: models, database (SQLDelight), feeds, playback session, downloads, sync, backup, accounts and the Compose Multiplatform UI |
| `androidApp` | Android: Media3/ExoPlayer, background work and downloads, embedded yt-dlp |
| `desktopApp` | Desktop (JVM): windows and tabs, MPRIS, packaging |
| `extractor-newpipe` | Anonymous YouTube access through NewPipeExtractor |
| `extractor-ytdlp` | The yt-dlp source |
| `innertube-auth` | Vela's own YouTube client: account reads and writes, and the alternate app clients |
| `player-mpv` | Desktop playback through libmpv |
| `net-okhttp` | HTTP |
| `sync-lan`, `sync-webdav` | Ways for Sync to reach other devices (a shared folder is the third) |
| `cast-dlna` | Casting to a TV |
| `buildSrc` | The version number |

## 3. Platforms and tools

Kotlin Multiplatform with Compose Multiplatform. Android 7.0 or later (the release APK is 64-bit ARM). Linux needs libmpv (bundled in the Flatpak) and uses ffmpeg for downloads. NewPipeExtractor was chosen as
the first source because it is community-maintained and updated quickly when YouTube changes.

## 4. Reliability design: the playback fallback chain

Sources are tried in this order until one plays (the order is a setting; the account cannot be moved earlier by it):

1. NewPipeExtractor, anonymous
2. Other YouTube app clients, anonymous (a source whose addresses YouTube would cut off is passed over)
3. yt-dlp
4. The signed-in account

- **Remember what worked:** a source that keeps failing is skipped for a while, then tried again.
- **Account use** is a setting: only on failure (the default), always, or never. Downloads use the account only if allowed.
- **Pacing:** every account request goes through a governor with hourly and per-minute limits, cool-downs when YouTube asks to slow down, and a switch that stops all of it. Nothing may poll or write to an account around it.
- **One interface:** all YouTube access sits behind the `Extractor` interface (account actions behind their own), so breakage is fixed in one place.
- **Diagnostics** shows which source served each video and why others failed.
- Proof-of-origin tokens are not built (report 196).

## 5. Architecture rules (apply from day one)

- **One typed settings schema:** every option declared once (key, type, default, scope, label, keywords). UI, backup/restore, validation and settings search all read from it.
- **Layered overrides:** global, then per-channel, then per-video.
- **Feed as a pipeline** of filter and transform steps (hide Shorts, hide watched, DeArrow titles). New rule means a new step.
- **Modular features:** SponsorBlock, RYD and DeArrow are separate modules behind a common interface, each toggleable.
- **Everything visual is data:** colours, fonts, corner radius, blur, spacing, icons and layout come from design tokens in the active Look (a single JSON object), never hardcoded.
- **Named components:** each screen is built from components with stable IDs that read config from the active Look. This enables customize-by-tapping and reorderable Home sections later.
- **Effects behind one wrapper** (blur, gradients) that can degrade gracefully for performance mode.
- **Per-account storage** for subscriptions, history and downloads from the start (cheap now, painful to retrofit).
- **Local watch history stored from day one** to power future watch stats and the local-only history option.
- **Downloads data model designed in phase 1**, even though downloads are built later.
- **Player behind an interface** (Media3 on Android, libmpv on Linux) so Chromecast and other backends can be added later.

## 6. Privacy rules

- **Incognito:** a new feature that records, logs or uses the account must check `AppServices.isPrivate` (or the `PrivateRequest` coroutine marker). `IncognitoJourneyTest` guards the database and the log.
- Credentials stay in the platform's secret store and never reach logs, backups or reports. Sync carries sign-ins only when the viewer switches that on.
- Telling YouTube what is watched is off unless the viewer switches it on.
- Test accounts are throwaway ones; fixtures hold invented values; no screenshot of a real account goes into the repository.
