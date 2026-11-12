---
id: B-03
title: "RQ1: a Swift companion captures a call through a process tap, microphone on its own channel"
status: open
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
