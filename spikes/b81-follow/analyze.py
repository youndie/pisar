"""B-81's demo, read back: per agent, its calls, the empty ones, each line's lag, and its tokens.

    python3 analyze.py <work dir> <out dir in the repository>

The out dir gets <arm>-calls.jsonl (each call: when sent and answered, since, lines given, state; no
text), visible.jsonl (when each line could first be read; no text) and summary.json.
"""
import json, pathlib, statistics, sys

work, out = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)
server = work / "server"
visible = {}
with (out / "visible.jsonl").open("w") as f:
    for l in (server / "visible.jsonl").read_text().splitlines():
        v = json.loads(l); visible[v["index"]] = v["t"]; f.write(l + "\n")
started = int((server / "started").read_text()); ended = int((server / "ended").read_text())
finished = int((server / "finished").read_text())

def pct(xs, q):
    s = sorted(xs); return s[min(len(s) - 1, int(q * len(s)))] if s else None

summary = {"call_seconds": round((ended - started) / 1000, 1), "lines_visible": len(visible),
           "live_layer_finished_after_end_ms": finished - ended, "arms": {}}
for arm in ("poll", "wait"):
    events = [json.loads(l) for l in (work / f"{arm}.jsonl").read_text().splitlines()]
    sent, calls, result = {}, [], None
    for ev in events:
        t, e = ev["t"], ev["e"]
        if e.get("type") == "assistant":
            for c in e["message"].get("content", []):
                if c.get("type") == "tool_use":
                    sent[c["id"]] = (t, c["name"], c.get("input", {}))
        elif e.get("type") == "user":
            for c in e["message"].get("content", []):
                if c.get("type") == "tool_result" and c["tool_use_id"] in sent:
                    t0, name, inp = sent[c["tool_use_id"]]
                    body = c["content"] if isinstance(c["content"], str) else "".join(
                        x.get("text", "") for x in c["content"])
                    try:
                        r = json.loads(body)
                    except ValueError:
                        r = {"error": body[:200]}
                    lines = [l["index"] for l in r.get("lines", [])] if isinstance(r, dict) else []
                    calls.append({"sent": t0, "answered": t, "tool": name.split("__")[-1], "since": inp.get("since"),
                                  "lines": lines, "state": r.get("state") if isinstance(r, dict) else None,
                                  "last_index": r.get("last_index") if isinstance(r, dict) else None,
                                  "error": r.get("error") if isinstance(r, dict) else None})
        elif e.get("type") == "result":
            result = e
    with (out / f"{arm}-calls.jsonl").open("w") as f:
        for c in calls:
            f.write(json.dumps(c, ensure_ascii=False) + "\n")
    got = {}
    for c in calls:
        for i in c["lines"]:
            got.setdefault(i, c["answered"])
    lag = [got[i] - visible[i] for i in got if i in visible]
    during = [c for c in calls if c["sent"] <= ended]
    empty = [c for c in calls if not c["lines"] and c["state"] == "recording"]
    gaps = [b["sent"] - a["answered"] for a, b in zip(calls, calls[1:])]
    u = (result or {}).get("usage", {})
    summary["arms"][arm] = {
        "calls": len(calls), "calls_while_recording": len(during),
        "empty_while_recording": len(empty),
        "lines_given": len(got), "lines_missed": sorted(set(visible) - set(got)),
        "lag_ms_p50": pct(lag, 0.5), "lag_ms_p95": pct(lag, 0.95), "lag_ms_max": max(lag) if lag else None,
        "agent_gap_between_calls_ms_p50": pct(gaps, 0.5),
        "turns": (result or {}).get("num_turns"), "cost_usd": (result or {}).get("total_cost_usd"),
        "duration_ms": (result or {}).get("duration_ms"),
        "input_tokens": u.get("input_tokens"), "cache_creation_input_tokens": u.get("cache_creation_input_tokens"),
        "cache_read_input_tokens": u.get("cache_read_input_tokens"), "output_tokens": u.get("output_tokens"),
        "stopped": (result or {}).get("subtype"),
        "last_call_after_end_ms": (calls[-1]["answered"] - ended) if calls else None,
    }
(out / "summary.json").write_text(json.dumps(summary, indent=2, ensure_ascii=False) + "\n")
print(json.dumps(summary, indent=2, ensure_ascii=False))
