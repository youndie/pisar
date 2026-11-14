---
id: B-03
title: "RQ1: a Swift companion captures a call through a process tap, microphone on its own channel"
status: question
priority: P0
size: L
stage: stage-0-risks
blocked_by: [B-01]
---

# B-03 — RQ1: a Swift companion captures a call through a process tap, microphone on its own channel

Without capture there is no product. The API exists from macOS 14.2 and is read through an aggregate
device (research §1.1); whether it captures a real Zoom call and a real Meet call in two browsers is
not something a header can say.

- **Method (from the brief).** The companion inside a signed app bundle. One real 30-minute call
  each for the Zoom app, Meet in Chrome and Meet in Safari. Both channels written with timestamps.
- **Added by the owner, 2026-11-12.** Each source is also run with a Bluetooth headset as the output,
  for the tap and for the ScreenCaptureKit fallback alike: Daisy reports that ScreenCaptureKit
  delivers zero buffers over a Bluetooth output (research §1.6, consequence 4).
- **Two tap shapes, both measured.** A tap of every process except pisar's own (the five existing
  tools' default), and a tap of the chosen source by bundle id with process restore on, which the
  macOS 26.0 floor allows (research D13). The setup sheet offers both "an application" and "all
  system sound", so each needs its own result.
- **A positive control before the first call.** An inaudible tone played by the companion and heard
  through its own tap, the probe Daisy uses (research §1.6, consequence 3). A run whose control
  hears zeros has measured the permission, not the capture.
- **Green.** All three sources captured; no gap longer than 50 ms; drift between the channels under
  100 ms over 30 minutes; with the permission revoked the companion reports silence within 10 s.
- **Red.** Any source yields silence with the permission granted, or the browser's audio process
  cannot be targeted.
- **Fallback before the kill.** ScreenCaptureKit audio, measured the same way. If it is taken, the
  design is told first: the permission it asks for is a different one (research §1.1,
  consequence 5).
- **What the spike has to answer besides the thresholds.** Which process plays a browser's call, and
  whether tapping by bundle id (macOS 26.0 and later) or enumerating process objects reaches it
  (consequence 3; research §1.6, consequences 1 and 2). Whether the microphone and the tap share one aggregate device and one clock
  (consequence 4). What a denied permission looks like from inside: an error, or silent buffers
  (lead L3).
- Rejected: measuring with a synthetic player instead of real calls. The risk is in what the call
  apps do, not in the API.
- Time box: two working days. An overrun is reported with what is known so far.
- Not covered: the protocol to the JVM app (B-12); packaging by jpackage (B-04).

- AC: `docs/research/rq1/` holds the method, the raw logs and both channels' timing data for the
  three calls; the recordings themselves are not committed.
- AC: research §1.1 is amended: each hypothesis there becomes a fact or a refutation in writing, and
  RQ1 is green, red or amber.
- Anchors: `companion-macos/`, `docs/research/rq1/`.

## Iteration 1, 2026-11-12

