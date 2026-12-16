"""B-82's measure on the demo call: from the end of a line's speech (its piece's end on the call's clock) to
when it could first be read over MCP (visible.jsonl), per side; the line indices and times only.

    python3 lag.py <work dir> [<out json>]
"""
import json, pathlib, statistics, sys

server = pathlib.Path(sys.argv[1]) / "server"
started = int((server / "started").read_text())
lag = {"me": [], "unattributed": []}
for l in (server / "visible.jsonl").read_text().splitlines():
    v = json.loads(l)
    lag[v["speaker"]].append({"index": v["index"], "end": v["end"], "lag_ms": v["t"] - started - round(v["end"] * 1000)})

def pct(xs, q):
    s = sorted(xs); return s[min(len(s) - 1, int(q * len(s)))]

out = {}
for side, rows in lag.items():
    ms = [r["lag_ms"] for r in rows]
    out[side] = {"lines": len(ms), "median_ms": statistics.median(ms), "p95_ms": pct(ms, 0.95), "max_ms": max(ms),
                 "worst": max(rows, key=lambda r: r["lag_ms"])}
print(json.dumps(out, indent=2))
if len(sys.argv) > 2:
    pathlib.Path(sys.argv[2]).write_text(json.dumps({"summary": out, "lines": lag}, indent=2) + "\n")
