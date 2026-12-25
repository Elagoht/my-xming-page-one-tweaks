#!/bin/bash
# Returns packages to the state in a backup. By default it only shows what it would do.
# Usage: restore.sh <backup-folder> [ip:port] [--apply]
# Setting differences are only reported; writing them all back blindly would not be safe.
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-adb}"
BK="${1:?Backup folder required}"; shift
DEV="${XMING_DEV:-}"; APPLY=0
for x in "$@"; do case "$x" in --apply) APPLY=1;; *) DEV="$x";; esac; done
[ -n "$DEV" ] || { echo "ERROR: pass ip:port or set XMING_DEV"; exit 1; }
sh_() { "$ADB" -s "$DEV" shell "$@" </dev/null; }
names() { tr -d '\r' | sed -n 's/^package://p' | sort -u; }
[ -s "$BK/packages-enabled.txt" ] && [ -s "$BK/getprop.txt" ] || { echo "ERROR: invalid backup"; exit 1; }
[ "$("$ADB" -s "$DEV" get-state 2>/dev/null)" = device ] || { echo "ERROR: $DEV not connected or not authorized"; exit 1; }
want=$(sed -n 's/^\[ro.serialno\]: \[\(.*\)\]/\1/p' "$BK/getprop.txt" | tr -d '\r')
have=$(sh_ "getprop ro.serialno" | tr -d '\r')
[ -n "$want" ] && [ "$want" = "$have" ] || { echo "ERROR: backup belongs to another device"; exit 1; }
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
names <"$BK/packages-enabled.txt" >"$T/want"
sh_ "pm list packages" | names >"$T/inst"; sh_ "pm list packages -d" | names >"$T/dis"
sh_ "pm list packages -u" | names >"$T/known"
[ -s "$T/inst" ] || { echo "ERROR: package list could not be read"; exit 1; }
: >"$T/cmds"
comm -12 "$T/want" "$T/dis" | sed 's/^/pm enable --user 0 /' >>"$T/cmds"
comm -23 "$T/want" "$T/inst" | comm -12 - "$T/known" | sed 's/^/cmd package install-existing --user 0 /' >>"$T/cmds"
comm -23 "$T/want" "$T/known" | sed 's/^/INSTALL MANUALLY: /'
comm -13 "$T/want" "$T/inst" | sed 's/^/ADDED AFTER BACKUP: /'
for n in system secure global; do
  sh_ "settings list $n" | tr -d '\r' | sort >"$T/s"; tr -d '\r' <"$BK/settings-$n.txt" | sort | diff - "$T/s" | grep '^[<>]' | sed "s/^/SETTING DIFFERS [$n] /"
done
if [ ! -s "$T/cmds" ]; then echo "No package changes to undo."; exit 0; fi
echo "Restore commands:"; cat "$T/cmds"
[ $APPLY = 1 ] || { echo "Preview only. Add --apply to run them."; exit 0; }
read -r -p "Run them? Type 'yes': " ans; [ "$ans" = yes ] || { echo "Cancelled."; exit 1; }
rc=0; while read -r c; do echo "+ $c"; sh_ "$c" || rc=1; done <"$T/cmds" 2>&1 | tee "$ROOT/backup/restore-$(date +%Y%m%d-%H%M%S).log"
sh_ "pm list packages -e" | names >"$T/now"
left=$(comm -12 "$T/want" "$T/known" | comm -23 - "$T/now")
[ -z "$left" ] && echo "RESULT: packages match the backup" || { echo "RESULT: could not restore:"; echo "$left"; exit 1; }
