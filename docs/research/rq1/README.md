# RQ1 — capture: method

The question, the thresholds and the fallback are in [B-03](../../backlog/B-03-rq1-capture.md); why
the method looks like this is in [research §1.1 and §1.6](../research-architecture.md). This file is
how a run is done, so that every run is the same run.

The harness is `spikes/rq1-capture/`: a Swift executable in a signed app bundle, and `score.py`,
which turns a run directory into a verdict. Neither is product code.

## What a run leaves, and what is committed

A run writes one directory: `meta.json` (the command, the OS, the devices, each tap's format and
buffer layout, the audio processes at start), `events.jsonl`, `timing.csv` (one row per buffer per
IO cycle), and `<stream>.f32`, the raw audio.

**The `.f32` files are recordings of other people's speech and are never committed** — `.gitignore`
here refuses them. The other three files, and `score.py`'s output beside them as `score.json`, are
the raw logs the brief asks for. Run directories go under `docs/research/rq1/runs/<name>/`.

## The stand

The owner's MacBook Air M1 (MacBookAir10,1), 16 GB, macOS 27.0.1 (research §3). A run on any other
Mac says so in its name.

## Steps

All commands from `spikes/rq1-capture/`. `run.sh` launches the bundle through LaunchServices, so the
bundle — not the terminal — is what the system asks permission for; it waits, then prints the events.

1. **Build.** `./build.sh` — needs a code-signing identity (`security find-identity -v -p codesigning`).
2. **Probe the permission.** `./run.sh probe --out "$PWD/../../docs/research/rq1/runs/probe-1"`. The
   first time, macOS asks for system-audio recording permission for "pisar RQ1": grant it. The
   `probe` event says `granted`, `denied` or `unavailable`. Run it again after granting: it must say
   `granted`, or nothing that follows measures capture.
3. **Map the streams.** With nothing playing, speak for 15 s:
   `./run.sh record --out "$PWD/../../docs/research/rq1/runs/map" --seconds 15 --mic aggregate`.
   `score.py` shows a peak per stream; the one that moved is the microphone. Write the mapping into
   the run's name or a note beside it — the order of an aggregate's input buffers is not documented.
4. **See who plays a call.** During each kind of call, once: `./build/PisarRQ1.app/Contents/MacOS/pisar-rq1 sources`
   and save the output as `runs/<call>-sources.json`. It names the processes with running output —
   whether Chrome and Safari play from a helper is read here (research §1.1, consequence 3).
5. **The calls.** One real 30-minute call each: the Zoom app, Meet in Chrome, Meet in Safari — and
   each again with a Bluetooth headset as the output (B-01's addition). Both tap shapes in the same
   run, so one call measures both:

   ```
   ./run.sh record --out "$PWD/../../docs/research/rq1/runs/zoom-wired" --seconds 1800 \
     --tap global --tap app:us.zoom.xos --mic aggregate
   ```

   Bundle ids: Zoom `us.zoom.xos`, Chrome `com.google.Chrome`, Safari `com.apple.Safari`. Run one
   call per source with `--mic separate` instead, to put the microphone on its own clock: that is the
   run the drift threshold is about.
6. **Denied.** Remove "pisar RQ1" from System Settings → Privacy & Security → Screen & System Audio
   Recording, play anything, and record 30 s: `--seconds 30 --tap global --mic none`. The `silent`
   event and its latency are the third green condition.
7. **Score.** `python3 score.py <run dir> > <run dir>/score.json`, per run.

`python3 score.py --self-test` first, on any machine: it plants a 62.5 ms gap, a 0.2 % fast
microphone clock, a late `silent` event and a flat call stream, and fails unless each turns its
verdict red.

## Not in the harness yet

* **ScreenCaptureKit**, the fallback before the kill. It is measured only if the taps are red.
* **Echo suppression** — RQ4's.
