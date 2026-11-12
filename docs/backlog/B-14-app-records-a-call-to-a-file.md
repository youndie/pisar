---
id: B-14
title: "The app launches the companion and records a call to a file"
status: open
priority: P1
size: M
stage: stage-1-capture
epic: feature-capture-call
blocked_by: [B-13]
---

# B-14 — The app launches the companion and records a call to a file

The app owns the lifecycle: it starts the companion, speaks the protocol, writes both channels with
their timestamps, and survives the companion dying.

- **The decision and its reason.** One recording is one meeting in the making: audio on disk under
  the app's data directory, with the gaps the protocol reported kept beside it. The file format is
  whatever the pipeline candidates of RQ3 read without conversion.
- A companion that exits or stops answering ends the recording with what was captured and says so;
  it is never restarted silently into the same file.
- Rejected: holding the recording in memory until stop. A two-hour call and a crash is a lost call.
- Not covered: transcription (B-17); the store's schema (B-20) — until it exists a recording is a
  directory.

- AC: stage 1's exit — a real call recorded end to end from the app, both channels playable.
- AC: killing the companion mid-call leaves a playable file and a recorded reason.
- Anchors: `app/`, `companion-macos/`.
