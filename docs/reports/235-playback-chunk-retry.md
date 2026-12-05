# 235 · Desktop playback stopping with "chunk request failed"

## 1. Summary
The owner's desktop app (installed Flatpak, 0.8.1, NewPipeExtractor 0.26.5) showed "Other: Video: chunk request failed: rr2---sn-ci5gup-o5bs.googlevideo.com"
with 0:00 / 0:00 and a Retry button. The message is only a host name, which is what an `UnknownHostException` carries: one DNS lookup failed.
The loopback proxy that feeds mpv (`ChunkingProxy`) gave up on the first failed request, so one missed lookup ended playback.
It now tries the same request again after 1, 3 and 8 s before reporting the failure. The NewPipe update of report 232 is not involved, since the installed app does not have it.

## 2. Verification
| Check | Result | How |
|---|---|---|
| The installed app is the Flatpak 0.8.1 build (not this tree) | `/app/vela/bin/vela` in bwrap; log says NewPipeExtractor v0.26.5 | run (`pgrep`, Flatpak log) |
| The video had played before failing | REPORT pings every 30 s from 07:02 to 07:12 UTC for vCDlFfmPhbE, then a fresh `streams()` at 07:12:40 | run (`~/.var/app/io.github.greenaltambe.Vela/data/vela/vela.log`) |
| The host resolves now | IPv4 116.119.205.141 and IPv6 2404:a800:6:235::d | run (`getent`) |
| Reachability | IPv4: HTTP 204 in 41 ms. IPv6: fails at once (no IPv6 route). Java prefers IPv4, so this is not the cause | run (`curl -4/-6`) |
| How often the router's DNS fails | systemd-resolved: 24 timeouts in 2,675 transactions (about 1 in 110) since boot; 40 fresh lookups just now: 0 failed, none over 1 s | run (`resolvectl statistics`, loop of `getent`) |
| A request that gets no answer is tried again; the whole body arrives; no failure reported (first request and later chunks) | passes | run (`ChunkingProxyTest`, 2 new tests) |
| When every try fails, the failure is reported once, as before | passes | run (new test) |
| A stream of a replaced load (new video) is not tried again and reports nothing | passes | run (new test) |
| `:player-mpv:test` | 76 of 76 pass | run |
| A real DNS miss during playback | not reproduced | the tests close the connection instead |

## 3. Files created/changed
- `player-mpv/src/main/kotlin/.../ChunkingProxy.kt`: `retryDelaysMs` (default 1 s, 3 s, 8 s); `connect()` retries on `IOException` for the first request, each following chunk and the reconnect after a broken read; `describe()` says "could not look up <host> (DNS)" instead of the bare host name.
- `player-mpv/src/test/kotlin/.../ChunkingProxyTest.kt`: 4 tests and a per-range "no answer" switch on the fake upstream.
- `CHANGELOG.md` (Fixed), `docs/TODO.md` (T61).

## 4. Decisions the spec didn't dictate
- Only network errors are retried. An HTTP status (403, 404, 416 …) is still relayed at once, since retrying an expired or refused URL does not help, and the existing 403 handling (fresh streams) depends on seeing it.
- The waits add up to 12 s, longer than the JVM's 10 s cache of failed lookups (`networkaddress.cache.negative.ttl`), so the last try really asks the resolver again. mpv keeps playing from its buffer meanwhile. Only at the very start (empty buffer) does the viewer see longer buffering.
- Retrying stops as soon as the proxy is reset for another video.
- Android is unchanged: ExoPlayer's own load-error policy already retries failed loads.

## 5. Known issues / unverified assumptions
- The proxy's failures appear on screen but are not written to `vela.log`, which is why the log had no trace of this one. Worth adding with the next playback work.
- The fix reaches the installed app only with a new Flatpak build.
- If the router's DNS is down for longer than about 12 s, playback still stops with the clearer message "could not look up … (DNS)".

## 6. Manual test checklist
1. Build and install the new desktop build (Flatpak or `./gradlew :desktopApp:run`), then watch a few long videos. "chunk request failed" should no longer appear.
2. While a video plays, turn Wi-Fi off for 5 s and back on. Playback should continue or pause briefly, not end with an error.
3. With Wi-Fi off for 30 s, the error should read "could not look up … (DNS)" and Retry should work once the network is back.
