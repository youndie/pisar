#!/usr/bin/env python3
"""Score one RQ1 run against the thresholds the owner froze on 2026-11-12 (research D12).

    python3 score.py RUN_DIR [RUN_DIR ...]     one verdict per run, JSON on stdout
    python3 score.py --self-test               planted defects must turn the verdict red

Reads what pisar-rq1 writes: timing.csv (one row per buffer per IO cycle), events.jsonl, meta.json.
Standard library only.

What each figure means, so nobody reads more into it than it holds:

* gap      — frames missing between two consecutive buffers of one stream, by the stream's own
             sample counter, in milliseconds. Green: none above 50 ms.
* drift    — for each stream, the time its sample count says has passed minus the time its host
             timestamps say has passed, over the run. Between two streams on different clocks
             (the `separate` microphone), the difference of those two. Green: under 100 ms.
             Streams of one aggregate device share one sample counter, so between them the
             figure is zero by construction and says nothing; the run says which case it is.
* silence  — seconds from the start of recording to the companion's `silent` event. Green: at most
             10 s plus one IO cycle of the silent stream — the owner's reading of 2026-11-12 (B-03):
             the event fires after 10 s of a flat level, in the cycle that completes them.
* peak     — the loudest sample of each stream. A call stream that stays under the flat floor
             while the probe said "granted" is RQ1's red outcome: silence with permission granted.
"""
import csv
import json
import math
import os
import sys
import tempfile

GAP_MS = 50.0
DRIFT_MS = 100.0
SILENCE_S = 10.0
FLAT_PEAK = 1e-5   # the harness's TapCapture.flatPeak


def load(run):
    rows = {}
    with open(os.path.join(run, "timing.csv"), newline="") as fh:
        for r in csv.DictReader(fh):
            rows.setdefault(r["stream"], []).append((int(r["host_ns"]), int(r["sample_time"]),
                                                     int(r["frames"]), float(r["peak"])))
    events = []
    path = os.path.join(run, "events.jsonl")
    if os.path.exists(path):
        with open(path) as fh:
            events = [json.loads(line) for line in fh if line.strip()]
    meta = {}
    path = os.path.join(run, "meta.json")
    if os.path.exists(path):
        with open(path) as fh:
            meta = json.load(fh)
    return rows, events, meta


def rate_of(stream, meta):
    if stream == "mic":
        return float(meta.get("mic.separate", {}).get("rate") or 0)
    tap = stream.split(".")[0]
    return float(meta.get("tap." + tap, {}).get("aggregate_rate") or 0)


def stream_figures(samples, rate):
    gaps = []
    for (h0, s0, f0, _), (h1, s1, f1, _) in zip(samples, samples[1:]):
        missing = s1 - (s0 + f0)
        if missing > 0:
            gaps.append({"at_s": (h1 - samples[0][0]) / 1e9, "ms": missing / rate * 1000.0})
    first, last = samples[0], samples[-1]
    by_samples = (last[1] + last[2] - first[1]) / rate
    by_host = (last[0] - first[0]) / 1e9 + last[2] / rate
    return {
        "cycles": len(samples),
        "rate": rate,
        "seconds": by_host,
        "max_gap_ms": max((g["ms"] for g in gaps), default=0.0),
        "gaps_over_threshold": [g for g in gaps if g["ms"] > GAP_MS],
        "drift_ms": (by_samples - by_host) * 1000.0,
        "peak": max(p for *_, p in samples),
        "frames_max": max(f for _, _, f, _ in samples),
    }


def score(run):
    rows, events, meta = load(run)
    streams = {}
    for name, samples in sorted(rows.items()):
        rate = rate_of(name, meta)
        if not rate or len(samples) < 2:
            streams[name] = {"error": "no rate in meta.json, or fewer than two buffers"}
            continue
        streams[name] = stream_figures(samples, rate)

    good = {n: s for n, s in streams.items() if "error" not in s}
    clocks = sorted({"mic" if n == "mic" else n.split(".")[0] for n in good})
    channel_drift = None
    if "mic" in good:
        others = [s for n, s in good.items() if n != "mic"]
        if others:
            channel_drift = max(abs(s["drift_ms"] - good["mic"]["drift_ms"]) for s in others)

    started = next((e["host_ns"] for e in events if e.get("type") == "record_started"), None)
    silent = [e for e in events if e.get("type") == "silent"]
    silence_s = (silent[0]["host_ns"] - started) / 1e9 if silent and started else None
    # One IO cycle of the stream that went silent: the longest buffer it delivered.
    flat = silent[0].get("stream") if silent else None
    cycle_s = max((s["frames_max"] / s["rate"] for n, s in good.items() if n == flat), default=None)
    if cycle_s is None:
        cycle_s = max((s["frames_max"] / s["rate"] for s in good.values()), default=0.0)
    probe = next((e.get("result") for e in events if e.get("type") == "probe"), None)

    verdict = {
        "gaps": "green" if good and all(not s["gaps_over_threshold"] for s in good.values()) else "red",
        "drift": ("not measured: one clock" if channel_drift is None
                  else "green" if channel_drift < DRIFT_MS else "red"),
        "silence": ("no silent event" if silence_s is None
                    else "green" if silence_s <= SILENCE_S + cycle_s else "red"),
        "flat_streams": sorted(n for n, s in good.items() if s["peak"] < FLAT_PEAK),
    }
    return {
        "run": run,
        "command": meta.get("command"),
        "probe": probe,
        "clocks": clocks,
        "streams": streams,
        "channel_drift_ms": channel_drift,
        "silence_latency_s": silence_s,
        "verdict": verdict,
    }


