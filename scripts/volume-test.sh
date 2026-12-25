#!/bin/bash
# Measures volume button latency (read-only). Usage: volume-test.sh <label> [seconds]
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; ADB="${ADB:-adb}"; D="${XMING_DEV:?Set the projector address first: export XMING_DEV=ip:5555}"
O="$ROOT/audit/volume/$1"; N="${2:-40}"; mkdir -p "$O"
# -tt: keeps the last lines from being lost in a pipe buffer
"$ADB" -s $D shell -tt "timeout $N getevent -lt" </dev/null 2>&1 | tr -d '\r' >"$O/keys.txt" &
"$ADB" -s $D shell -tt "timeout $N logcat -v monotonic -T 1" </dev/null 2>&1 | tr -d '\r' >"$O/log.txt" &
"$ADB" -s $D shell "timeout $N top -b -d 3 -m 14 -n $((N/3))" </dev/null >"$O/top.txt" 2>&1 &
wait
"$ADB" -s $D shell 'dumpsys activity activities | grep mResumedActivity; dumpsys media.audio_flinger | grep -E "Output thread|Output devices|Standby:|Flags"; dumpsys media_session | grep -E "package=|state=Playback|volumeType"; cat /proc/meminfo | head -3' </dev/null >"$O/state.txt" 2>&1
