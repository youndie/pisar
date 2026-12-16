"""Stamps each line of stdin with the wall clock in ms: {"t": ms, "e": <the line as JSON>}."""
import json, sys, time
for line in sys.stdin:
    line = line.strip()
    if not line:
        continue
    try:
        e = json.loads(line)
    except ValueError:
        e = {"raw": line}
    print(json.dumps({"t": int(time.time() * 1000), "e": e}, ensure_ascii=False), flush=True)