# -- self-test: the scorer has to be able to say red ---------------------------------------------

def synthetic(run, seconds=60, rate=48000.0, frames=512, plant_gap_frames=0, mic_clock_error=0.0,
              silent_at=None, flat=False):
    os.makedirs(run, exist_ok=True)
    t0 = 1_000_000_000_000
    meta = {"command": "synthetic", "tap.t0": {"aggregate_rate": rate}}
    with open(os.path.join(run, "timing.csv"), "w") as fh:
        fh.write("stream,cycle,host_ns,sample_time,frames,channels,peak\n")
        cycles = int(seconds * rate / frames)
        sample = 0
        for c in range(cycles):
            if plant_gap_frames and c == cycles // 2:
                sample += plant_gap_frames
            host = t0 + int(sample / rate * 1e9)
            fh.write("t0.in0,%d,%d,%d,%d,2,%g\n" % (c, host, sample, frames, 0.0 if flat else 0.2))
            sample += frames
        if mic_clock_error is not None:
            meta["mic.separate"] = {"rate": rate}
            sample = 0
            for c in range(cycles):
                # The mic's samples are produced (1 + error) times faster than its nominal rate
                # says, so its sample count runs ahead of the host clock.
                host = t0 + int(sample / (rate * (1 + mic_clock_error)) * 1e9)
                fh.write("mic,%d,%d,%d,%d,1,0.1\n" % (c, host, sample, frames))
                sample += frames
    with open(os.path.join(run, "meta.json"), "w") as fh:
        json.dump(meta, fh)
    with open(os.path.join(run, "events.jsonl"), "w") as fh:
        fh.write(json.dumps({"type": "record_started", "host_ns": t0}) + "\n")
        if silent_at is not None:
            fh.write(json.dumps({"type": "silent", "host_ns": t0 + int(silent_at * 1e9)}) + "\n")


def self_test():
    cases = [
        ("clean", {}, {"gaps": "green", "drift": "green", "silence": "no silent event"}),
        ("gap of 62.5 ms", {"plant_gap_frames": 3000}, {"gaps": "red"}),
        ("gap of 41.7 ms", {"plant_gap_frames": 2000}, {"gaps": "green"}),
        ("mic clock 0.2 % fast", {"mic_clock_error": 0.002}, {"drift": "red"}),
        ("mic clock 0.1 % fast", {"mic_clock_error": 0.001}, {"drift": "green"}),
        ("silent at 9.6 s", {"silent_at": 9.6}, {"silence": "green"}),
        ("silent at 10.4 s", {"silent_at": 10.4}, {"silence": "red"}),
        ("silent 5 ms past 10 s, inside one 10.7 ms cycle", {"silent_at": 10.005}, {"silence": "green"}),
        ("silent 20 ms past 10 s, past one cycle", {"silent_at": 10.02}, {"silence": "red"}),
        ("one clock", {"mic_clock_error": None}, {"drift": "not measured: one clock"}),
    ]
    failures = 0
    with tempfile.TemporaryDirectory() as tmp:
        for i, (name, kwargs, expected) in enumerate(cases):
            run = os.path.join(tmp, str(i))
            synthetic(run, **kwargs)
            got = score(run)["verdict"]
            wrong = {k: (v, got.get(k)) for k, v in expected.items() if got.get(k) != v}
            print(("FAIL " if wrong else "ok   ") + name + ("  " + json.dumps(wrong) if wrong else ""))
            failures += bool(wrong)
        run = os.path.join(tmp, "flat")
        synthetic(run, flat=True)
        flat = score(run)["verdict"]["flat_streams"]
        print(("ok   " if flat == ["t0.in0"] else "FAIL ") + "a flat call stream is named: %s" % flat)
        failures += flat != ["t0.in0"]
    print("self-test: %d failure(s)" % failures)
    return 1 if failures else 0


def main(argv):
    if argv == ["--self-test"]:
        return self_test()
    if not argv:
        print(__doc__.strip().splitlines()[0], file=sys.stderr)
        return 64
    results = [score(run) for run in argv]
    json.dump(results if len(results) > 1 else results[0], sys.stdout, indent=2, sort_keys=True,
              default=lambda x: None if isinstance(x, float) and math.isnan(x) else x)
    print()
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
