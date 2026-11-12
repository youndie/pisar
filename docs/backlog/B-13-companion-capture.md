---
id: B-13
title: "The companion captures the chosen source and the microphone as two channels"
status: done
priority: P1
size: L
stage: stage-1-capture
epic: feature-capture-call
blocked_by: [B-12]
---

# B-13 — The companion captures the chosen source and the microphone as two channels

The production form of RQ1's spike: the same capture path, behind the protocol of B-12, in the
bundle layout RQ2 proved.

- **The decision and its reason.** The companion resolves a chosen source to every process that
  plays it, in the way RQ1 found to work for both browsers, and offers "all system sound" as its own
  source. It streams PCM and events and stores nothing.
- It reports silence itself: 10 s of a flat level on the call channel is the `silent` event, not
  something the app infers from samples.
- Blocked by B-04 because RQ2 red reopens D2, and a companion written for a JVM shell would then be
  written twice.
- Rejected: capturing the microphone in the JVM. Two capture clocks is research risk 5 by design.
- Not covered: echo suppression, unless RQ4 put it in the companion.

- AC: a real Zoom call and a real Meet call are each streamed for 30 minutes within RQ1's gap and
  drift thresholds, measured by the test harness of RQ1.
- AC: revoking the permission during a recording produces `silent` within 10 s.
- Anchors: `companion-macos/`.

Unblocked from its research item on 2026-11-12 by research D17: it is built now on the evidence of research §1, and the measurement overturns it later if it must.

## Result, 2026-11-13

- The companion captures and streams: `liveSources` groups the HAL's processes into sources (helpers
  fold into their application; the companion and the app are never offered); `CoreAudioCapture` taps
  the call — every process but the companion and its parent, or one application by bundle id with
  process restore — and records the microphone on a clock of its own; `CompanionSession` answers every
  message, forwards audio and reports `silent` after 10 s under the floor and `sound` when a level
  returns; `pisar-companion` runs it on stdin and stdout and exits when stdin closes.
- 28 companion tests, the executable over real pipes among them; seven mutants of the watcher, the
  source grouping and the session die.
- **The two acceptance criteria that need a real call move to B-03 (research D17):** streaming a Zoom
  and a Meet call for 30 minutes within RQ1's thresholds, and `silent` within 10 s of a revoked
  permission. Both need the system's permissions, which only the owner grants, and both are RQ1's
  measurement on this very code.
- One choice RQ1 can overturn: the microphone is not a sub-device of the tap's aggregate, because the
  order of the aggregate's buffers is undocumented (companion-macos, "How it is built").
