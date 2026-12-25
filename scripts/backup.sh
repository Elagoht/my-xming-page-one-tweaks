#!/bin/bash
# Read-only backup: changes nothing on the projector.
# Usage: backup.sh [ip:port]
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-adb}"
DEV="${1:-${XMING_DEV:?Usage: backup.sh ip:5555}}"
OUT="$ROOT/backup/$(date +%Y%m%d-%H%M%S)"
sh_() { "$ADB" -s "$DEV" shell "$@" </dev/null; }
[ "$("$ADB" -s "$DEV" get-state 2>/dev/null)" = device ] || { echo "ERROR: $DEV not connected or not authorized"; exit 1; }
umask 077
mkdir -p "$OUT/apk" "$OUT/packages"
FAIL=0
save() { # save <file> <command>
  if sh_ "$2" >"$OUT/$1" 2>"$OUT/$1.err" && [ -s "$OUT/$1" ]; then echo "ok   $1 ($(wc -l <"$OUT/$1" | tr -d ' ') lines)"
  else echo "WARNING $1 empty or failed: $(head -1 "$OUT/$1.err")"; FAIL=1; fi
  [ -s "$OUT/$1.err" ] || rm -f "$OUT/$1.err"
}
save getprop.txt "getprop"
save packages-all.txt "pm list packages -f -i -U"
save packages-including-uninstalled.txt "pm list packages -u"
save packages-enabled.txt "pm list packages -e"
save packages-system.txt "pm list packages -s"
save packages-third-party.txt "pm list packages -3"
# Having no disabled packages is a valid state.
sh_ "pm list packages -d" >"$OUT/packages-disabled.txt" || FAIL=1
echo "ok   packages-disabled.txt ($(wc -l <"$OUT/packages-disabled.txt" | tr -d ' ') lines)"
for n in system secure global; do save "settings-$n.txt" "settings list $n"; done
save dumpsys-package.txt "dumpsys package"
save appops.txt "dumpsys appops"
save deviceidle.txt "dumpsys deviceidle"
save home-activity.txt "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
for pkg in $(sed 's/^package://' "$OUT/packages-third-party.txt" | tr -d '\r'); do
  sh_ "dumpsys package $pkg" >"$OUT/packages/$pkg.txt"
  mkdir -p "$OUT/apk/$pkg"
  for f in $(sh_ "pm path $pkg" | sed 's/^package://' | tr -d '\r'); do
    dst="$OUT/apk/$pkg/$(basename "$f")"
    "$ADB" -s "$DEV" pull "$f" "$dst" >/dev/null 2>&1
    r=$(sh_ "sha256sum '$f'" | awk '{print $1}'); l=$(shasum -a 256 "$dst" 2>/dev/null | awk '{print $1}')
    if [ -n "$r" ] && [ "$r" = "$l" ]; then echo "ok   apk $pkg/$(basename "$f")"; else echo "WARNING apk $pkg/$(basename "$f") could not be verified"; FAIL=1; fi
  done
done
(cd "$OUT" && find . -type f ! -name SHA256SUMS -exec shasum -a 256 {} + >SHA256SUMS)
echo "Backup: $OUT"; du -sh "$OUT"
[ $FAIL = 0 ] && echo "RESULT: complete" || echo "RESULT: warnings, see above"
exit $FAIL
