#!/bin/bash
# Watches a session with the light off; ends after 20 minutes or when the light returns. Read-only.
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; ADB="${ADB:-adb}"; D="${XMING_DEV:?Set the projector address first: export XMING_DEV=ip:5555}"
q() { "$ADB" -s $D shell 'echo pic=$(settings get global power_picture_off) $(dumpsys power | grep -m1 -o "mWakefulness=[A-Za-z]*") play=$(dumpsys media_session | grep -c "state=PlaybackState {state=3") cpu=$(dumpsys thermalservice | grep -A1 "Current temperatures" | grep -o "mValue=[0-9.]*") $(dumpsys activity activities | grep -m1 mResumedActivity | grep -o "[^ ]*/[^ ]*")' </dev/null 2>/dev/null | tr -d '\r'; }
end=$((SECONDS+10800)); start=0
while [ $SECONDS -lt $end ]; do
  s=$(q)
  if [[ $s == *pic=0* ]]; then
    [ $start = 0 ] && { start=$SECONDS; echo "$(date +%T) LIGHT OFF"; }
    m=$(( (SECONDS-start)/60 )); echo "$(date +%T) ${m}min $s"
    [ $m -ge 20 ] && { echo "RESULT: stayed off for 20 minutes"; exit 0; }
  elif [ -n "$s" ] && [ $start != 0 ]; then
    m=$(( (SECONDS-start)/60 )); echo "$(date +%T) LIGHT ON after ${m} min: $s"
    [ $m -ge 8 ] && { "$ADB" -s $D shell 'logcat -d -v time -t 3000' </dev/null | grep -E 'BleRemoteService.*input|Dream|PowerManagerService|Picture O|AudioOnly|START u0' | tail -30; exit 0; }
    start=0
  elif [ -z "$s" ]; then echo "$(date +%T) no connection"; "$ADB" connect $D >/dev/null 2>&1; fi
  sleep 30
done
echo "RESULT: no long session within 3 hours"
