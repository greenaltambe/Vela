#!/usr/bin/env bash
# Runs Gradle so that it cannot take a Linux desktop down: ./tools/gradle.sh :desktopApp:test --tests '*SomeTest'
#
# All builds started this way, also at the same time, share one memory limit that covers Gradle, Kotlin and the tests. At the limit the
# build fails and nothing else is closed. With too little free memory it does not start. Elsewhere it is plain ./gradlew.
#   VELA_BUILD_MEMORY   the shared limit in MB (default 4096, plus 1024 of swap)
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
limit="${VELA_BUILD_MEMORY:-4096}"
slice=velabuild.slice

if [ "$(uname)" != Linux ] || ! command -v systemd-run >/dev/null || ! command -v choom >/dev/null || ! systemctl --user show-environment >/dev/null 2>&1; then
    exec "$root/gradlew" "$@"
fi

# What the build may still take: the limit, less what builds already running hold.
used="$(systemctl --user show "$slice" -p MemoryCurrent --value 2>/dev/null || true)"
case "$used" in ''|*[!0-9]*) used=0 ;; esac
[ "${#used}" -gt 15 ] && used=0
need=$(( limit - used / 1048576 ))
free="$(awk '/^MemAvailable:/ { print int($2 / 1024) }' /proc/meminfo)"
if [ "$free" -lt "$need" ]; then
    echo "Not started: the build may need $need MB and only $free MB of memory is free. Close something or wait for other work to end." >&2
    exit 75
fi

systemctl --user set-property --runtime "$slice" "MemoryMax=${limit}M" MemorySwapMax=1024M
# choom: if the whole computer runs out all the same, the kernel ends the build first. SerialGC: needs less memory, and keeps these daemons
# apart from ones started outside the limit, which Gradle would otherwise reuse.
exec systemd-run --user --scope --quiet --collect --slice="$slice" -- choom -n 900 -- \
    "$root/gradlew" "-Dorg.gradle.jvmargs=-Xmx1536M -XX:+UseSerialGC -Dfile.encoding=UTF-8" "$@"
