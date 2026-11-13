---
id: B-35
title: "The panel shows two live levels, and the sheet picks the microphone"
status: open
priority: P2
size: M
stage: stage-1-capture
epic: feature-capture-call
blocked_by: [B-16]
---

# B-35 — The panel shows two live levels, and the sheet picks the microphone

B-16 built the `Recording` screen's states with plain controls and left out what the design puts inside
them beyond the states: the panel draws "microphone" and "call" as two live levels, the sheet shows the
microphone's device and its live level, and the panel lets the title and the participants be edited
after a quick start, which starts with neither. Today the panel shows a timer and stop, the sheet says
«Микрофон: по умолчанию», and the title and participants are written to `meta.json` once, at the start.

- **The decision and its reason.** The levels come from the frames the recorder already receives — the
  peak per channel, at most a few times a second — not from a second stream: the companion already
  sends every buffer. The sheet's microphone level is the exception, since nothing streams before
  `start`; it needs a protocol message (a minor version) for the input devices and a level-only
  monitor. Editing after the start rewrites `meta.json` in place, so a quick start can be named in the
  panel, as the design's scenario 1 says.
- Rejected: computing levels in the UI from the WAV files — they are written as frames arrive, and
  reading them back races the writer.
- Not covered: the drawing of the levels (stage 5); suggestions from known participants, which need the
  store (B-20).

- AC: during a recording both levels move with the sound on their channel and fall when it stops; on
  the sheet the microphone can be chosen from the input devices and its level moves; a title edited in
  the panel is the title in `meta.json` when the recording ends.
- Anchors: `app/src/main/kotlin/io/github/youndie/pisar/app/recording/`, `app/src/main/kotlin/io/github/youndie/pisar/app/ui/RecordingScreen.kt`, `docs/api/endpoint-companion-protocol.md`.
