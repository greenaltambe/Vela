# 191 Memory of the desktop app, measured

## 1. Summary
The Flatpak 0.6.1-beta.8 with a video playing used 702-789 MB over its first six minutes. The largest part is native memory from malloc (about 357-396 MB), not the Java heap (about 110-120 MB).
A second run with `MALLOC_ARENA_MAX=2` did not lower it in a way worth shipping.
Closing the video changed nothing (about 800 MB), but asking malloc to return its free memory took the app from 808 to 562 MB: about 246 MB was free memory still held by the process.
No code changed for this.

## 2. Verification
| Check | Result | Verified by |
|---|---|---|
| Total (PSS) at 47 s, 77 s, 107 s, 138 s, 168 s, 198 s, 228 s, 258 s, 288 s, 319 s, 349 s | 761, 702, 712, 727, 740, 749, 752, 774, 771, 783, 789 MB | running (`/proc` of the owner's app, no build running) |
| Java heap committed / used over the same time | 202 falling to 120 MB / 53-99 MB | running (`jcmd GC.heap_info`) |
| Java heap limit | 3844 MB (default); not near it | running (`jcmd VM.flags`) |
| Metaspace; code cache | 83 MB; 22-38 MB | running (`jcmd`) |
| Afterwards: malloc arenas (97 regions of up to 64 MB) / Java heap / other anonymous | 357 / 119 / 158 MB | running (regions classed by address and size, so approximate) |
| Libraries, class files, fonts | about 160 MB (graphics driver 51, video 15, Skia 12) | running |
| Threads | 150 early, 116 later; 12 processors | running |
| Processes in Vela's Flatpak groups | current: Vela, 3 `bwrap`, `xdg-dbus-proxy` (about 13 MB besides Vela); an older group: only `gnome-software` | running (cgroup files) |
| Idle Gradle and Kotlin daemons left by the builds of this day | 6 processes, about 6.7 GB resident | running (`/proc`) |
| Second run, video closed, 4 samples over 75 s (no decoder threads left) | 809, 793, 809, 808 MB | running |
| `jcmd System.trim_native_heap` on that process | 808 to 562 MB; malloc memory 410 to 164 MB; Java heap unchanged | running |
| Later, at 685 s, no decoder threads (the owner's monitor: peaks near 1 GB, "now 820 MB") | 574-587 MB; of 410 MB held by the malloc arenas 109 MB in use and 301 MB free, mostly not resident since the trim | running (`jcmd System.native_heap_info`) |
| Second run, `MALLOC_ARENA_MAX=2` (confirmed in the process), same moments 47-349 s | 754, 679, 679, 695, 691, 716, 716, 716, 726, 726, 792 MB: 7-83 MB less at most moments, 3 MB more at the last | running (no swap; the one "build running" match was the measuring command itself) |
| Second run: malloc memory / Java heap / other anonymous / files at the end | 396 MB in 7 regions / 107 / 134 / 155 MB | running |

## 3. Files created/changed
- New: this report. Changed: `docs/TODO.md` (T34).

## 4. Decisions the spec didn't dictate
- `/proc` and `jcmd` queries, and one `System.trim_native_heap` on the running app: it releases free memory and touches no data.
- Correction: after the second run this report's author concluded the memory was in use; the trim shows much of it was not.

## 5. Known issues / unverified assumptions
- The system monitor's "Vela" figure includes GNOME Software (RSS 177 MB), which sits in a Vela Flatpak group created at 11:08:54: 607-622 MB (Vela) + Software + helpers is the 820 MB shown. The 936 MB seen at 11:28 was after that time too.
- Why Software is in that group is inferred (Flatpak moves the program that launches an app into the app's group, as with Software's "Open" button), not reproduced.
- Suspects for the playback peak, none measured: software video decoding (`hwdec` is `no`, about 13 decoder threads each holding frames), and the player's buffer (60 s ahead plus 50 MiB behind; the 200 MiB limit is unlikely to be reached).
- What fills the malloc memory (video buffer, decoder, images, graphics) was not separated.
- How much a trim returns during playback, whether it regrows, and whether it can cause a stutter are not measured.
- Likely fix, not built: call `malloc_trim` on Linux after a video is closed and every few minutes.
- Memory was still rising slowly at the end; longer use was not measured.
- Memory held on the graphics card may not be in these figures, and the owner's system monitor may count differently.
- One run, one video.
- Whether the two runs played the same video at the same quality is not known; the differences are within what that could cause.

## 6. Manual test checklist
1. After the trim, play a video again for five minutes and have it measured: how much comes back.
