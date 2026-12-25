"""Summarises button-to-audio-hardware latency. Usage: volume-report.py <label>..."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "audit" / "volume"
KEY = re.compile(r"\[\s*([\d.]+)\].*KEY_VOLUME(UP|DOWN)\s+(DOWN|UP)")
SET = re.compile(r"^\s*([\d.]+)\s.*adev_set_parameters: spk_volume=(\d+)")
SLOW = re.compile(r"^\s*([\d.]+)\s.*Excessive delay in (\w+); took (\d+) ms")

for tag in sys.argv[1:]:
    d = ROOT / tag
    keys = [(float(m[1]), m[2], m[3]) for m in map(KEY.search, (d / "keys.txt").read_text(errors="replace").splitlines()) if m]
    log = (d / "log.txt").read_text(errors="replace").splitlines()
    sets = [(float(m[1]), int(m[2])) for m in map(SET.search, log) if m]
    slow = [int(m[3]) for m in map(SLOW.search, log) if m]
    print(f"== {tag}: key events {len(keys)}, volume changes {len(sets)}")
    downs = [k for k in keys if k[2] == "DOWN"]
    for i, (t, name, _) in enumerate(downs):
        end = downs[i + 1][0] if i + 1 < len(downs) else float("inf")
        up = next((k[0] for k in keys if k[0] > t and k[2] == "UP"), None)
        got = [s for s in sets if t <= s[0] < end]
        first = f"{(got[0][0] - t) * 1000:.0f} ms" if got else "none"
        hold = f"{up - t:.2f} s" if up else "?"
        after = f"{(got[-1][0] - up) * 1000:+.0f} ms" if got and up else "?"
        print(f"  {t:.3f} {name:4} held {hold}  first change {first}  steps {len(got)}  last change after release {after}  {[s[1] for s in got][:40]}")
    if slow:
        print(f"  slow key handling: {len(slow)} times, avg {sum(slow)/len(slow):.0f} ms, max {max(slow)} ms")
