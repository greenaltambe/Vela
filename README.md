# Vela

A YouTube client for Android and Linux that keeps working. Your subscriptions, history, playlists and downloads live on your device, and if one way of getting a
video fails, Vela quietly tries the next one. It looks like Material 3 Expressive, in light, dark or whatever your system uses.

> **Beta** (every version below 1.0). Android is the main platform, Linux works well, Windows is experimental.

## What you get

**Watching**
- Videos, Shorts, live streams with chat, chapters, captions, comments and community posts
- Quality and speed choice, sleep timer, mini player, background audio and picture-in-picture, casting to a TV (DLNA)
- SponsorBlock, Return YouTube Dislike and DeArrow, each one a switch (DeArrow starts off)
- Desktop tabs with a player each, keyboard shortcuts and media keys

**Finding and keeping**
- Search with filters, Explore, channels and playlists
- Subscriptions with groups and new-upload notifications, local playlists, watch history and Continue watching, all without signing in
- Your own Home feeds, made from search words, channels, length and age
- Downloads with subtitles and automatic download rules, usable offline
- A blocklist for channels and words, and a choice of hiding Shorts

**With a Google account (optional)**
- Your YouTube Home with its chips; create, change, rename and delete YouTube's custom feeds
- Subscribe, like, Watch later and playlist sync
- The account is otherwise the last resort for playback, with limits on how much Vela asks of it. Telling YouTube what you watch is off unless you switch it on

**Yours**
- Incognito: nothing watched or searched is recorded, and no request made for it carries your account
- Sync between your devices over your network, a shared folder or WebDAV, encrypted with your own code
- Backup and restore, themes and colour schemes
- Tells you when a newer release is out and downloads it, checked against `SHA256SUMS` (asks GitHub at most once a day; a switch in Settings > Updates)

## Install

Get a file from the [Releases](../../releases) page.

- **Android 7.0+ (64-bit ARM)**: open the `.apk` (you may need to allow installs from your browser or files app).
- **Linux**: `.deb` (`sudo apt install ./Vela-<version>-linux-amd64.deb`), `.rpm` (`sudo dnf install ./Vela-<version>-linux-x86_64.rpm`), the `.flatpak` bundle
  (`flatpak install ./Vela-<version>-linux-x86_64.flatpak`) or the portable `.tar.gz`. Except for the Flatpak, Vela needs `libmpv` for playback; `ffmpeg` is recommended for downloads.
- **Windows (experimental)**: the `.msi` or `.zip`. Expect rough edges, and SmartScreen will warn because the installer isn't code-signed.

Each release has a `SHA256SUMS` file to check a download against.

## Build it yourself

```
git clone <this repository> && cd Vela
./gradlew :androidApp:assembleDebug
./gradlew :desktopApp:run
```

The first command builds the Android app (needs the Android SDK), the second runs the desktop app (needs libmpv). More in [docs/BUILDING.md](docs/BUILDING.md).

## A word of caution

Vela is an independent project and is **not affiliated with YouTube or Google**. Third-party clients may go against YouTube's terms, so use it at your own risk,
and if you sign in, use a throwaway account. Incognito does not hide your IP address.

## More

[Documentation](docs/README.md) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md) · [Third-party notices](THIRD_PARTY_NOTICES.md)

Vela is free software under the **GPL v3 or later** ([LICENSE](LICENSE)). It builds on NewPipeExtractor and youtubedl-android.