**Done.** The harness exists and builds: `spikes/rq1-capture/`, a Swift executable in a bundle
signed with hardened runtime (`io.github.youndie.pisar.rq1`), with `sources`, `probe` and `record`
(several taps at once — `global` and `app:<bundle id>` with process restore — and the microphone
either inside the first tap's aggregate or on its own clock). `score.py` turns a run into the three
figures of the green condition. The method is [docs/research/rq1/README.md](../research/rq1/README.md).

**Verified here, without the owner:**

- `swift build -c release` and `codesign --verify --strict` pass on Xcode 27.0, macOS 27.0.1.
- `sources` lists the HAL's process objects with no permission asked: 21 objects; with `afplay`
  playing, exactly one reports running output — and it has no bundle id, so a tap by bundle id
  cannot name it, while a global tap does.
- `score.py --self-test` passes, and four mutants of it (a gap threshold ×10, a drift threshold ×10,
  a silence threshold +1 s, the flat-stream test off) each turn it red.

**Not run:** `probe` and `record`. Both make macOS ask for the audio-capture permission, which is the
owner's to grant, and the thresholds are about real calls. No figure of the green condition exists.

## The question

The rest of the item needs the owner, and one boundary in it needs the owner's decision.

1. **The calls.** Steps 2–7 of [the method](../research/rq1/README.md): the probe, the stream map,
   six 30-minute calls (Zoom app, Meet in Chrome, Meet in Safari; wired and Bluetooth), the denied
   run. The harness and the scorer are ready for them.
2. **The silence threshold and the `silent` event disagree by construction.** Green says "with the
   permission revoked the companion reports silence within 10 s"; the design's `captureSilent` and the
   harness fire after the level has been flat for 10 s. Flat for 10 s cannot be reported within 10 s
   of the start: the measured latency will be 10 s plus one buffer, which is red. The choices: the
   event fires after a shorter flat stretch (the harness takes `--silence-after`, e.g. 8 s), or the
   threshold is read as "10 s plus one IO cycle". The thresholds are frozen (research D12), so this is
   the owner's call, not the harness's default.

## Answers, 2026-11-12

- **The silence boundary:** read as 10 s plus one IO cycle. The event keeps the design's 10 s flat
  window; `score.py` allows the duration of one buffer of the silent stream past 10 s.
- **Build to the end (research D17):** the companion and the recorder are built now (B-12–B-16) on the
  global tap with the per-app tap by bundle id beside it; this item's calls are made on the built app,
  in use, and amend research where they disagree with it. The item stays `question` until the owner's
  calls exist.

- **2026-11-13:** the companion itself captures now (B-13). The calls can be made through
  `pisar-companion` as well as through the harness; the harness keeps `score.py`'s timing log, which
  the companion does not write.

- **2026-11-14, the first calls on the installed app (`make install`, signed `Apple Development`):** both
  permission prompts were shown. Two recordings, one without a call and one of about a minute of Meet in
  Chrome, were both discarded as silent. The sheet had preselected the only source playing,
  `app:com.google.Chrome.helper` («Google Chrome Helper (Aperitif)»), so both tapped Chrome's helper by
  bundle id. Not yet told apart: a per-app tap that does not hear Chrome's audio, or a grant that was not
  in force. The app kept no record of a discarded call, so from here on every recording writes a line to
  `logs/recordings.log` (source, frames, peak per channel), and all system sound is preselected — the
  next call answers which of the two it was.

- **2026-11-14, later — what a refused tap looks like on macOS 27.0.1.** Five runs on the installed app
  (all system sound, YouTube playing) gave the call channel no frames: the tap and its aggregate are
  created (48 kHz, 2 ch), `AudioDeviceStart` returns 0, and the aggregate never runs — not running,
  no IO callback, in every variant probed (AudioCap's public tap with its own UUID, a private one, with
  and without the output device, over the playing processes, with the microphone's engine stopped).
  The same shape from a process with no audio-capture grant (this Mac's agent shell, preflight 2)
  behaves identically, while an aggregate of the speakers alone runs in both. So on this macOS a
  refused tap does not deliver zeros, as research §1.6 consequence 3 has it from Daisy and L3 — it
  does not run at all — and pisar's companion is being refused although TCC's preflight from inside it
  answers 0 and pisar.app is listed under System Audio Recording Only. Next: reset the grant and
  watch which name the prompt carries.

- **2026-11-14, end of the day — the call moves to ScreenCaptureKit.** The audio-capture grant reset and
  given again (the prompt named pisar.app; the companion's own request answered `true`, preflight 0),
  and `coreaudiod` restarted: the tap stayed dead. ScreenCaptureKit from this Mac's agent shell, which
  holds the screen-recording grant, heard a system sound at once, so with the owner's yes the companion's
  call channel is now ScreenCaptureKit's audio (research §1.1, consequence 5, amended). Still to see on
  the installed app: the screen-recording prompt under pisar's name, a stored meeting from a call, and
  the Bluetooth headset run.
