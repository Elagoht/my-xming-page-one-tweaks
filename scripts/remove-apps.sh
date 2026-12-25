#!/bin/bash
# Removes the given apps one by one, checks the essentials after each step and stops on any problem.
# Usage: remove-apps.sh backup/<date> <package>...
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; ADB="${ADB:-adb}"; D="${XMING_DEV:?Set the projector address first: export XMING_DEV=ip:5555}"; BK="$ROOT/${1:?Usage: remove-apps.sh backup/<date> <package>...}"; shift
mkdir -p "$ROOT/backup"; LOG="$ROOT/backup/removed.md"; a() { "$ADB" -s $D shell "$@" </dev/null | tr -d '\r'; }
KEEP="com.google.android.apps.tv.launcherx com.google.android.gms com.android.vending com.google.android.katniss com.google.android.apps.mediashell com.fengmi.platform com.fengmi.projector.imaging com.furkan.sadeceses"
check() { local e; e=$(a 'pm list packages -e'); for k in $KEEP; do grep -qx "package:$k" <<<"$e" || { echo "PROBLEM: $k missing"; return 1; }; done
  local r; r=$(a 'ps -A -o NAME'); for k in com.android.systemui com.google.android.gms com.fengmi.platform com.fengmi.projector.imaging; do grep -qx "$k" <<<"$r" || { echo "PROBLEM: $k not running"; return 1; }; done; }
# Only check for packages that were present at the start.
have=$(a 'pm list packages -e'); [ -n "$have" ] || { echo "ERROR: projector not reachable"; exit 1; }
k2=""; for k in $KEEP; do grep -qx "package:$k" <<<"$have" && k2="$k2 $k"; done; KEEP="$k2"
[ -f "$LOG" ] || printf '# Removed apps and how to undo\n\n' >"$LOG"
for p in "$@"; do
  case " $KEEP " in *" $p "*) echo "protected, skipped: $p"; continue;; esac
  a "pm list packages -e" | grep -qx "package:$p" || { echo "not installed or already off: $p"; continue; }
  if a "pm list packages -s" | grep -qx "package:$p"; then
    r=$(a "pm disable-user --user 0 $p"); undo="adb shell pm enable --user 0 $p"; how="disabled (system app)"
  else
    n=$(ls "$BK/apk/$p"/*.apk 2>/dev/null | wc -l | tr -d ' '); w=$(a "pm path $p" | wc -l | tr -d ' ')
    [ "$n" -gt 0 ] && [ "$n" = "$w" ] || { echo "SKIPPED, APK backup incomplete ($n/$w): $p"; continue; }
    r=$("$ADB" -s $D uninstall "$p" </dev/null | tr -d '\r'); undo="adb install-multiple ${BK#$ROOT/}/apk/$p/*.apk (sign-in is not restored; the Play Store works too)"; how="removed"
  fi
  if a "pm list packages -e" | grep -qx "package:$p"; then echo "FAILED: $p: $r"; continue; fi
  echo "done: $p, $how"; echo "- $(date '+%F %H:%M') \`$p\`: $how. Undo: \`$undo\`" >>"$LOG"
  check || { echo "STOPPED. Undo the last step: $undo"; exit 1; }
done
check && echo "Essentials are in place."
