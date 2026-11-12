---
id: B-13
title: "The companion captures the chosen source and the microphone as two channels"
status: open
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
